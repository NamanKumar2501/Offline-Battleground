package com.example.bg_offline.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.math.sin
import kotlin.random.Random

/**
 * Animated, self-contained menu background: a drifting parallax battlefield of
 * silhouetted hills, floating embers and tracer streaks. Pure Canvas, no assets.
 */
class MenuBackgroundView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val rng = Random(42)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var t = 0f
    private var sky: LinearGradient? = null

    private class Ember(var x: Float, var y: Float, var speed: Float, var size: Float, var phase: Float)
    private val embers = ArrayList<Ember>()

    private class Tracer(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float)
    private val tracers = ArrayList<Tracer>()
    private var tracerTimer = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        sky = LinearGradient(0f, 0f, 0f, h.toFloat(),
            intArrayOf(Color.rgb(20, 30, 40), Color.rgb(40, 35, 30), Color.rgb(14, 26, 18)),
            null, Shader.TileMode.CLAMP)
        embers.clear()
        repeat(40) {
            embers.add(Ember(rng.nextFloat() * w, rng.nextFloat() * h,
                12f + rng.nextFloat() * 30f, 2f + rng.nextFloat() * 4f, rng.nextFloat() * 6f))
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        t += 0.016f

        // Sky.
        paint.shader = sky
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        // Sun / moon glow.
        paint.color = Color.argb(60, 232, 179, 57)
        canvas.drawCircle(w * 0.78f, h * 0.28f, h * 0.18f, paint)
        paint.color = Color.argb(120, 232, 179, 57)
        canvas.drawCircle(w * 0.78f, h * 0.28f, h * 0.09f, paint)

        // Parallax hill silhouettes.
        drawHills(canvas, w, h, h * 0.72f, Color.rgb(26, 44, 30), t * 8f, 0.10f)
        drawHills(canvas, w, h, h * 0.82f, Color.rgb(18, 32, 22), t * 14f, 0.16f)
        drawHills(canvas, w, h, h * 0.92f, Color.rgb(10, 22, 14), t * 22f, 0.22f)

        // Embers.
        for (e in embers) {
            e.y -= e.speed * 0.016f
            e.phase += 0.04f
            if (e.y < -10f) { e.y = h + 10f; e.x = rng.nextFloat() * w }
            val ex = e.x + sin(e.phase) * 8f
            paint.color = Color.argb((150 + sin(e.phase) * 80).toInt().coerceIn(0, 255), 235, 150, 60)
            canvas.drawCircle(ex, e.y, e.size, paint)
        }

        // Occasional tracer streaks.
        tracerTimer -= 0.016f
        if (tracerTimer <= 0f) {
            tracerTimer = 0.6f + rng.nextFloat() * 1.4f
            val fromLeft = rng.nextBoolean()
            val sx = if (fromLeft) -20f else w + 20f
            val sy = h * (0.3f + rng.nextFloat() * 0.4f)
            val dir = if (fromLeft) 1f else -1f
            tracers.add(Tracer(sx, sy, dir * (600f + rng.nextFloat() * 300f),
                (rng.nextFloat() - 0.5f) * 120f, 1.2f))
        }
        paint.strokeWidth = 3f
        val it = tracers.iterator()
        while (it.hasNext()) {
            val tr = it.next()
            tr.x += tr.vx * 0.016f
            tr.y += tr.vy * 0.016f
            tr.life -= 0.016f
            if (tr.life <= 0f) { it.remove(); continue }
            paint.color = Color.argb((tr.life * 200).toInt().coerceIn(0, 255), 255, 220, 120)
            canvas.drawLine(tr.x - tr.vx * 0.02f, tr.y - tr.vy * 0.02f, tr.x, tr.y, paint)
        }

        postInvalidateOnAnimation()
    }

    private fun drawHills(canvas: Canvas, w: Float, h: Float, baseY: Float, color: Int, offset: Float, amp: Float) {
        paint.color = color
        val path = android.graphics.Path()
        path.moveTo(0f, h)
        var x = 0f
        while (x <= w) {
            val y = baseY + sin((x + offset) * 0.004f) * h * amp
            path.lineTo(x, y)
            x += 20f
        }
        path.lineTo(w, h)
        path.close()
        canvas.drawPath(path, paint)
    }
}
