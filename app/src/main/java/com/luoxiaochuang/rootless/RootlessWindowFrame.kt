package com.luoxiaochuang.rootless

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import com.luoxiaochuang.R
import kotlin.math.min

/**
 * The single rounded container of one root-free freeform window.
 *
 * Why not CardView: the overlay window surface is exactly the size of the window. CardView's
 * elevation shadow is drawn outside the card bounds, so the window manager cut it off at the
 * surface edges and left grey square smears around the rounded corners. This container draws no
 * shadow at all: it paints the surface fill and a thin inner border itself, and clips every child
 * (top bar, the TextureView with the virtual-display picture, bottom bar and the resize hot zones)
 * to one and the same rounded outline.
 *
 * Clipping happens twice for safety:
 *  - `clipToOutline` with an outline provider returning the same rounded rect (the normal
 *    hardware-accelerated clip, also used by CardView), and
 *  - a rounded-rect `canvas.clipPath` around child drawing in [dispatchDraw], which guarantees the
 *    TextureView's surface content cannot leak outside the radius even if the outline clip is
 *    skipped (for example while the view is alpha-composited for window transparency).
 *
 * A radius of 0 is supported: the fill, border and clip all become a plain rectangle.
 */
class RootlessWindowFrame @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val clipPath = Path()
    private val rect = RectF()
    private var clipPathWidth = -1
    private var clipPathHeight = -1
    private var clipPathRadius = -1f

    /** Whole-window corner radius in pixels; 0 means square corners. */
    var cornerRadiusPx: Float = 0f
        set(value) {
            val coerced = value.coerceAtLeast(0f)
            if (field == coerced) return
            field = coerced
            invalidateOutline()
            invalidate()
        }

    /** Opaque surface fill behind the bars and the content. */
    var fillColor: Int = Color.WHITE
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    /** Colour of the thin border drawn just inside the rounded outline. */
    var strokeColor: Int = Color.TRANSPARENT
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    /** Border width in pixels; the border is inset so it is never cut off by the outline. */
    var strokeWidthPx: Float = 0f
        set(value) {
            val coerced = value.coerceAtLeast(0f)
            if (field == coerced) return
            field = coerced
            strokePaint.strokeWidth = coerced
            invalidate()
        }

    init {
        // A FrameLayout does not draw by default; this view paints its own fill and border.
        setWillNotDraw(false)
        fillColor = context.getColor(R.color.color_surface)
        strokeColor = context.getColor(R.color.color_outline)
        strokeWidthPx = context.resources.getDimension(R.dimen.rootless_window_stroke_width)
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, effectiveRadius(view.width, view.height))
            }
        }
    }

    private fun effectiveRadius(width: Int, height: Int): Float {
        if (width <= 0 || height <= 0) return 0f
        return cornerRadiusPx.coerceAtMost(min(width, height) / 2f)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val widthPx = width.toFloat()
        val heightPx = height.toFloat()
        if (widthPx <= 0f || heightPx <= 0f) return
        val radius = effectiveRadius(width, height)
        fillPaint.color = fillColor
        rect.set(0f, 0f, widthPx, heightPx)
        if (radius > 0f) {
            canvas.drawRoundRect(rect, radius, radius, fillPaint)
        } else {
            canvas.drawRect(rect, fillPaint)
        }
    }

    override fun dispatchDraw(canvas: Canvas) {
        val radius = effectiveRadius(width, height)
        if (radius <= 0f) {
            super.dispatchDraw(canvas)
            drawInnerBorder(canvas, 0f)
            return
        }
        ensureClipPath(radius, width, height)
        val save = canvas.save()
        canvas.clipPath(clipPath)
        super.dispatchDraw(canvas)
        // Drawn after the children: the bars and the TextureView have opaque backgrounds, so a
        // border painted before them (in onDraw) would be completely hidden.
        drawInnerBorder(canvas, radius)
        canvas.restoreToCount(save)
    }

    /** Thin border just inside the rounded outline; drawn on top of every child. */
    private fun drawInnerBorder(canvas: Canvas, radius: Float) {
        if (strokeWidthPx <= 0f || Color.alpha(strokeColor) == 0) return
        val widthPx = width.toFloat()
        val heightPx = height.toFloat()
        if (widthPx <= 0f || heightPx <= 0f) return
        val half = strokeWidthPx / 2f
        if (widthPx <= strokeWidthPx || heightPx <= strokeWidthPx) return
        rect.set(half, half, widthPx - half, heightPx - half)
        val strokeRadius = (radius - half).coerceAtLeast(0f)
        strokePaint.color = strokeColor
        if (strokeRadius > 0f) {
            canvas.drawRoundRect(rect, strokeRadius, strokeRadius, strokePaint)
        } else {
            canvas.drawRect(rect, strokePaint)
        }
    }

    /** Rebuilds the cached rounded-rect path only when the size or radius actually changed. */
    private fun ensureClipPath(radius: Float, width: Int, height: Int) {
        if (clipPathWidth == width && clipPathHeight == height && clipPathRadius == radius) return
        clipPathWidth = width
        clipPathHeight = height
        clipPathRadius = radius
        clipPath.reset()
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        clipPath.addRoundRect(rect, radius, radius, Path.Direction.CW)
    }
}
