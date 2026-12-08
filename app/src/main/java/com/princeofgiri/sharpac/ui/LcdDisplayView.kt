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
import android.view.View
import androidx.core.content.ContextCompat
import com.princeofgiri.sharpac.R
import com.princeofgiri.sharpac.protocol.AcMode
import com.princeofgiri.sharpac.protocol.AcState
import com.princeofgiri.sharpac.protocol.FanSpeed
import com.princeofgiri.sharpac.protocol.SharpModel
import com.princeofgiri.sharpac.protocol.SwingMode
import com.princeofgiri.sharpac.protocol.TimerType
import java.util.Locale
import kotlin.math.min

/**
 * Faux monochrome LCD, drawn with canvas primitives. Keeping the display as a
 * single custom view lets the layout stay readable on narrow phones while the
 * LCD still looks like the segmented Sharp panel.
 */
class LcdDisplayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var acState: AcState = AcState()
    private var sending: Boolean = false

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity
    private val bezelRect = RectF()
    private val screenRect = RectF()
    private val screenPath = Path()
    private val iconPath = Path()
    private val ovalRect = RectF()

    private val digitTypeface: Typeface = try {
        Typeface.createFromAsset(context.assets, "fonts/DSEG7Classic-Bold.ttf")
    } catch (_: Throwable) {
        Typeface.MONOSPACE
    }
    private val labelTypeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val condensedTypeface = Typeface.create("sans-serif-condensed", Typeface.NORMAL)

    private val bezelPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bezelStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
        color = ContextCompat.getColor(context, R.color.body_edge)
    }
    private val screenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val screenStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.1f)
        color = ContextCompat.getColor(context, R.color.lcd_glass_edge)
    }
    private val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val printedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = labelTypeface
        textSize = sp(7.5f)
        letterSpacing = 0.14f
        color = ContextCompat.getColor(context, R.color.ink_soft)
    }
    private val lcdTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = digitTypeface
        textAlign = Paint.Align.CENTER
    }
    private val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = condensedTypeface
        textSize = sp(8.5f)
    }
    private val tinyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = labelTypeface
        textSize = sp(7.2f)
        letterSpacing = 0.06f
    }
    private val iconStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = dp(1.25f)
    }
    private val iconFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(0.8f)
    }

    private val lcdInk = ContextCompat.getColor(context, R.color.lcd_ink)
    private val lcdInkSoft = ContextCompat.getColor(context, R.color.lcd_ink_soft)
    private val lcdDim = ContextCompat.getColor(context, R.color.lcd_ink_dim)
    private val lcdGlassTop = ContextCompat.getColor(context, R.color.lcd_glass_top)
    private val lcdGlassBottom = ContextCompat.getColor(context, R.color.lcd_glass_bottom)
    private val bezelLight = ContextCompat.getColor(context, R.color.lcd_bezel_light)
    private val bezelDark = ContextCompat.getColor(context, R.color.lcd_bezel_dark)

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        isClickable = false
        updateContentDescription()
    }

    fun setAcState(state: AcState) {
        acState = state.normalized()
        updateContentDescription()
        invalidate()
    }

    fun setSending(value: Boolean) {
        if (sending == value) return
        sending = value
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutGeometry(w, h)
    }

    private fun layoutGeometry(w: Int, h: Int) {
        val pad = dp(2f)
        bezelRect.set(pad, pad, w - pad, h - pad)

        val labelSpace = dp(18f)
        screenRect.set(
            dp(11f),
            labelSpace,
            w - dp(11f),
            h - dp(8f)
        )
        screenPath.reset()
        screenPath.addRoundRect(
            screenRect,
            dp(11f),
            dp(11f),
            Path.Direction.CW
        )

        bezelPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            bezelLight, bezelDark, Shader.TileMode.CLAMP
        )
        screenPaint.shader = LinearGradient(
            0f, screenRect.top, 0f, screenRect.bottom,
            lcdGlassTop, lcdGlassBottom, Shader.TileMode.CLAMP
        )
        glassPaint.shader = LinearGradient(
            screenRect.left, screenRect.top,
            screenRect.right, screenRect.bottom,
            intArrayOf(
                Color.TRANSPARENT,
                Color.TRANSPARENT,
                ContextCompat.getColor(context, R.color.lcd_highlight)
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return

        canvas.drawRoundRect(bezelRect, dp(20f), dp(20f), bezelPaint)
        canvas.drawRoundRect(bezelRect, dp(20f), dp(20f), bezelStroke)

        drawPrintedLabels(canvas)

        // Recessed edge and glass.
        canvas.drawRoundRect(screenRect, dp(11f), dp(11f), screenPaint)
        canvas.save()
        canvas.clipPath(screenPath)
        canvas.drawRoundRect(screenRect, dp(11f), dp(11f), glassPaint)
        canvas.restore()
        canvas.drawRoundRect(screenRect, dp(11f), dp(11f), screenStroke)

        val active = acState.power
        val ink = if (active) lcdInk else lcdDim
        val softInk = if (active) lcdInkSoft else lcdDim
        lcdTextPaint.color = ink
        smallPaint.color = softInk
        tinyPaint.color = softInk
        iconStroke.color = ink
        iconFill.color = ink

        drawMode(canvas, ink)
        drawTemperature(canvas, ink)
        drawFan(canvas, ink, softInk)
        drawStatusLine(canvas, ink, softInk, active)

        if (sending) {
            val ledPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ContextCompat.getColor(context, R.color.led_on)
            }
            canvas.drawCircle(
                screenRect.right - dp(14f),
                dp(10f),
                dp(2.6f),
                ledPaint
            )
        }
    }

    private fun drawPrintedLabels(canvas: Canvas) {
        val baseline = screenRect.top - dp(5f)
        printedPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(
            context.getString(R.string.lcd_mode),
            screenRect.left + dp(2f),
            baseline,
            printedPaint
        )
        printedPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(
            context.getString(R.string.lcd_temp),
            screenRect.left + screenRect.width() * 0.43f,
            baseline,
            printedPaint
        )
        printedPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(
            context.getString(R.string.lcd_fan),
            screenRect.right - dp(2f),
            baseline,
            printedPaint
        )
    }

    private fun drawMode(canvas: Canvas, ink: Int) {
        val cx = screenRect.left + dp(24f)
        val cy = screenRect.top + dp(25f)
        val mode = acState.effectiveMode()
        val r = dp(7.5f)

        when {
            acState.clean -> drawDrop(canvas, cx, cy, r)
            mode == AcMode.COOL -> drawSnowflake(canvas, cx, cy, r)
            mode == AcMode.DRY -> drawDrop(canvas, cx, cy, r)
            mode == AcMode.HEAT -> drawSun(canvas, cx, cy, r)
            mode == AcMode.FAN -> drawFanGlyph(canvas, cx, cy, r)
            else -> {
                smallPaint.color = ink
                smallPaint.textAlign = Paint.Align.CENTER
                smallPaint.textSize = sp(10f)
                canvas.drawText("A", cx, cy + sp(4f), smallPaint)
            }
        }

        val label = when {
            acState.clean -> "CLEAN"
            mode == AcMode.COOL -> "COOL"
            mode == AcMode.DRY -> "DRY"
            mode == AcMode.HEAT -> "HEAT"
            mode == AcMode.FAN -> "FAN"
            else -> "AUTO"
        }
        tinyPaint.color = ink
        tinyPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(label, cx, screenRect.top + dp(46f), tinyPaint)
    }

    private fun drawTemperature(canvas: Canvas, ink: Int) {
        val temperature = acState.displayTemperature()
        val text = temperature?.toString() ?: "--"
        val availableWidth = screenRect.width() * 0.46f
        var textSize = min(sp(46f), screenRect.height() * 0.52f)
        lcdTextPaint.textSize = textSize
        lcdTextPaint.color = ink
        while (lcdTextPaint.measureText(text) > availableWidth && textSize > sp(18f)) {
            textSize -= sp(1.5f)
            lcdTextPaint.textSize = textSize
        }

        val cx = screenRect.left + screenRect.width() * 0.47f
        val baseline = screenRect.top + screenRect.height() * 0.64f
        canvas.drawText(text, cx, baseline, lcdTextPaint)

        val textWidth = lcdTextPaint.measureText(text)
        smallPaint.color = ink
        smallPaint.textAlign = Paint.Align.LEFT
        smallPaint.textSize = sp(10f)
        canvas.drawText(
            "°C",
            cx + textWidth / 2f + dp(3f),
            baseline - textSize * 0.38f,
            smallPaint
        )

        if (!acState.power) {
            tinyPaint.color = ink
            tinyPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("OFF", cx, baseline + dp(15f), tinyPaint)
        } else if (acState.turbo) {
            tinyPaint.color = ink
            tinyPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("JET", cx, baseline + dp(15f), tinyPaint)
        }
    }

    private fun drawFan(canvas: Canvas, ink: Int, softInk: Int) {
        val right = screenRect.right - dp(14f)
        val top = screenRect.top + dp(13f)

        val activeBars = when (acState.fan) {
            FanSpeed.AUTO -> 4
            FanSpeed.LOW -> 1
            FanSpeed.MEDIUM -> 2
            FanSpeed.HIGH -> 3
            FanSpeed.MAX -> 4
        }
        val barWidth = dp(3f)
        val gap = dp(2.4f)
        val baseline = top + dp(27f)
        for (i in 0 until 4) {
            val barRight = right - (3 - i) * (barWidth + gap)
            val barHeight = dp(4f + i * 3.2f)
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (i < activeBars) ink else softInk
                alpha = if (i < activeBars) 255 else 85
            }
            canvas.drawRoundRect(
                RectF(
                    barRight - barWidth,
                    baseline - barHeight,
                    barRight,
                    baseline
                ),
                barWidth / 2f,
                barWidth / 2f,
                barPaint
            )
        }

        tinyPaint.color = softInk
        tinyPaint.textAlign = Paint.Align.RIGHT
        val fanText = when (acState.fan) {
            FanSpeed.AUTO -> "AUTO"
            FanSpeed.LOW -> "LOW"
            FanSpeed.MEDIUM -> "MED"
            FanSpeed.HIGH -> "HIGH"
            FanSpeed.MAX -> "MAX"
        }
        canvas.drawText(fanText, right, baseline + dp(11f), tinyPaint)
    }

    private fun drawStatusLine(canvas: Canvas, ink: Int, softInk: Int, active: Boolean) {
        val lineY = screenRect.bottom - dp(21f)
        linePaint.color = softInk
        linePaint.alpha = 90
        canvas.drawLine(
            screenRect.left + dp(10f),
            lineY,
            screenRect.right - dp(10f),
            lineY,
            linePaint
        )

        val baseline = screenRect.bottom - dp(7f)
        tinyPaint.color = softInk
        tinyPaint.textAlign = Paint.Align.LEFT
        val timerText = if (acState.timer.enabled) {
            val type = if (acState.timer.type == TimerType.ON) "ON" else "OFF"
            "TIMER $type ${formatMinutes(acState.timer.minutes)}"
        } else {
            "TIMER --"
        }
        canvas.drawText(timerText, screenRect.left + dp(10f), baseline, tinyPaint)

        tinyPaint.textAlign = Paint.Align.RIGHT
        tinyPaint.color = ink
        val status = if (!active) {
            "OFF"
        } else {
            val items = mutableListOf<String>()
            if (acState.ion) items += "ION"
            if (acState.swing != SwingMode.OFF) items += "SWING"
            if (acState.turbo) items += "JET"
            if (acState.clean) items += "CLEAN"
            if (acState.auxOn) {
                items += if (acState.model == SharpModel.A907) "ECONO" else "DISP"
            }
            if (items.isEmpty()) "ON" else items.joinToString("  ")
        }
        canvas.drawText(status, screenRect.right - dp(10f), baseline, tinyPaint)
    }

    private fun drawSnowflake(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        canvas.save()
        canvas.translate(cx, cy)
        for (i in 0 until 3) {
            canvas.rotate(if (i == 0) 0f else 60f)
            canvas.drawLine(-r, 0f, r, 0f, iconStroke)
            val branch = r * 0.42f
            canvas.drawLine(r, 0f, r - branch * 0.7f, -branch, iconStroke)
            canvas.drawLine(r, 0f, r - branch * 0.7f, branch, iconStroke)
            canvas.drawLine(-r, 0f, -r + branch * 0.7f, -branch, iconStroke)
            canvas.drawLine(-r, 0f, -r + branch * 0.7f, branch, iconStroke)
        }
        canvas.restore()
    }

    private fun drawDrop(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        iconPath.reset()
        iconPath.moveTo(cx, cy - r)
        iconPath.cubicTo(
            cx + r * 0.85f, cy - r * 0.1f,
            cx + r * 0.72f, cy + r * 0.9f,
            cx, cy + r * 0.9f
        )
        iconPath.cubicTo(
            cx - r * 0.72f, cy + r * 0.9f,
            cx - r * 0.85f, cy - r * 0.1f,
            cx, cy - r
        )
        iconPath.close()
        canvas.drawPath(iconPath, iconFill)
    }

    private fun drawSun(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        canvas.drawCircle(cx, cy, r * 0.48f, iconFill)
        canvas.save()
        canvas.translate(cx, cy)
        for (i in 0 until 8) {
            canvas.rotate(if (i == 0) 0f else 45f)
            canvas.drawLine(r * 0.68f, 0f, r, 0f, iconStroke)
        }
        canvas.restore()
    }

    private fun drawFanGlyph(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val bladePath = Path()
        for (i in 0 until 4) {
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(90f * i + 20f)
            bladePath.reset()
            bladePath.addOval(
                RectF(-r * 0.16f, -r * 0.95f, r * 0.5f, -r * 0.15f),
                Path.Direction.CW
            )
            canvas.drawPath(bladePath, iconFill)
            canvas.restore()
        }
        canvas.drawCircle(cx, cy, r * 0.16f, iconFill)
    }

    private fun formatMinutes(minutes: Int): String =
        String.format(Locale.US, "%d:%02d", minutes / 60, minutes % 60)

    private fun updateContentDescription() {
        val s = acState
        val mode = when {
            s.clean -> "Clean"
            s.effectiveMode() == AcMode.COOL -> "Cool"
            s.effectiveMode() == AcMode.DRY -> "Dry"
            s.effectiveMode() == AcMode.HEAT -> "Heat"
            s.effectiveMode() == AcMode.FAN -> "Fan"
            else -> "Auto"
        }
        val fan = when (s.fan) {
            FanSpeed.AUTO -> "Auto"
            FanSpeed.LOW -> "Low"
            FanSpeed.MEDIUM -> "Medium"
            FanSpeed.HIGH -> "High"
            FanSpeed.MAX -> "Max"
        }
        val temperature = s.displayTemperature()?.let { "$it derajat Celsius" }
            ?: "suhu tidak diatur"
        val status = StringBuilder()
        status.append(if (s.power) "AC menyala" else "AC mati")
        status.append(", mode ").append(mode)
        status.append(", ").append(temperature)
        status.append(", kipas ").append(fan)
        if (s.timer.enabled) {
            val type = if (s.timer.type == TimerType.ON) "menyala" else "mati"
            status.append(", timer ").append(type).append(' ')
                .append(formatMinutes(s.timer.minutes))
        }
        if (s.ion) status.append(", ion aktif")
        if (s.turbo) status.append(", turbo aktif")
        if (s.clean) status.append(", mode clean aktif")
        contentDescription = status.toString()
    }

    private fun dp(value: Float): Float = value * density
    private fun sp(value: Float): Float = value * scaledDensity
}
