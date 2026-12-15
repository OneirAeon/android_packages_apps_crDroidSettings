/*
 * Copyright (C) 2026 OneirAeon
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.crdroid.settings.fragments.misc

import android.app.ActivityManager
import android.app.AlertDialog
import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import com.android.settings.R
import com.android.settingslib.spa.framework.theme.SettingsTheme
import com.crdroid.settings.ui.ExpressivePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class TargetAppEntry(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val isInstalled: Boolean,
)

/**
 * Material 3 Expressive target list manager for TrickyStore:
 * app icon + stacked app name / package name, search bar, hidden system apps by default
 * with toggle, active-only filter, per-app mode pill, and batch save.
 */
class TrickyStoreTargetListFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val ctx = requireContext()
        activity?.setTitle(R.string.oa_ts_manage_targets)
        return ComposeView(ctx).apply {
            setBackgroundColor(ExpressivePalette.pageBackground(ctx))
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                SettingsTheme {
                    TrickyStoreTargetListScreen(
                        onShowModePicker = { pkg, currentMode, onSelected ->
                            showModeDialog(pkg, currentMode, onSelected)
                        },
                    )
                }
            }
        }
    }

    private fun showModeDialog(
        pkg: String,
        currentMode: String,
        onSelected: (String) -> Unit,
    ) {
        val act = activity ?: return
        if (act.isFinishing) return
        val modeLabels = arrayOf(
            getString(R.string.oa_ts_mode_auto),
            getString(R.string.oa_ts_mode_leaf),
            getString(R.string.oa_ts_mode_generate),
            getString(R.string.oa_ts_mode_skip),
        )
        val modeValues = arrayOf("auto", "?", "!", "-")
        val checked = modeValues.indexOf(currentMode).coerceAtLeast(0)
        AlertDialog.Builder(act)
            .setTitle(pkg)
            .setSingleChoiceItems(modeLabels, checked) { dialog, index ->
                dialog.dismiss()
                val chosen = modeValues[index]
                if (chosen == "!") {
                    AlertDialog.Builder(act)
                        .setTitle(R.string.oa_ts_software_title)
                        .setMessage(R.string.oa_ts_software_warning)
                        .setPositiveButton(android.R.string.ok) { _, _ -> onSelected(chosen) }
                        .setNegativeButton(android.R.string.cancel, null)
                        .show()
                } else {
                    onSelected(chosen)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}

private fun parseTargetText(raw: String): LinkedHashMap<String, String> {
    val result = LinkedHashMap<String, String>()
    for (line in raw.split("\n")) {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
        val suffix = trimmed[trimmed.length - 1]
        val hasMode = suffix == '?' || suffix == '!' || suffix == '-'
        val pkg = if (hasMode) trimmed.substring(0, trimmed.length - 1).trim() else trimmed
        val mode = if (hasMode) suffix.toString() else "auto"
        if (pkg.isNotEmpty()) {
            result[pkg] = mode
        }
    }
    return result
}

private fun serializeTargets(map: Map<String, String>): String {
    val sb = StringBuilder()
    for ((pkg, mode) in map) {
        sb.append(pkg)
        if (mode != "auto") sb.append(mode)
        sb.append('\n')
    }
    return sb.toString()
}

private fun drawableToBitmap(drawable: Drawable, sizePx: Int): ImageBitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return drawable.bitmap.asImageBitmap()
    }
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bmp.asImageBitmap()
}

private fun shortModeLabel(ctx: Context, mode: String): String = when (mode) {
    "?" -> ctx.getString(R.string.oa_ts_mode_short_leaf)
    "!" -> ctx.getString(R.string.oa_ts_mode_short_gen)
    "-" -> ctx.getString(R.string.oa_ts_mode_short_skip)
    else -> ctx.getString(R.string.oa_ts_mode_short_auto)
}

