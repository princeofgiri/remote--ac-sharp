package com.princeofgiri.sharpac.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat
import com.princeofgiri.sharpac.R
import kotlin.math.min

/**
 * One segment of the circular control cluster. The shape is drawn as a
 * crescent so it reads like the curved rubber buttons of the original remote,
 * while still being a normal, accessible Android View.
 */
class DialButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    enum class Style { UP, DOWN, LEFT, RIGHT, CENTER }

    private var style: Style = Style.CENTER
    private var label: String = ""

    private val path = Path()
    private val shadowPath = Path()
    private val iconPath = Path()
    private val screenPath = Path()
    private val ovalRect = RectF()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val iconFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val iconStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private var normalGradient: Shader? = null
    private var pressedGradient: Shader? = null
    private var longPressTriggered = false

    private val longPressRunnable = Runnable {
        if (isPressed && isEnabled && isLongClickable) {
            longPressTriggered = true
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            performLongClick()
        }
    }

    private val ink = ContextCompat.getColor(context, R.color.ink)
    private val inkDark = ContextCompat.getColor(context, R.color.ink_dark)
    private val edge = ContextCompat.getColor(context, R.color.button_edge)
    private val shadow = ContextCompat.getColor(context, R.color.button_shadow)
    private val faceTop = ContextCompat.getColor(context, R.color.button_face_top)
    private val faceBottom = ContextCompat.getColor(context, R.color.button_face_bottom)
    private val facePressedTop = ContextCompat.getColor(context, R.color.button_face_pressed_top)
    private val facePressedBottom = ContextCompat.getColor(context, R.color.button_face_pressed_bottom)
    private val clearColor = ContextCompat.getColor(context, R.color.transparent)

    private val density = resources.displayMetrics.density

    init {
        val styled = context.obtainStyledAttributes(
            attrs,
            R.styleable.DialButton,
            defStyleAttr,
            0
        )
        try {
            style = Style.values()[
                styled.getInt(R.styleable.DialButton_dialStyle, Style.CENTER.ordinal)
            ]
            label = styled.getString(R.styleable.DialButton_dialLabel).orEmpty()
        } finally {
            styled.recycle()
        }

        isClickable = true
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES

        shadowPaint.color = shadow
        shadowPaint.alpha = 185
        strokePaint.color = edge
        strokePaint.strokeWidth = dp(1.1f)
        iconFill.color = ink
        iconStroke.color = ink
        iconStroke.strokeWidth = dp(2.4f)
        textPaint.color = ink
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        buildShape(w.toFloat(), h.toFloat())
    }

    private fun buildShape(w: Float, h: Float) {
        val pad = dp(5f)
        val p = path
        p.reset()
        when (style) {
            Style.UP -> {
                val endY = h * 0.76f
                p.moveTo(pad, endY)
                p.quadTo(w / 2f, -h * 0.08f, w - pad, endY)
                p.quadTo(w / 2f, h * 0.48f, pad, endY)
            }

            Style.DOWN -> {
                val endY = h * 0.24f
                p.moveTo(pad, endY)
                p.quadTo(w / 2f, h * 1.08f, w - pad, endY)
                p.quadTo(w / 2f, h * 0.52f, pad, endY)
            }

            Style.LEFT -> {
                val endX = w * 0.80f
                p.moveTo(endX, pad)
                p.quadTo(-w * 0.04f, h / 2f, endX, h - pad)
                p.quadTo(w * 0.48f, h / 2f, endX, pad)
            }

            Style.RIGHT -> {
                val endX = w * 0.20f
                p.moveTo(endX, pad)
                p.quadTo(w * 1.04f, h / 2f, endX, h - pad)
                p.quadTo(w * 0.52f, h / 2f, endX, pad)
            }

            Style.CENTER -> {
                ovalRect.set(pad, pad * 1.3f, w - pad, h - pad)
                p.addOval(ovalRect, Path.Direction.CW)
            }
        }
        p.close()

        shadowPath.set(p)
        shadowPath.offset(0f, dp(2.4f))

        normalGradient = LinearGradient(
            0f, 0f, 0f, h,
            faceTop, faceBottom, Shader.TileMode.CLAMP
        )
        pressedGradient = LinearGradient(
            0f, 0f, 0f, h,
            facePressedTop, facePressedBottom, Shader.TileMode.CLAMP
        )

        if (style == Style.CENTER) {
            screenPath.reset()
            screenPath.addOval(
                RectF(pad * 1.3f, pad * 1.6f, w - pad * 1.3f, h - pad * 1.3f),
                Path.Direction.CW
            )
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        canvas.save()
        canvas.translate(0f, if (isPressed) dp(0.7f) else 0f)

        if (!isPressed) {
            canvas.save()
            canvas.translate(0f, dp(1.2f))
            canvas.drawPath(path, shadowPaint)
            canvas.restore()
        }

        fillPaint.shader = if (isPressed) pressedGradient else normalGradient
        canvas.drawPath(path, fillPaint)
        canvas.drawPath(path, strokePaint)
        drawContent(canvas)
        canvas.restore()
    }

    private fun drawContent(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val paintColor = if (isPressed) inkDark else ink
        iconFill.color = paintColor
        iconStroke.color = paintColor
        textPaint.color = paintColor

        when (style) {
            Style.UP, Style.DOWN -> drawChevron(canvas, cx, cy)
            Style.LEFT -> drawDryIcon(canvas, cx, cy)
            Style.RIGHT -> drawFanIcon(canvas, cx, cy)
            Style.CENTER -> drawModeLabel(canvas, cx, cy)
        }
    }

    private fun drawChevron(canvas: Canvas, cx: Float, cy: Float) {
        val width = min(this.width * 0.16f, dp(28f))
        val height = min(this.height * 0.22f, dp(17f))
        val goingUp = style == Style.UP
        iconPath.reset()
        iconPath.moveTo(cx - width, cy + if (goingUp) height * 0.45f else -height * 0.45f)
        iconPath.lineTo(cx, cy + if (goingUp) -height * 0.45f else height * 0.45f)
        iconPath.lineTo(cx + width, cy + if (goingUp) height * 0.45f else -height * 0.45f)
        canvas.drawPath(iconPath, iconStroke)
    }

    private fun drawDryIcon(canvas: Canvas, cx: Float, cy: Float) {
        textPaint.textSize = min(width * 0.38f, height * 0.27f)
        canvas.drawText("D", cx - dp(3f), cy + textPaint.textSize * 0.36f, textPaint)

        iconPath.reset()
        iconPath.moveTo(cx - width * 0.18f, cy + height * 0.22f)
        iconPath.quadTo(
            cx + width * 0.02f, cy + height * 0.30f,
            cx + width * 0.20f, cy + height * 0.15f
        )
        iconStroke.strokeWidth = dp(1.6f)
        canvas.drawPath(iconPath, iconStroke)
        iconStroke.strokeWidth = dp(2.4f)
    }

    private fun drawFanIcon(canvas: Canvas, cx: Float, cy: Float) {
        val radius = min(width, height) * 0.23f
        iconPath.reset()
        for (i in 0 until 4) {
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(90f * i + 20f)
            ovalRect.set(-radius * 0.16f, -radius * 0.98f, radius * 0.52f, -radius * 0.16f)
            canvas.drawOval(ovalRect, iconFill)
            canvas.restore()
        }
        canvas.drawCircle(cx, cy, radius * 0.15f, iconFill)
        iconFill.color = faceTop
        canvas.drawCircle(cx, cy, radius * 0.08f, iconFill)
        iconFill.color = if (isPressed) inkDark else ink
    }

    private fun drawModeLabel(canvas: Canvas, cx: Float, cy: Float) {
        val text = label.ifEmpty { "MODE" }.uppercase()
        textPaint.textSize = min(width * 0.18f, dp(15f))
        textPaint.letterSpacing = 0.06f
        canvas.drawText(text, cx, cy + textPaint.textSize * 0.35f, textPaint)
        textPaint.letterSpacing = 0f
    }

    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        if (!isEnabled) return false
        when (event.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                isPressed = true
                longPressTriggered = false
                invalidate()
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                removeCallbacks(longPressRunnable)
                postDelayed(longPressRunnable, ViewConfiguration.getLongPressTimeout().toLong())
                return true
            }

            android.view.MotionEvent.ACTION_MOVE -> {
                val inside = event.x >= 0f && event.x <= width &&
                    event.y >= 0f && event.y <= height
                if (inside != isPressed) {
                    isPressed = inside
                    if (!inside) {
                        removeCallbacks(longPressRunnable)
                        longPressTriggered = false
                    }
                    invalidate()
                }
                return true
            }

            android.view.MotionEvent.ACTION_UP -> {
                removeCallbacks(longPressRunnable)
                val shouldClick = isPressed && !longPressTriggered
                isPressed = false
                longPressTriggered = false
                invalidate()
                if (shouldClick) {
                    performClick()
                }
                return true
            }

            android.view.MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(longPressRunnable)
                isPressed = false
                longPressTriggered = false
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(longPressRunnable)
        super.onDetachedFromWindow()
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = android.widget.Button::class.java.name
        info.text = label
        info.isClickable = true
    }

    private fun dp(value: Float): Float = value * density
}
