package com.example.tonekit

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.*
import kotlin.random.Random

/** Round power button with a lively animated spectrum/ring effect when active. */
class PowerButtonView(context: Context) : View(context) {
    var active: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            if (value) startAnim() else stopAnim()
            invalidate()
        }
    var onToggle: ((Boolean) -> Unit)? = null

    private var phase = 0f
    private var pulse = 0f
    private val bars = 48
    private val peaks = FloatArray(bars)
    private val seeds = FloatArray(bars) { Random.nextFloat() * 10f }

    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1600
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            phase += 0.085f
            pulse = (sin(phase * 1.3f) + 1f) / 2f
            for (i in 0 until bars) {
                val target = (sin(phase * 2.1f + seeds[i]) + 1f) * 0.28f +
                    (sin(phase * 4.7f + i * 0.31f) + 1f) * 0.22f +
                    (sin(phase * 1.1f - i * 0.17f) + 1f) * 0.18f
                peaks[i] = peaks[i] * 0.72f + target * 0.28f
            }
            invalidate()
        }
    }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val c1 = Color.parseColor("#63F2C7")
    private val c2 = Color.parseColor("#5BC0FF")
    private val c3 = Color.parseColor("#C084FC")
    private val inactive = Color.parseColor("#455A64")
    private val dark = Color.parseColor("#121B25")

    fun setActiveSilent(value: Boolean) {
        if (active == value) return
        val old = onToggle
        onToggle = null
        active = value
        onToggle = old
    }

    private fun startAnim() { if (!anim.isStarted) anim.start() else anim.resume() }
    private fun stopAnim() { if (anim.isStarted) anim.pause(); phase = 0f; pulse = 0f; peaks.fill(0f) }

    override fun onMeasure(w: Int, h: Int) {
        val s = resolveSize(dp(138).toInt(), w)
        setMeasuredDimension(s, resolveSize(s, h))
    }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val r = min(cx, cy) - dp(10)
        val main = if (active) c1 else inactive

        if (active) {
            // outer aura
            glowPaint.shader = RadialGradient(cx, cy, r + dp(28),
                intArrayOf(Color.argb((90 + 60 * pulse).toInt(), 99, 242, 199),
                    Color.argb((40 + 30 * pulse).toInt(), 91, 192, 255), Color.TRANSPARENT),
                floatArrayOf(0.2f, 0.55f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r + dp(28), glowPaint)

            // rotating dashed ring
            ringPaint.style = Paint.Style.STROKE
            ringPaint.strokeWidth = dp(2.5f)
            ringPaint.color = Color.argb((120 + 80 * pulse).toInt(), 91, 192, 255)
            ringPaint.pathEffect = DashPathEffect(floatArrayOf(dp(8), dp(10)), phase * dp(10))
            c.drawCircle(cx, cy, r + dp(6), ringPaint)
            ringPaint.pathEffect = null
        }

        bgPaint.shader = RadialGradient(cx - r * 0.25f, cy - r * 0.35f, r * 1.8f,
            intArrayOf(Color.parseColor("#2A3D52"), dark), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, bgPaint)

        ringPaint.style = Paint.Style.STROKE
        ringPaint.strokeWidth = dp(3.5f)
        ringPaint.color = Color.argb(if (active) 230 else 80, Color.red(main), Color.green(main), Color.blue(main))
        c.drawCircle(cx, cy, r - dp(2), ringPaint)

        if (active) drawVisualizer(c, cx, cy, r)

        drawPowerIcon(c, cx, cy - dp(6), r * 0.2f, main)
        textPaint.color = if (active) c1 else Color.parseColor("#90A4AE")
        textPaint.textSize = r * 0.15f
        c.drawText(if (active) "AÇIK" else "KAPALI", cx, cy + r * 0.58f, textPaint)
    }

    private fun drawVisualizer(c: Canvas, cx: Float, cy: Float, r: Float) {
        val inner = r * 0.50f
        val maxH = r * 0.30f
        for (i in 0 until bars) {
            val a = i * 360f / bars - 90f
            val rad = Math.toRadians(a.toDouble())
            val v = peaks[i].coerceIn(0f, 1f)
            val h = dp(4) + maxH * v
            val x1 = cx + cos(rad).toFloat() * inner
            val y1 = cy + sin(rad).toFloat() * inner
            val x2 = cx + cos(rad).toFloat() * (inner + h)
            val y2 = cy + sin(rad).toFloat() * (inner + h)
            val mix = (sin(phase + i * 0.2f) + 1f) / 2f
            barPaint.strokeWidth = dp(2.6f)
            barPaint.color = blend(if (mix < 0.5f) c1 else c2, if (mix < 0.5f) c2 else c3, mix)
            barPaint.alpha = (140 + 115 * v).toInt().coerceIn(0, 255)
            c.drawLine(x1, y1, x2, y2, barPaint)
        }

        // inner particles
        for (i in 0 until 10) {
            val a = phase * (0.6f + i * 0.07f) + i * 0.63f
            val pr = r * (0.30f + 0.08f * sin(phase + i))
            val px = cx + cos(a) * pr
            val py = cy + sin(a) * pr
            particlePaint.color = blend(c2, c1, (i % 3) / 2f)
            particlePaint.alpha = (80 + 100 * ((sin(phase * 2 + i) + 1f) / 2f)).toInt()
            c.drawCircle(px, py, dp(1.8f + (i % 3) * 0.5f), particlePaint)
        }

        // pulsing inner ring
        ringPaint.pathEffect = null
        ringPaint.strokeWidth = dp(1.5f)
        ringPaint.color = Color.argb((50 + 90 * pulse).toInt(), 192, 132, 252)
        c.drawCircle(cx, cy, r * 0.42f + dp(2) * pulse, ringPaint)
    }

    private fun drawPowerIcon(c: Canvas, cx: Float, cy: Float, ir: Float, color: Int) {
        iconPaint.strokeWidth = dp(3.2f)
        iconPaint.color = color
        iconPaint.setShadowLayer(if (active) dp(8) else 0f, 0f, 0f, color)
        c.drawLine(cx, cy - ir, cx, cy - ir * 0.1f, iconPaint)
        val arc = RectF(cx - ir, cy - ir * 0.72f, cx + ir, cy + ir * 1.28f)
        c.drawArc(arc, -60f, 300f, false, iconPaint)
        iconPaint.clearShadowLayer()
    }

    private fun blend(a: Int, b: Int, t: Float): Int {
        val tt = t.coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(a) + (Color.red(b) - Color.red(a)) * tt).toInt(),
            (Color.green(a) + (Color.green(b) - Color.green(a)) * tt).toInt(),
            (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * tt).toInt())
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { isPressed = true; animate().scaleX(0.95f).scaleY(0.95f).setDuration(90).start(); return true }
            MotionEvent.ACTION_UP -> {
                isPressed = false; animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                val dx = e.x - width / 2f; val dy = e.y - height / 2f
                if (dx * dx + dy * dy <= (min(width, height) / 2f).pow(2)) { active = !active; onToggle?.invoke(active) }
                return true
            }
            MotionEvent.ACTION_CANCEL -> { isPressed = false; animate().scaleX(1f).scaleY(1f).setDuration(120).start(); return true }
        }
        return super.onTouchEvent(e)
    }

    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }
    private fun dp(v: Int): Float = v * resources.displayMetrics.density
    private fun dp(v: Float): Float = v * resources.displayMetrics.density
}