@Composable
private fun TrickyStoreTargetListScreen(
    onShowModePicker: (pkg: String, currentMode: String, onSelected: (String) -> Unit) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val pageBg = Color(ExpressivePalette.pageBackground(ctx))
    val cardBg = Color(ExpressivePalette.cardSurface(ctx))
    val cardHighBg = Color(ExpressivePalette.cardSurfaceHigh(ctx))
    val onSurface = Color(ExpressivePalette.onSurface(ctx))
    val onSurfaceVariant = Color(ExpressivePalette.onSurfaceVariant(ctx))
    val accent = Color(ExpressivePalette.primaryAccent(ctx))
    val badgeBg = Color(ExpressivePalette.badgeContainer(ctx, ExpressivePalette.BadgeTone.BLUE))
    val badgeFg = Color(ExpressivePalette.badgeContent(ctx, ExpressivePalette.BadgeTone.BLUE))

    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showSystemApps by remember { mutableStateOf(false) }
    var selectedOnly by remember { mutableStateOf(false) }

    var allApps by remember { mutableStateOf<List<TargetAppEntry>>(emptyList()) }
    var savedTargets by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val draftTargets = remember { mutableStateMapOf<String, String>() }
    val iconCache = remember { mutableStateMapOf<String, ImageBitmap>() }

    LaunchedEffect(Unit) {
        val (apps, targets) = withContext(Dispatchers.IO) {
            val rawTargets = runCatching {
                ActivityManager.getService().getAttestationConfig().getString("ts_targets", "")
            }.getOrDefault("")
            val parsedTargets = parseTargetText(rawTargets)

            val pm = ctx.packageManager
            val installed = pm.getInstalledApplications(0)
            val installedMap = HashMap<String, TargetAppEntry>(installed.size)
            for (info in installed) {
                val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val label = runCatching { info.loadLabel(pm).toString() }
                    .getOrDefault(info.packageName)
                    .ifBlank { info.packageName }
                installedMap[info.packageName] = TargetAppEntry(
                    packageName = info.packageName,
                    label = label,
                    isSystem = isSys,
                    isInstalled = true,
                )
            }
            for (pkg in parsedTargets.keys) {
                if (!installedMap.containsKey(pkg)) {
                    installedMap[pkg] = TargetAppEntry(
                        packageName = pkg,
                        label = pkg,
                        isSystem = false,
                        isInstalled = false,
                    )
                }
            }
            installedMap.values.sortedBy { it.label.lowercase() } to parsedTargets
        }
        allApps = apps
        savedTargets = targets
        draftTargets.clear()
        draftTargets.putAll(targets)
        loading = false
    }

    val targetsSnapshot = draftTargets.toMap()
    val hasChanges = targetsSnapshot != savedTargets

    val filteredApps = remember(allApps, query, showSystemApps, selectedOnly, targetsSnapshot) {
        val q = query.trim().lowercase()
        allApps.filter { app ->
            val isTarget = targetsSnapshot.containsKey(app.packageName)
            val passFilter = when {
                selectedOnly -> isTarget
                showSystemApps -> true
                else -> !app.isSystem
            }
            if (!passFilter) return@filter false
            if (q.isEmpty()) true
            else app.label.lowercase().contains(q) || app.packageName.lowercase().contains(q)
        }.sortedWith(
            compareByDescending<TargetAppEntry> { targetsSnapshot.containsKey(it.packageName) }
                .thenBy { it.label.lowercase() }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(24.dp),
                color = cardBg,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.oa_ts_search_hint),
                                color = onSurfaceVariant,
                                fontSize = 14.5.sp,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = onSurface,
                                fontSize = 14.5.sp,
                            ),
                            cursorBrush = SolidColor(accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = null,
                                tint = onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Filter pills row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterPill(
                    label = stringResource(R.string.oa_ts_show_system),
                    selected = showSystemApps,
                    accentBg = badgeBg,
                    accentFg = badgeFg,
                    idleBg = cardBg,
                    idleFg = onSurfaceVariant,
                    onClick = {
                        showSystemApps = !showSystemApps
                        if (showSystemApps) selectedOnly = false
                    },
                )
                FilterPill(
                    label = stringResource(R.string.oa_ts_active_only, draftTargets.size),
                    selected = selectedOnly,
                    accentBg = badgeBg,
                    accentFg = badgeFg,
                    idleBg = cardBg,
                    idleFg = onSurfaceVariant,
                    onClick = { selectedOnly = !selectedOnly },
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            if (loading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = accent)
                }
            } else if (filteredApps.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.oa_ts_no_apps_found),
                        color = onSurfaceVariant,
                        fontSize = 14.sp,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = if (hasChanges) 88.dp else 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(
                        items = filteredApps,
                        key = { _, item -> item.packageName },
                    ) { index, app ->
                        val isFirst = index == 0
                        val isLast = index == filteredApps.lastIndex
                        val topR = if (isFirst) 20.dp else 4.dp
                        val botR = if (isLast) 20.dp else 4.dp
                        val shape = RoundedCornerShape(
                            topStart = topR,
                            topEnd = topR,
                            bottomStart = botR,
                            bottomEnd = botR,
                        )
                        val mode = draftTargets[app.packageName]
                        val enabled = mode != null

                        // Load app icon asynchronously once per package
                        LaunchedEffect(app.packageName) {
                            if (app.isInstalled && !iconCache.containsKey(app.packageName)) {
                                val bmp = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val drawable = ctx.packageManager
                                            .getApplicationIcon(app.packageName)
                                        val px = (38 * ctx.resources.displayMetrics.density).toInt()
                                            .coerceAtLeast(48)
                                        drawableToBitmap(drawable, px)
                                    }.getOrNull()
                                }
                                if (bmp != null) {
                                    iconCache[app.packageName] = bmp
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .clickable {
                                    if (enabled) {
                                        draftTargets.remove(app.packageName)
                                    } else {
                                        draftTargets[app.packageName] = "auto"
                                    }
                                },
                            shape = shape,
                            color = cardBg,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val cachedBmp = iconCache[app.packageName]
                                if (cachedBmp != null) {
                                    Image(
                                        bitmap = cachedBmp,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(cardHighBg),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_apps),
                                            contentDescription = null,
                                            tint = onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        color = onSurface,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = app.packageName,
                                        color = onSurfaceVariant,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                if (enabled && mode != null) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                onShowModePicker(app.packageName, mode) { newMode ->
                                                    draftTargets[app.packageName] = newMode
                                                }
                                            },
                                        shape = RoundedCornerShape(12.dp),
                                        color = badgeBg,
                                    ) {
                                        Text(
                                            text = shortModeLabel(ctx, mode),
                                            color = badgeFg,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(
                                                horizontal = 9.dp,
                                                vertical = 4.dp,
                                            ),
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Switch(
                                    checked = enabled,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            draftTargets[app.packageName] = "auto"
                                        } else {
                                            draftTargets.remove(app.packageName)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Compact floating Save / Discard bar when changes exist
        if (hasChanges) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                shape = RoundedCornerShape(28.dp),
                color = cardHighBg,
                shadowElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(android.R.string.cancel),
                        color = onSurfaceVariant,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(enabled = !saving) {
                                draftTargets.clear()
                                draftTargets.putAll(savedTargets)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(enabled = !saving) {
                                saving = true
                                val snapshot = LinkedHashMap<String, String>(draftTargets)
                                scope.launch {
                                    val ok = withContext(Dispatchers.IO) {
                                        runCatching {
                                            ActivityManager.getService().setAttestationConfig(
                                                "ts_targets",
                                                serializeTargets(snapshot),
                                            )
                                        }.isSuccess
                                    }
                                    saving = false
                                    if (ok) {
                                        savedTargets = snapshot
                                        Toast.makeText(
                                            ctx,
                                            R.string.oa_ts_targets_saved,
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    } else {
                                        Toast.makeText(
                                            ctx,
                                            R.string.oa_attestation_error,
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                            },
                        shape = RoundedCornerShape(20.dp),
                        color = accent,
                    ) {
                        Text(
                            text = if (saving) "..." else stringResource(R.string.oa_ts_save_targets),
                            color = pageBg,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    accentBg: Color,
    accentFg: Color,
    idleBg: Color,
    idleFg: Color,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .then(
                if (selected) Modifier.border(1.dp, accentFg.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                else Modifier
            ),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accentBg else idleBg,
    ) {
        Text(
            text = label,
            color = if (selected) accentFg else idleFg,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
