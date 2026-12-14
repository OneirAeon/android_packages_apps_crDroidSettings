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

package com.crdroid.settings.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.settings.R
import com.android.settings.spa.preference.ComposePreference

/**
 * Reusable M3 Expressive top header cards (adaptive Light/Dark + Monet)
 * hosted inside ComposePreference slots at the top of inner crDroidSettings pages.
 */
object ExpressiveHeaders {

    class IntegrityBannerState {
        var pifEnabled by mutableStateOf(false)
        var tsEnabled by mutableStateOf(false)
        var tsTargetCount by mutableStateOf(0)
        var gpEnabled by mutableStateOf(false)

        fun update(pif: Boolean, ts: Boolean, tsTargets: Int, gp: Boolean) {
            pifEnabled = pif
            tsEnabled = ts
            tsTargetCount = tsTargets
            gpEnabled = gp
        }
    }

    class StatusBarPreviewState {
        var clockPosition by mutableStateOf(2)
        var showSeconds by mutableStateOf(false)
        var batteryStyle by mutableStateOf(0)
        var batteryPercent by mutableStateOf(0)
        var showTraffic by mutableStateOf(false)

        fun update(
            clockPos: Int,
            seconds: Boolean,
            batStyle: Int,
            batPercent: Int,
            traffic: Boolean,
        ) {
            clockPosition = clockPos
            showSeconds = seconds
            batteryStyle = batStyle
            batteryPercent = batPercent
            showTraffic = traffic
        }
    }

    @JvmStatic
    fun bindIntegrityBanner(pref: ComposePreference, state: IntegrityBannerState) {
        pref.setContent {
            IntegrityStatusBannerCard(
                pifEnabled = state.pifEnabled,
                tsEnabled = state.tsEnabled,
                tsTargetCount = state.tsTargetCount,
                gpEnabled = state.gpEnabled,
            )
        }
    }

    @JvmStatic
    fun bindStatusBarPreview(pref: ComposePreference, state: StatusBarPreviewState) {
        pref.setContent {
            StatusBarLivePreviewCard(
                clockPosition = state.clockPosition,
                showSeconds = state.showSeconds,
                batteryStyle = state.batteryStyle,
                batteryPercent = state.batteryPercent,
                showTraffic = state.showTraffic,
            )
        }
    }
}

