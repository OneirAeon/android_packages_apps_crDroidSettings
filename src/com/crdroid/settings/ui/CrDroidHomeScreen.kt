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

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.crdroid.settings.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.android.settingslib.spa.framework.theme.SettingsTheme
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.internal.logging.nano.MetricsProto
import com.android.settings.R
import com.android.settings.core.SubSettingLauncher

private data class CategoryTile(
    @StringRes val titleRes: Int,
    @DrawableRes val iconRes: Int,
    val tone: ExpressivePalette.BadgeTone,
    val fragmentClass: String,
)

private data class SearchDestination(
    @StringRes val titleRes: Int,
    @StringRes val categoryRes: Int,
    val keywords: String,
    @DrawableRes val iconRes: Int,
    val tone: ExpressivePalette.BadgeTone,
    val fragmentClass: String? = null,
    val activityPackage: String? = null,
    val activityClass: String? = null,
)

private val GRID_CATEGORIES = listOf(
    CategoryTile(
        R.string.statusbar_title,
        R.drawable.ic_revamp_statusbar,
        ExpressivePalette.BadgeTone.BLUE,
        "com.crdroid.settings.fragments.StatusBar",
    ),
    CategoryTile(
        R.string.quicksettings_title,
        R.drawable.ic_revamp_qs,
        ExpressivePalette.BadgeTone.PURPLE,
        "com.crdroid.settings.fragments.QuickSettings",
    ),
    CategoryTile(
        R.string.lockscreen_title,
        R.drawable.ic_revamp_lock,
        ExpressivePalette.BadgeTone.PEACH,
        "com.crdroid.settings.fragments.LockScreen",
    ),
    CategoryTile(
        R.string.navigation_title,
        R.drawable.ic_revamp_nav,
        ExpressivePalette.BadgeTone.GREEN,
        "com.crdroid.settings.fragments.Navigation",
    ),
    CategoryTile(
        R.string.button_title,
        R.drawable.ic_revamp_power,
        ExpressivePalette.BadgeTone.AMBER,
        "com.crdroid.settings.fragments.Buttons",
    ),
    CategoryTile(
        R.string.notifications_title,
        R.drawable.ic_revamp_notif,
        ExpressivePalette.BadgeTone.PINK,
        "com.crdroid.settings.fragments.Notifications",
    ),
    CategoryTile(
        R.string.sound_title,
        R.drawable.ic_revamp_sound,
        ExpressivePalette.BadgeTone.INDIGO,
        "com.crdroid.settings.fragments.Sound",
    ),
    CategoryTile(
        R.string.misc_title,
        R.drawable.ic_revamp_misc,
        ExpressivePalette.BadgeTone.TEAL,
        "com.crdroid.settings.fragments.Miscellaneous",
    ),
    CategoryTile(
        R.string.about_crdroid,
        R.drawable.ic_revamp_info,
        ExpressivePalette.BadgeTone.PURPLE,
        "com.crdroid.settings.fragments.About",
    ),
)

