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
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.view.View
import android.view.WindowInsets
import androidx.annotation.ColorInt
import androidx.recyclerview.widget.RecyclerView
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
import kotlin.math.roundToInt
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
            safeColor(ctx, android.R.color.system_surface_container_dark, 0xFF1F1F23.toInt())
        } else {
            safeColor(ctx, android.R.color.system_surface_container_light, 0xFFEFEDF1.toInt())
        }
    }

    @JvmStatic
    @ColorInt
    fun cardSurface(ctx: Context): Int {
        return if (isDark(ctx)) {
            safeColor(ctx, android.R.color.system_surface_bright_dark, 0xFF38393C.toInt())
        } else {
            safeColor(ctx, android.R.color.system_surface_bright_light, 0xFFFAF9FD.toInt())
        }
    }

    @JvmStatic
    @ColorInt
    fun cardSurfaceHigh(ctx: Context): Int {
        return if (isDark(ctx)) {
            safeColor(ctx, android.R.color.system_surface_container_highest_dark, 0xFF343538.toInt())
        } else {
            safeColor(ctx, android.R.color.system_surface_container_highest_light, 0xFFE3E2E6.toInt())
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

    @JvmStatic
    @ColorInt
    fun selectedCardSurface(ctx: Context): Int {
        return ColorUtils.blendARGB(
            cardSurface(ctx),
            primaryAccent(ctx),
            if (isDark(ctx)) 0.16f else 0.10f,
        )
    }

    @JvmStatic
    @ColorInt
    fun rippleColor(ctx: Context): Int {
        return ColorUtils.setAlphaComponent(
            onSurface(ctx),
            if (isDark(ctx)) 30 else 24,
        )
    }

    class ExpressiveCardDrawable(
        val shapeKey: Int,
        color: ColorStateList,
        content: Drawable?,
        mask: Drawable?,
    ) : RippleDrawable(color, content, mask)

    class ExpressiveSelectableCardDrawable(
        color: ColorStateList,
        content: Drawable?,
        mask: Drawable?,
    ) : RippleDrawable(color, content, mask)

    @JvmStatic
    fun createSegmentedCardBackground(
        ctx: Context,
        hasPrev: Boolean,
        hasNext: Boolean,
    ): ExpressiveCardDrawable {
        val density = ctx.resources.displayMetrics.density
        val outerR = 24f * density
        val innerR = 4f * density
        val topR = if (hasPrev) innerR else outerR
        val botR = if (hasNext) innerR else outerR
        val radii = floatArrayOf(topR, topR, topR, topR, botR, botR, botR, botR)
        val shapeKey = (if (hasPrev) 1 else 0) or (if (hasNext) 2 else 0)

        val content = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(cardSurface(ctx))
            cornerRadii = radii
        }
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(AndroidColor.WHITE)
            cornerRadii = radii
        }
        return ExpressiveCardDrawable(
            shapeKey,
            ColorStateList.valueOf(rippleColor(ctx)),
            content,
            mask,
        )
    }

    @JvmStatic
    fun createRoundedCardBackground(ctx: Context, radiusDp: Float = 20f): Drawable {
        val radiusPx = radiusDp * ctx.resources.displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(cardSurface(ctx))
            cornerRadius = radiusPx
        }
    }

    @JvmStatic
    fun createSelectableCardBackground(
        ctx: Context,
        radiusDp: Float = 20f,
    ): ExpressiveSelectableCardDrawable {
        val density = ctx.resources.displayMetrics.density
        val radiusPx = radiusDp * density
        val strokePx = (2f * density).roundToInt().coerceAtLeast(1)

        val activeBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(selectedCardSurface(ctx))
            setStroke(strokePx, primaryAccent(ctx))
            cornerRadius = radiusPx
        }
        val normalBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(cardSurface(ctx))
            cornerRadius = radiusPx
        }
        val states = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_activated), activeBg)
            addState(intArrayOf(android.R.attr.state_selected), activeBg)
            addState(intArrayOf(), normalBg)
        }
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(AndroidColor.WHITE)
            cornerRadius = radiusPx
        }
        return ExpressiveSelectableCardDrawable(
            ColorStateList.valueOf(rippleColor(ctx)),
            states,
            mask,
        )
    }

    @JvmStatic
    fun applyBottomNavInsetPadding(
        view: View,
        leftDp: Float,
        topDp: Float,
        rightDp: Float,
        baseBottomDp: Float,
    ) {
        val density = view.resources.displayMetrics.density
        val padL = (leftDp * density).roundToInt()
        val padT = (topDp * density).roundToInt()
        val padR = (rightDp * density).roundToInt()
        val baseB = (baseBottomDp * density).roundToInt()
        view.setPadding(padL, padT, padR, baseB)
        if (view is android.view.ViewGroup) {
            view.clipToPadding = false
        }
        view.setOnApplyWindowInsetsListener { v, insets ->
            val navBottom = insets.getInsets(WindowInsets.Type.systemBars()).bottom
            v.setPadding(padL, padT, padR, baseB + navBottom)
            insets
        }
        view.requestApplyInsets()
    }

    @JvmStatic
    fun stylePickerPage(root: View, recyclerView: RecyclerView) {
        val ctx = root.context
        val bg = pageBackground(ctx)
        root.setBackgroundColor(bg)
        recyclerView.setBackgroundColor(bg)
        applyBottomNavInsetPadding(recyclerView, 10f, 8f, 10f, 20f)
        recyclerView.addOnChildAttachStateChangeListener(
            object : RecyclerView.OnChildAttachStateChangeListener {
                override fun onChildViewAttachedToWindow(view: View) {
                    if (view.background !is ExpressiveSelectableCardDrawable) {
                        view.background = createSelectableCardBackground(ctx, 20f)
                    }
                }

                override fun onChildViewDetachedFromWindow(view: View) = Unit
            },
        )
    }

    @JvmStatic
    fun styleSegmentedList(root: View, recyclerView: RecyclerView) {
        val ctx = root.context
        val bg = pageBackground(ctx)
        root.setBackgroundColor(bg)
        recyclerView.setBackgroundColor(bg)
        applyBottomNavInsetPadding(recyclerView, 0f, 8f, 0f, 20f)

        val density = ctx.resources.displayMetrics.density
        val padH = (16f * density).roundToInt()
        val gap = (2f * density).roundToInt()
        val topPad = (4f * density).roundToInt()
        val botPad = (10f * density).roundToInt()

        fun applyShape(parent: RecyclerView, child: View, pos: Int) {
            val count = parent.adapter?.itemCount ?: 0
            if (pos < 0 || pos >= count) return
            val hasPrev = pos > 0
            val hasNext = pos < count - 1
            val key = (if (hasPrev) 1 else 0) or (if (hasNext) 2 else 0)
            val currentBg = child.background
            if (currentBg !is ExpressiveCardDrawable || currentBg.shapeKey != key) {
                child.background = createSegmentedCardBackground(ctx, hasPrev, hasNext)
            }
        }

        recyclerView.addItemDecoration(
            object : RecyclerView.ItemDecoration() {
                override fun getItemOffsets(
                    outRect: Rect,
                    view: View,
                    parent: RecyclerView,
                    state: RecyclerView.State,
                ) {
                    val pos = parent.getChildAdapterPosition(view)
                    val count = parent.adapter?.itemCount ?: 0
                    if (pos == RecyclerView.NO_POSITION || count <= 0) return
                    outRect.left = padH
                    outRect.right = padH
                    outRect.top = if (pos > 0) gap else topPad
                    outRect.bottom = if (pos < count - 1) 0 else botPad
                }

                override fun onDraw(
                    c: Canvas,
                    parent: RecyclerView,
                    state: RecyclerView.State,
                ) {
                    for (i in 0 until parent.childCount) {
                        val child = parent.getChildAt(i)
                        val pos = parent.getChildAdapterPosition(child)
                        if (pos != RecyclerView.NO_POSITION) {
                            applyShape(parent, child, pos)
                        }
                    }
                }
            },
        )
        recyclerView.addOnChildAttachStateChangeListener(
            object : RecyclerView.OnChildAttachStateChangeListener {
                override fun onChildViewAttachedToWindow(view: View) {
                    val pos = recyclerView.getChildAdapterPosition(view)
                    if (pos != RecyclerView.NO_POSITION) {
                        applyShape(recyclerView, view, pos)
                    }
                }

                override fun onChildViewDetachedFromWindow(view: View) = Unit
            },
        )
    }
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