@Composable
private fun IntegrityStatusBannerCard(
    pifEnabled: Boolean,
    tsEnabled: Boolean,
    tsTargetCount: Int,
    gpEnabled: Boolean,
) {
    @Suppress("UNUSED_VARIABLE")
    val cfg = LocalConfiguration.current
    val ctx = LocalContext.current
    val isDark = ExpressivePalette.isDark(ctx)

    val containerBg = Color(ExpressivePalette.heroIntegrityContainer(ctx))
    val onSurface = Color(ExpressivePalette.onSurface(ctx))
    val chipBg = if (isDark) Color(0xFF142436) else Color(0xFFFDFCF9)
    val blueInk = Color(ExpressivePalette.badgeContent(ctx, ExpressivePalette.BadgeTone.BLUE))
    val anyActive = pifEnabled || tsEnabled || gpEnabled

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(containerBg)
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_revamp_shield_check),
                contentDescription = null,
                tint = blueInk,
                modifier = Modifier.size(34.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        if (anyActive) {
                            R.string.cr_revamp_integrity_status_active
                        } else {
                            R.string.cr_revamp_integrity_status_idle
                        },
                    ),
                    color = onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPillChip(
                        label = stringResource(
                            if (pifEnabled) {
                                R.string.cr_revamp_integrity_chip_pif_on
                            } else {
                                R.string.cr_revamp_integrity_chip_pif_off
                            },
                        ),
                        chipBg = chipBg,
                        textColor = onSurface,
                    )
                    StatusPillChip(
                        label = if (tsEnabled) {
                            stringResource(R.string.cr_revamp_integrity_chip_ts_count, tsTargetCount)
                        } else {
                            stringResource(R.string.cr_revamp_integrity_chip_ts_off)
                        },
                        chipBg = chipBg,
                        textColor = onSurface,
                    )
                    StatusPillChip(
                        label = stringResource(
                            if (gpEnabled) {
                                R.string.cr_revamp_integrity_chip_gp_on
                            } else {
                                R.string.cr_revamp_integrity_chip_gp_off
                            },
                        ),
                        chipBg = chipBg,
                        textColor = onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusPillChip(
    label: String,
    chipBg: Color,
    textColor: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(chipBg)
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StatusBarLivePreviewCard(
    clockPosition: Int,
    showSeconds: Boolean,
    batteryStyle: Int,
    batteryPercent: Int,
    showTraffic: Boolean,
) {
    @Suppress("UNUSED_VARIABLE")
    val cfg = LocalConfiguration.current
    val ctx = LocalContext.current

    val containerBg = Color(ExpressivePalette.heroLookContainer(ctx))
    val onSurface = Color(ExpressivePalette.onSurface(ctx))
    val onSurfaceVar = Color(ExpressivePalette.onSurfaceVariant(ctx))
    val borderColor = onSurfaceVar.copy(alpha = 0.35f)
    val clockText = if (showSeconds) "12:30:45" else "12:30"

    // status_bar_clock values: 0 = right, 1 = center, 2 = left, 3 = hidden
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(containerBg)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Left cluster
            Row(
                modifier = Modifier.align(Alignment.CenterStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (clockPosition == 2) {
                    Text(
                        text = clockText,
                        color = onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (showTraffic) {
                    Text(
                        text = "128 KB/s",
                        color = onSurfaceVar,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            // Center clock
            if (clockPosition == 1) {
                Text(
                    text = clockText,
                    color = onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            // Right cluster
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MiniSignalBars(tint = onSurface)
                Icon(
                    painter = painterResource(R.drawable.ic_wifi),
                    contentDescription = null,
                    tint = onSurface,
                    modifier = Modifier.size(14.dp),
                )
                MiniBatteryPreview(
                    style = batteryStyle,
                    percentMode = batteryPercent,
                    tint = onSurface,
                    inverseTint = containerBg,
                )
                if (clockPosition == 0) {
                    Text(
                        text = clockText,
                        color = onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.cr_revamp_live_preview),
            color = onSurfaceVar,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun MiniSignalBars(tint: Color) {
    Canvas(modifier = Modifier.size(width = 14.dp, height = 11.dp)) {
        val barW = size.width / 7f
        val heights = floatArrayOf(0.32f, 0.54f, 0.76f, 1.0f)
        heights.forEachIndexed { idx, frac ->
            val h = size.height * frac
            val left = idx * barW * 1.85f
            drawRoundRect(
                color = tint,
                topLeft = Offset(left, size.height - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
            )
        }
    }
}

@Composable
private fun MiniBatteryPreview(
    style: Int,
    percentMode: Int,
    tint: Color,
    inverseTint: Color,
) {
    // 0=portrait, 1=circle, 2=dotted, 3=filled circle, 4=text, 5=hidden, 6=rlandscape, 7=landscape, 8=landscape A16 M3E
    if (style == 5) return
    if (style == 4) {
        Text(
            text = "92%",
            color = tint,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
        return
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (percentMode == 3) {
            Text(text = "92%", color = tint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }

        when (style) {
            8, 6, 7 -> {
                // Landscape / Android 16 Material 3 Expressive pill battery
                val isA16 = style == 8
                val bodyShape = RoundedCornerShape(if (isA16) 5.dp else 3.dp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(width = if (isA16) 28.dp else 22.dp, height = if (isA16) 15.dp else 12.dp)
                            .clip(bodyShape)
                            .background(tint),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isA16 || percentMode == 1) {
                            Text(
                                text = "92",
                                color = inverseTint,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(1.dp))
                    Box(
                        modifier = Modifier
                            .size(width = 2.dp, height = 6.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(tint.copy(alpha = 0.65f)),
                    )
                }
            }
            1, 2, 3 -> {
                // Circle / Dotted / Filled circle
                Box(
                    modifier = Modifier.size(15.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(15.dp)) {
                        if (style == 3) {
                            drawCircle(color = tint)
                        } else {
                            drawCircle(
                                color = tint,
                                style = Stroke(
                                    width = 2.dp.toPx(),
                                    pathEffect = if (style == 2) {
                                        PathEffect.dashPathEffect(floatArrayOf(4f, 3f), 0f)
                                    } else {
                                        null
                                    },
                                ),
                            )
                        }
                    }
                    if (percentMode == 1) {
                        Text(
                            text = "92",
                            color = if (style == 3) inverseTint else tint,
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            else -> {
                // Portrait battery (0)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(width = 5.dp, height = 2.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(tint.copy(alpha = 0.7f)),
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 10.dp, height = 14.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(tint),
                    )
                }
            }
        }

        if (percentMode == 2) {
            Text(text = "92%", color = tint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