private val SEARCH_CATALOG = listOf(
    SearchDestination(
        R.string.cr_revamp_hero_look_title, R.string.cr_revamp_brand_title,
        "look feel theme ui monet font icon shape ambient doze smart pixels cutout",
        R.drawable.ic_themes, ExpressivePalette.BadgeTone.GREEN,
        fragmentClass = "com.crdroid.settings.fragments.UserInterface",
    ),
    SearchDestination(
        R.string.monet_title, R.string.cr_revamp_hero_look_title,
        "monet color accent palette material you theme chroma luminance",
        R.drawable.ic_themes, ExpressivePalette.BadgeTone.GREEN,
        fragmentClass = "com.crdroid.settings.fragments.ui.MonetSettings",
    ),
    SearchDestination(
        R.string.doze_display_title, R.string.cr_revamp_hero_look_title,
        "ambient display aod always on edge light pulse wake",
        R.drawable.ic_ambient, ExpressivePalette.BadgeTone.BLUE,
        fragmentClass = "com.crdroid.settings.fragments.ui.DozeSettings",
    ),
    SearchDestination(
        R.string.theme_customization_font_title, R.string.cr_revamp_hero_look_title,
        "font typeface headline body style",
        R.drawable.ic_font, ExpressivePalette.BadgeTone.PURPLE,
        fragmentClass = "com.crdroid.settings.fragments.ui.FontsPicker",
    ),
    SearchDestination(
        R.string.theme_customization_icon_shape_title, R.string.cr_revamp_hero_look_title,
        "adaptive icon shape squircle circle pebble",
        R.drawable.ic_shapes, ExpressivePalette.BadgeTone.PEACH,
        fragmentClass = "com.crdroid.settings.fragments.ui.IconShapes",
    ),
    SearchDestination(
        R.string.cr_revamp_hero_integrity_title, R.string.cr_revamp_brand_title,
        "integrity spoof pif trickystore keybox gameprops hide developer applist photos netflix",
        R.drawable.ic_revamp_shield_check, ExpressivePalette.BadgeTone.BLUE,
        fragmentClass = "com.crdroid.settings.fragments.misc.IntegrityHub",
    ),
    SearchDestination(
        R.string.oa_pif_title, R.string.cr_revamp_hero_integrity_title,
        "play integrity fix pif fingerprint community github cinnamonbun daifuku beta auto refresh json",
        R.drawable.ic_revamp_shield_check, ExpressivePalette.BadgeTone.BLUE,
        fragmentClass = "com.crdroid.settings.fragments.misc.PlayIntegritySettings",
    ),
    SearchDestination(
        R.string.oa_ts_title, R.string.cr_revamp_hero_integrity_title,
        "trickystore keybox target attestation strong leaf hack",
        R.drawable.ic_revamp_key, ExpressivePalette.BadgeTone.TEAL,
        fragmentClass = "com.crdroid.settings.fragments.misc.TrickyStoreSettings",
    ),
    SearchDestination(
        R.string.oa_gp_title, R.string.cr_revamp_hero_integrity_title,
        "game props fps unlock spoof per app preset",
        R.drawable.ic_gaming, ExpressivePalette.BadgeTone.PURPLE,
        fragmentClass = "com.crdroid.settings.fragments.misc.GamePropsSettings",
    ),
    SearchDestination(
        R.string.hide_developer_status_title, R.string.cr_revamp_hero_integrity_title,
        "hide developer options usb debugging adb bank",
        R.drawable.ic_revamp_code, ExpressivePalette.BadgeTone.PEACH,
        fragmentClass = "com.android.settings.security.HideDeveloperStatusSettings",
    ),
    SearchDestination(
        R.string.hide_applist_title, R.string.cr_revamp_hero_integrity_title,
        "hide applist root packages privacy",
        R.drawable.ic_revamp_eye_off, ExpressivePalette.BadgeTone.PINK,
        fragmentClass = "com.android.settings.security.HideAppListSettings",
    ),
    SearchDestination(
        R.string.routines_title, R.string.cr_revamp_hero_routines_title,
        "routines automation trigger action schedule rule",
        R.drawable.ic_routines, ExpressivePalette.BadgeTone.PURPLE,
        activityPackage = "com.android.settings",
        activityClass = "com.android.settings.routines.RoutinesActivity",
    ),
    SearchDestination(
        R.string.sidebar_title, R.string.cr_revamp_hero_routines_title,
        "sidebar freeform floating window lmo multitasking",
        R.drawable.ic_floating, ExpressivePalette.BadgeTone.TEAL,
        activityPackage = "com.libremobileos.sidebar",
        activityClass = "com.libremobileos.sidebar.ui.sidebar.SidebarSettingsActivity",
    ),
    SearchDestination(
        R.string.statusbar_title, R.string.cr_revamp_all_categories,
        "status bar brightness double tap sleep quick pulldown colored icons",
        R.drawable.ic_revamp_statusbar, ExpressivePalette.BadgeTone.BLUE,
        fragmentClass = "com.crdroid.settings.fragments.StatusBar",
    ),
    SearchDestination(
        R.string.cr_revamp_sb_clock_title, R.string.statusbar_title,
        "clock date seconds am pm position auto hide chip",
        R.drawable.ic_clock, ExpressivePalette.BadgeTone.BLUE,
        fragmentClass = "com.crdroid.settings.fragments.statusbar.Clock",
    ),
    SearchDestination(
        R.string.cr_revamp_sb_battery_title, R.string.statusbar_title,
        "battery style landscape m3 expressive android 16 circle percent charging",
        R.drawable.ic_battery, ExpressivePalette.BadgeTone.GREEN,
        fragmentClass = "com.crdroid.settings.fragments.statusbar.StatusBarBattery",
    ),
    SearchDestination(
        R.string.battery_bar_title, R.string.statusbar_title,
        "battery bar thickness color charging animation",
        R.drawable.ic_car_battery, ExpressivePalette.BadgeTone.GREEN,
        fragmentClass = "com.crdroid.settings.fragments.statusbar.BatteryBar",
    ),
    SearchDestination(
        R.string.network_traffic_settings_title, R.string.statusbar_title,
        "network traffic speed indicator meter upload download",
        R.drawable.ic_revamp_traffic, ExpressivePalette.BadgeTone.PURPLE,
        fragmentClass = "com.crdroid.settings.fragments.statusbar.NetworkTrafficSettings",
    ),
    SearchDestination(
        R.string.cr_revamp_sb_icons_title, R.string.statusbar_title,
        "status bar icons tuner logo volte 4g wifi bluetooth privacy padding",
        R.drawable.ic_shapes, ExpressivePalette.BadgeTone.PEACH,
        fragmentClass = "com.crdroid.settings.fragments.statusbar.StatusBarIconsLogo",
    ),
    SearchDestination(
        R.string.quicksettings_title, R.string.cr_revamp_all_categories,
        "quick settings qs tiles brightness slider header data usage footer",
        R.drawable.ic_revamp_qs, ExpressivePalette.BadgeTone.PURPLE,
        fragmentClass = "com.crdroid.settings.fragments.QuickSettings",
    ),
    SearchDestination(
        R.string.qs_layout_category_title, R.string.quicksettings_title,
        "qs layout columns rows tile label vertical",
        R.drawable.ic_grid_view, ExpressivePalette.BadgeTone.PURPLE,
        fragmentClass = "com.crdroid.settings.fragments.quicksettings.LayoutSettings",
    ),
    SearchDestination(
        R.string.qs_header_image_title, R.string.quicksettings_title,
        "qs header image custom banner",
        R.drawable.ic_header, ExpressivePalette.BadgeTone.PEACH,
        fragmentClass = "com.crdroid.settings.fragments.quicksettings.QsHeaderImageSettings",
    ),
    SearchDestination(
        R.string.lockscreen_title, R.string.cr_revamp_all_categories,
        "lock screen fingerprint udfps clock media cover weather shortcuts",
        R.drawable.ic_revamp_lock, ExpressivePalette.BadgeTone.PEACH,
        fragmentClass = "com.crdroid.settings.fragments.LockScreen",
    ),
    SearchDestination(
        R.string.navigation_title, R.string.cr_revamp_all_categories,
        "navigation gesture bar circle to search extended swipe pill taskbar",
        R.drawable.ic_revamp_nav, ExpressivePalette.BadgeTone.GREEN,
        fragmentClass = "com.crdroid.settings.fragments.Navigation",
    ),
    SearchDestination(
        R.string.button_title, R.string.cr_revamp_all_categories,
        "buttons power volume torch playback wake answer call",
        R.drawable.ic_revamp_power, ExpressivePalette.BadgeTone.AMBER,
        fragmentClass = "com.crdroid.settings.fragments.Buttons",
    ),
    SearchDestination(
        R.string.power_menu_title, R.string.button_title,
        "power menu advanced restart screenshot lockdown",
        R.drawable.ic_revamp_power, ExpressivePalette.BadgeTone.AMBER,
        fragmentClass = "com.crdroid.settings.fragments.buttons.PowerMenuActions",
    ),
    SearchDestination(
        R.string.notifications_title, R.string.cr_revamp_all_categories,
        "notifications heads up island flashlight led ticker",
        R.drawable.ic_revamp_notif, ExpressivePalette.BadgeTone.PINK,
        fragmentClass = "com.crdroid.settings.fragments.Notifications",
    ),
    SearchDestination(
        R.string.island_notification_title, R.string.notifications_title,
        "dynamic island notification pill",
        R.drawable.ic_revamp_notif, ExpressivePalette.BadgeTone.PINK,
        fragmentClass = "com.crdroid.settings.fragments.notifications.IslandSettings",
    ),
    SearchDestination(
        R.string.sound_title, R.string.cr_revamp_all_categories,
        "sound volume pulse visualizer adaptive playback steps screenshot",
        R.drawable.ic_revamp_sound, ExpressivePalette.BadgeTone.INDIGO,
        fragmentClass = "com.crdroid.settings.fragments.Sound",
    ),
    SearchDestination(
        R.string.pulse_settings, R.string.sound_title,
        "pulse music visualizer navbar lockscreen",
        R.drawable.ic_revamp_sound, ExpressivePalette.BadgeTone.INDIGO,
        fragmentClass = "com.crdroid.settings.fragments.sound.PulseSettings",
    ),
    SearchDestination(
        R.string.misc_title, R.string.cr_revamp_all_categories,
        "misc downgrade saf storage flash sms pocket judge sensor block gaming",
        R.drawable.ic_revamp_misc, ExpressivePalette.BadgeTone.TEAL,
        fragmentClass = "com.crdroid.settings.fragments.Miscellaneous",
    ),
    SearchDestination(
        R.string.about_crdroid, R.string.cr_revamp_all_categories,
        "about crdroid changelog maintainer build version",
        R.drawable.ic_revamp_info, ExpressivePalette.BadgeTone.PURPLE,
        fragmentClass = "com.crdroid.settings.fragments.About",
    ),
)

