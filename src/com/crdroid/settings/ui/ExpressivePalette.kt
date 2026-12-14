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

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.ColorInt
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.ColorUtils
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Shared Material 3 Expressive adaptive color tokens (Light + Dark + Monet Dynamic Color)
 * used across both Jetpack Compose hubs and PreferenceFragmentCompat screens.
 */
object ExpressivePalette {

    enum class BadgeTone(
        @ColorInt val lightContainer: Int,
        @ColorInt val lightContent: Int,
        @ColorInt val darkContainer: Int,
        @ColorInt val darkContent: Int,
    ) {
        BLUE(0xFFD5E8FA.toInt(), 0xFF1A4B7C.toInt(), 0xFF1C364E.toInt(), 0xFFB4D8FA.toInt()),
        PURPLE(0xFFE9D8FA.toInt(), 0xFF542882.toInt(), 0xFF37234E.toInt(), 0xFFDFC4FA.toInt()),
        PEACH(0xFFFBDCC9.toInt(), 0xFF7A3A15.toInt(), 0xFF4B2B1A.toInt(), 0xFFFBC4A4.toInt()),
        GREEN(0xFFD4ECD8.toInt(), 0xFF1E5A30.toInt(), 0xFF1D3B26.toInt(), 0xFFB2E0BC.toInt()),
        AMBER(0xFFF5E3B8.toInt(), 0xFF6B4C0E.toInt(), 0xFF453514.toInt(), 0xFFF2D28B.toInt()),
        PINK(0xFFFAD5DE.toInt(), 0xFF7D223A.toInt(), 0xFF4D212D.toInt(), 0xFFF9B5C5.toInt()),
        INDIGO(0xFFDADFFC.toInt(), 0xFF28337D.toInt(), 0xFF242A54.toInt(), 0xFFC0C8FC.toInt()),
        TEAL(0xFFCDECE3.toInt(), 0xFF0E5847.toInt(), 0xFF143D34.toInt(), 0xFFA2E3D1.toInt()),
    }

    private val TONE_CYCLE = BadgeTone.values()

