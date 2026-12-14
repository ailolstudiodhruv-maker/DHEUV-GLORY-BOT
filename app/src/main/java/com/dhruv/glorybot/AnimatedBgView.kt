package com.dhruv.glorybot

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.math.sin
import kotlin.random.Random

/** Black background with a breathing yellow glow, drifting diagonal lines and rising embers. */
class AnimatedBgView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private class Ember(
        var x: Float,
        var y: Float,
        var r: Float,
        var speed: Float,
        var drift: Float,
        var phase: Float
    )

    private val embers = ArrayList<Ember>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var glow: RadialGradient? = null
    private var running = false
    private var lastNs = 0L
    private var time = 0f
    private val density = resources.displayMetrics.density

    init {
        linePaint.color = Color.argb(14, 255, 200, 61)
        linePaint.strokeWidth = 1.2f * density
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        glow = RadialGradient(
            w / 2f, h.toFloat(), h * 0.75f,
            intArrayOf(Color.argb(90, 255, 179, 0), Color.argb(0, 0, 0, 0)),
            null, Shader.TileMode.CLAMP
        )
        embers.clear()
        for (i in 0 until 38) {
            embers.add(newEmber(w, h, true))
        }
    }

    private fun newEmber(w: Int, h: Int, anywhere: Boolean): Ember {
        val y = if (anywhere) Random.nextFloat() * h else h + Random.nextFloat() * 40f * density
        return Ember(
            Random.nextFloat() * w,
            y,
            (1f + Random.nextFloat() * 2.2f) * density,
            (14f + Random.nextFloat() * 36f) * density,
            (Random.nextFloat() - 0.5f) * 14f * density,
            Random.nextFloat() * 6.28f
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        running = true
        lastNs = 0L
        postInvalidateOnAnimation()
    }

    override fun onDetachedFromWindow() {
        running = false
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width
        val h = height
        if (w <= 0 || h <= 0) return

        val now = System.nanoTime()
        val dt = if (lastNs == 0L) 0.016f else ((now - lastNs) / 1_000_000_000f).coerceAtMost(0.05f)
        lastNs = now
        time += dt

        canvas.drawColor(Color.parseColor("#050505"))

        // breathing glow from the bottom
        val g = glow
        if (g != null) {
            paint.shader = g
            paint.alpha = (150 + 90 * sin(time * 1.3f)).toInt().coerceIn(0, 255)
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            paint.shader = null
            paint.alpha = 255
        }

        // drifting diagonal lines
        val gap = 46f * density
        val offset = (time * 18f * density) % gap
        var x = -h.toFloat() + offset
        while (x < w) {
            canvas.drawLine(x, h.toFloat(), x + h, 0f, linePaint)
            x += gap
        }

        // rising embers
        for (e in embers) {
            e.y -= e.speed * dt
            e.x += e.drift * dt
            if (e.y < -10f * density || e.x < -20f || e.x > w + 20f) {
                val n = newEmber(w, h, false)
                e.x = n.x; e.y = n.y; e.r = n.r; e.speed = n.speed; e.drift = n.drift; e.phase = n.phase
            }
            val flicker = 0.5f + 0.5f * sin(time * 2.2f + e.phase)
            paint.color = Color.argb((35 + 40 * flicker).toInt(), 255, 179, 0)
            canvas.drawCircle(e.x, e.y, e.r * 3f, paint)
            paint.color = Color.argb((120 + 120 * flicker).toInt().coerceAtMost(255), 255, 213, 79)
            canvas.drawCircle(e.x, e.y, e.r, paint)
        }

        if (running) postInvalidateOnAnimation()
    }
}