@Composable
fun CrDroidHomeScreen(
    onLaunchFragment: (fragmentClass: String, titleRes: Int) -> Unit,
    onLaunchActivity: (pkg: String, cls: String) -> Unit,
    onResetAllClick: () -> Unit,
) {
    // Observe configuration so light/dark and Monet changes trigger immediate recomposition.
    @Suppress("UNUSED_VARIABLE")
    val config = LocalConfiguration.current
    val ctx = LocalContext.current

    val pageBg = Color(ExpressivePalette.pageBackground(ctx))
    val onSurface = Color(ExpressivePalette.onSurface(ctx))
    val onSurfaceVar = Color(ExpressivePalette.onSurfaceVariant(ctx))
    val cardSurface = Color(ExpressivePalette.cardSurface(ctx))
    val cardSurfaceHigh = Color(ExpressivePalette.cardSurfaceHigh(ctx))

    var isSearching by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }

    BackHandler(enabled = isSearching) {
        isSearching = false
        searchQuery = ""
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = pageBg,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
            AnimatedContent(
                targetState = isSearching,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "header_mode",
            ) { searching ->
                if (searching) {
                    SearchHeaderBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        onClose = {
                            isSearching = false
                            searchQuery = ""
                        },
                        cardSurfaceHigh = cardSurfaceHigh,
                        onSurface = onSurface,
                        onSurfaceVar = onSurfaceVar,
                    )
                } else {
                    HomeHeaderBar(
                        cardSurfaceHigh = cardSurfaceHigh,
                        onSurface = onSurface,
                        onSearchClick = { isSearching = true },
                        menuExpanded = menuExpanded,
                        onMenuToggle = { menuExpanded = it },
                        onResetAllClick = {
                            menuExpanded = false
                            onResetAllClick()
                        },
                    )
                }
            }

            if (isSearching) {
                SearchResultsBody(
                    ctx = ctx,
                    query = searchQuery,
                    cardSurface = cardSurface,
                    onSurface = onSurface,
                    onSurfaceVar = onSurfaceVar,
                    onSelect = { dest ->
                        isSearching = false
                        searchQuery = ""
                        if (dest.fragmentClass != null) {
                            onLaunchFragment(dest.fragmentClass, dest.titleRes)
                        } else if (dest.activityPackage != null && dest.activityClass != null) {
                            onLaunchActivity(dest.activityPackage, dest.activityClass)
                        }
                    },
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp),
                ) {
                    Spacer(modifier = Modifier.height(6.dp))

                    HeroCarousel(
                        ctx = ctx,
                        onSurface = onSurface,
                        onSurfaceVar = onSurfaceVar,
                        onLookFeelClick = {
                            onLaunchFragment(
                                "com.crdroid.settings.fragments.UserInterface",
                                R.string.cr_revamp_hero_look_title,
                            )
                        },
                        onIntegrityClick = {
                            onLaunchFragment(
                                "com.crdroid.settings.fragments.misc.IntegrityHub",
                                R.string.cr_revamp_integrity_title,
                            )
                        },
                        onRoutinesClick = {
                            onLaunchActivity(
                                "com.android.settings",
                                "com.android.settings.routines.RoutinesActivity",
                            )
                        },
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    Text(
                        text = stringResource(R.string.cr_revamp_all_categories),
                        color = onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    CategoryGrid3x3(
                        ctx = ctx,
                        cardSurface = cardSurface,
                        onSurface = onSurface,
                        onTileClick = { tile ->
                            onLaunchFragment(tile.fragmentClass, tile.titleRes)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeaderBar(
    cardSurfaceHigh: Color,
    onSurface: Color,
    onSearchClick: () -> Unit,
    menuExpanded: Boolean,
    onMenuToggle: (Boolean) -> Unit,
    onResetAllClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.cr_revamp_brand_title),
            color = onSurface,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(ScallopedShape(lobes = 10, amplitudeFraction = 0.08f))
                .background(cardSurfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_crdroid_logo),
                contentDescription = null,
                tint = onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(cardSurfaceHigh)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = LocalIndication.current,
                    onClick = onSearchClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_revamp_search),
                contentDescription = stringResource(R.string.cr_revamp_search_hint),
                tint = onSurface,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Box {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = LocalIndication.current,
                        onClick = { onMenuToggle(true) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_revamp_more_vert),
                    contentDescription = stringResource(R.string.cr_revamp_more_options),
                    tint = onSurface,
                    modifier = Modifier.size(22.dp),
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { onMenuToggle(false) },
            ) {
                DropdownMenuItem(
                    text = { Text(text = stringResource(R.string.reset_settings_title)) },
                    onClick = onResetAllClick,
                )
            }
        }
    }
}

@Composable
private fun SearchHeaderBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    cardSurfaceHigh: Color,
    onSurface: Color,
    onSurfaceVar: Color,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(cardSurfaceHigh)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                tint = onSurface,
            )
        }
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.cr_revamp_search_hint),
                    color = onSurfaceVar,
                    fontSize = 16.sp,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal,
                ),
                cursorBrush = SolidColor(onSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = onSurfaceVar,
                )
            }
        }
    }
}