    @JvmStatic
    fun isDark(ctx: Context): Boolean {
        return (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    }

    @ColorInt
    private fun safeColor(ctx: Context, resId: Int, fallback: Int): Int {
        return try {
            ctx.getColor(resId)
        } catch (_: RuntimeException) {
            fallback
        }
    }

    @JvmStatic
    @ColorInt
    fun pageBackground(ctx: Context): Int {
        return if (isDark(ctx)) {
            safeColor(ctx, android.R.color.system_neutral1_900, 0xFF141316.toInt())
        } else {
            safeColor(ctx, android.R.color.system_neutral1_10, 0xFFFAF8F4.toInt())
        }
    }

    @JvmStatic
    @ColorInt
    fun cardSurface(ctx: Context): Int {
        return if (isDark(ctx)) {
            safeColor(ctx, android.R.color.system_neutral1_800, 0xFF232227.toInt())
        } else {
            safeColor(ctx, android.R.color.system_neutral2_50, 0xFFF2EFEA.toInt())
        }
    }

    @JvmStatic
    @ColorInt
    fun cardSurfaceHigh(ctx: Context): Int {
        return if (isDark(ctx)) {
            safeColor(ctx, android.R.color.system_neutral2_700, 0xFF302E35.toInt())
        } else {
            safeColor(ctx, android.R.color.system_neutral2_100, 0xFFE8E4DD.toInt())
        }
    }

    @JvmStatic
    @ColorInt
    fun onSurface(ctx: Context): Int {
        return if (isDark(ctx)) {
            safeColor(ctx, android.R.color.system_neutral1_50, 0xFFF2EFF4.toInt())
        } else {
            safeColor(ctx, android.R.color.system_neutral1_900, 0xFF1C1B1F.toInt())
        }
    }

    @JvmStatic
    @ColorInt
    fun onSurfaceVariant(ctx: Context): Int {
        return if (isDark(ctx)) {
            safeColor(ctx, android.R.color.system_neutral2_200, 0xFFC8C5CE.toInt())
        } else {
            safeColor(ctx, android.R.color.system_neutral2_700, 0xFF49454F.toInt())
        }
    }

    @JvmStatic
    @ColorInt
    fun primaryAccent(ctx: Context): Int {
        return if (isDark(ctx)) {
            safeColor(ctx, android.R.color.system_accent1_200, 0xFFA8C7FA.toInt())
        } else {
            safeColor(ctx, android.R.color.system_accent1_600, 0xFF0B57D0.toInt())
        }
    }

    @JvmStatic
    @ColorInt
    fun heroLookContainer(ctx: Context): Int {
        return if (isDark(ctx)) {
            safeColor(ctx, android.R.color.system_accent2_800, 0xFF28372E.toInt())
        } else {
            safeColor(ctx, android.R.color.system_accent2_100, 0xFFE2EDE4.toInt())
        }
    }

    @JvmStatic
    @ColorInt
    fun heroLookAccent(ctx: Context): Int {
        return if (isDark(ctx)) {
            safeColor(ctx, android.R.color.system_accent2_700, 0xFF394D41.toInt())
        } else {
            safeColor(ctx, android.R.color.system_accent2_200, 0xFFC9DFCE.toInt())
        }
    }

    @JvmStatic
    @ColorInt
    fun heroIntegrityContainer(ctx: Context): Int {
        return if (isDark(ctx)) {
            safeColor(ctx, android.R.color.system_accent1_800, 0xFF1E3248.toInt())
        } else {
            safeColor(ctx, android.R.color.system_accent1_100, 0xFFE1EEF9.toInt())
        }
    }

    @JvmStatic
    @ColorInt
    fun heroIntegrityAccent(ctx: Context): Int {
        return if (isDark(ctx)) {
            safeColor(ctx, android.R.color.system_accent1_700, 0xFF2B4969.toInt())
        } else {
            safeColor(ctx, android.R.color.system_accent1_200, 0xFFC5DDF5.toInt())
        }
    }

    @JvmStatic
    @ColorInt
    fun heroRoutinesContainer(ctx: Context): Int {
        return if (isDark(ctx)) {
            safeColor(ctx, android.R.color.system_accent3_800, 0xFF362845.toInt())
        } else {
            safeColor(ctx, android.R.color.system_accent3_100, 0xFFECE2F8.toInt())
        }
    }

    @JvmStatic
    @ColorInt
    fun heroRoutinesAccent(ctx: Context): Int {
        return if (isDark(ctx)) {
            safeColor(ctx, android.R.color.system_accent3_700, 0xFF4B3761.toInt())
        } else {
            safeColor(ctx, android.R.color.system_accent3_200, 0xFFD6C4F0.toInt())
        }
    }

    @JvmStatic
    @ColorInt
    fun badgeContainer(ctx: Context, tone: BadgeTone): Int {
        val base = if (isDark(ctx)) tone.darkContainer else tone.lightContainer
        val monetHint = if (isDark(ctx)) {
            safeColor(ctx, android.R.color.system_accent1_800, base)
        } else {
            safeColor(ctx, android.R.color.system_accent1_100, base)
        }
        return ColorUtils.blendARGB(base, monetHint, 0.14f)
    }

    @JvmStatic
    @ColorInt
    fun badgeContent(ctx: Context, tone: BadgeTone): Int {
        return if (isDark(ctx)) tone.darkContent else tone.lightContent
    }

    @JvmStatic
    fun toneForIndex(index: Int): BadgeTone {
        val safeIdx = ((index % TONE_CYCLE.size) + TONE_CYCLE.size) % TONE_CYCLE.size
        return TONE_CYCLE[safeIdx]
    }

    @JvmStatic
    fun composeColor(@ColorInt colorInt: Int): Color = Color(colorInt)
}

/**
 * Material 3 Expressive scalloped/cookie badge shape (smooth multi-lobed organic circle).
 */
class ScallopedShape(
    private val lobes: Int = 10,
    private val amplitudeFraction: Float = 0.065f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = Path()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseRadius = min(cx, cy) * (1f - amplitudeFraction)
        val amp = min(cx, cy) * amplitudeFraction
        val steps = lobes * 12
        for (i in 0..steps) {
            val theta = (2.0 * PI * i / steps).toFloat()
            val r = baseRadius + amp * cos(lobes * theta)
            val x = cx + r * cos(theta)
            val y = cy + r * sin(theta)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}