@Composable
private fun SearchResultsBody(
    ctx: Context,
    query: String,
    cardSurface: Color,
    onSurface: Color,
    onSurfaceVar: Color,
    onSelect: (SearchDestination) -> Unit,
) {
    val trimmed = query.trim().lowercase()
    val results = remember(trimmed) {
        if (trimmed.isEmpty()) {
            SEARCH_CATALOG
        } else {
            SEARCH_CATALOG.filter { dest ->
                val title = ctx.getString(dest.titleRes).lowercase()
                val cat = ctx.getString(dest.categoryRes).lowercase()
                title.contains(trimmed) || cat.contains(trimmed) || dest.keywords.contains(trimmed)
            }
        }
    }

    if (results.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Text(
                text = stringResource(R.string.cr_revamp_search_empty),
                color = onSurfaceVar,
                fontSize = 15.sp,
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        results.forEachIndexed { idx, dest ->
            val topR = if (idx == 0) 22.dp else 4.dp
            val botR = if (idx == results.lastIndex) 22.dp else 4.dp
            val shape = RoundedCornerShape(
                topStart = topR,
                topEnd = topR,
                bottomStart = botR,
                bottomEnd = botR,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(cardSurface)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = LocalIndication.current,
                        onClick = { onSelect(dest) },
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(ExpressivePalette.badgeContainer(ctx, dest.tone))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(dest.iconRes),
                        contentDescription = null,
                        tint = Color(ExpressivePalette.badgeContent(ctx, dest.tone)),
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(dest.titleRes),
                        color = onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(dest.categoryRes),
                        color = onSurfaceVar,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun HeroCarousel(
    ctx: Context,
    onSurface: Color,
    onSurfaceVar: Color,
    onLookFeelClick: () -> Unit,
    onIntegrityClick: () -> Unit,
    onRoutinesClick: () -> Unit,
) {
    val isDark = ExpressivePalette.isDark(ctx)
    val lookBg = Color(ExpressivePalette.heroLookContainer(ctx))
    val lookAccent = Color(ExpressivePalette.heroLookAccent(ctx))
    val intBg = Color(ExpressivePalette.heroIntegrityContainer(ctx))
    val intAccent = Color(ExpressivePalette.heroIntegrityAccent(ctx))
    val routBg = Color(ExpressivePalette.heroRoutinesContainer(ctx))
    val routAccent = Color(ExpressivePalette.heroRoutinesAccent(ctx))
    val pillBg = if (isDark) Color(0xFF1E2220) else Color(0xFFFDFCF9)

    LazyRow(
        contentPadding = PaddingValues(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Card 1: Look & Feel
        item {
            ExpressiveHeroCard(
                containerColor = lookBg,
                onClick = onLookFeelClick,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Decorative soft wave blob at bottom-right
                    Box(
                        modifier = Modifier
                            .size(132.dp)
                            .align(Alignment.BottomEnd)
                            .offset(x = 22.dp, y = 36.dp)
                            .clip(CircleShape)
                            .background(lookAccent),
                    )
                    // Title & subtitle
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = stringResource(R.string.cr_revamp_hero_look_title),
                            color = onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.cr_revamp_hero_look_subtitle),
                            color = onSurfaceVar,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    // Bottom-left Monet palette pill
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 16.dp, bottom = 22.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(pillBg)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val dots = listOf(
                            ExpressivePalette.BadgeTone.GREEN,
                            ExpressivePalette.BadgeTone.BLUE,
                            ExpressivePalette.BadgeTone.AMBER,
                            ExpressivePalette.BadgeTone.PINK,
                        )
                        dots.forEachIndexed { idx, tone ->
                            val dotColor = Color(ExpressivePalette.badgeContainer(ctx, tone))
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                                    .then(
                                        if (idx == 0) {
                                            Modifier.border(
                                                1.5.dp,
                                                Color(ExpressivePalette.badgeContent(ctx, tone)),
                                                CircleShape,
                                            )
                                        } else {
                                            Modifier
                                        },
                                    ),
                            )
                        }
                    }
                    // Bottom-right Scalloped Expressive Clock illustration
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 10.dp)
                            .clip(ScallopedShape(lobes = 12, amplitudeFraction = 0.065f))
                            .background(pillBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        val handColor = Color(
                            ExpressivePalette.badgeContent(ctx, ExpressivePalette.BadgeTone.GREEN),
                        )
                        Canvas(modifier = Modifier.size(34.dp)) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            // Minute hand pointing ~1 o'clock
                            drawLine(
                                color = handColor,
                                start = center,
                                end = Offset(center.x + size.width * 0.16f, center.y - size.height * 0.36f),
                                strokeWidth = 3.2.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            // Hour hand pointing ~10 o'clock
                            drawLine(
                                color = handColor,
                                start = center,
                                end = Offset(center.x - size.width * 0.24f, center.y - size.height * 0.14f),
                                strokeWidth = 3.2.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                }
            }
        }

        // Card 2: Integrity & Spoofing
        item {
            ExpressiveHeroCard(
                containerColor = intBg,
                onClick = onIntegrityClick,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .size(126.dp)
                            .align(Alignment.BottomEnd)
                            .offset(x = 24.dp, y = 32.dp)
                            .clip(CircleShape)
                            .background(intAccent),
                    )
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = stringResource(R.string.cr_revamp_hero_integrity_title),
                            color = onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.cr_revamp_hero_integrity_subtitle),
                            color = onSurfaceVar,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    // Shield + overlapping key pill
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 18.dp, bottom = 14.dp),
                    ) {
                        val blueInk = Color(
                            ExpressivePalette.badgeContent(ctx, ExpressivePalette.BadgeTone.BLUE),
                        )
                        Icon(
                            painter = painterResource(R.drawable.ic_revamp_shield_check),
                            contentDescription = null,
                            tint = blueInk.copy(alpha = 0.85f),
                            modifier = Modifier
                                .size(56.dp)
                                .offset(x = (-18).dp, y = (-4).dp),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .clip(RoundedCornerShape(14.dp))
                                .background(pillBg)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_revamp_key),
                                contentDescription = null,
                                tint = blueInk,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Card 3: Routines & Sidebar
        item {
            ExpressiveHeroCard(
                containerColor = routBg,
                onClick = onRoutinesClick,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .size(126.dp)
                            .align(Alignment.BottomEnd)
                            .offset(x = 24.dp, y = 32.dp)
                            .clip(CircleShape)
                            .background(routAccent),
                    )
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = stringResource(R.string.cr_revamp_hero_routines_title),
                            color = onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.cr_revamp_hero_routines_subtitle),
                            color = onSurfaceVar,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 14.dp)
                            .clip(ScallopedShape(lobes = 10, amplitudeFraction = 0.07f))
                            .background(pillBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_routines),
                            contentDescription = null,
                            tint = Color(
                                ExpressivePalette.badgeContent(ctx, ExpressivePalette.BadgeTone.PURPLE),
                            ),
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressiveHeroCard(
    containerColor: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "hero_scale",
    )
    Box(
        modifier = Modifier
            .width(244.dp)
            .height(152.dp)
            .scale(scale)
            .clip(RoundedCornerShape(24.dp))
            .background(containerColor)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
    ) {
        content()
    }
}

@Composable
private fun CategoryGrid3x3(
    ctx: Context,
    cardSurface: Color,
    onSurface: Color,
    onTileClick: (CategoryTile) -> Unit,
) {
    val rows = remember { GRID_CATEGORIES.chunked(3) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        rows.forEach { rowTiles ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rowTiles.forEach { tile ->
                    CategoryGridTile(
                        ctx = ctx,
                        tile = tile,
                        cardSurface = cardSurface,
                        onSurface = onSurface,
                        modifier = Modifier.weight(1f),
                        onClick = { onTileClick(tile) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryGridTile(
    ctx: Context,
    tile: CategoryTile,
    cardSurface: Color,
    onSurface: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "tile_scale",
    )
    val badgeBg = Color(ExpressivePalette.badgeContainer(ctx, tile.tone))
    val badgeFg = Color(ExpressivePalette.badgeContent(ctx, tile.tone))

    Column(
        modifier = modifier
            .aspectRatio(0.95f)
            .scale(scale)
            .clip(RoundedCornerShape(22.dp))
            .background(cardSurface)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(badgeBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(tile.iconRes),
                contentDescription = null,
                tint = badgeFg,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(tile.titleRes),
            color = onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            lineHeight = 16.sp,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Convenience helper callable from Java to launch any crDroidSettings fragment. */
object CrDroidLauncher {
    @JvmStatic
    fun openFragment(context: Context, fragmentClass: String, @StringRes titleRes: Int) {
        SubSettingLauncher(context)
            .setDestination(fragmentClass)
            .setTitleRes(titleRes)
            .setSourceMetricsCategory(MetricsProto.MetricsEvent.CRDROID_SETTINGS)
            .launch()
    }

    @JvmStatic
    fun openActivity(context: Context, pkg: String, cls: String) {
        val intent = Intent().setClassName(pkg, cls)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            // Ignore if optional package (e.g. sidebar) is absent
        }
    }

    @JvmStatic
    fun createHomeView(
        context: Context,
        onResetAll: Runnable,
    ): ComposeView {
        return ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                SettingsTheme {
                    CrDroidHomeScreen(
                        onLaunchFragment = { frag, titleRes ->
                            openFragment(context, frag, titleRes)
                        },
                        onLaunchActivity = { pkg, cls ->
                            openActivity(context, pkg, cls)
                        },
                        onResetAllClick = { onResetAll.run() },
                    )
                }
            }
        }
    }
}
