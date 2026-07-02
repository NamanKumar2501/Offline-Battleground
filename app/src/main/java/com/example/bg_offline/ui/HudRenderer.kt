package com.example.bg_offline.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.example.bg_offline.engine.GameWorld
import kotlin.math.roundToInt

/**
 * Draws the heads-up display: health/armor bars, ammo, weapon, remaining
 * enemies, match timer, mini compass, kill counter, FPS, crosshair, kill feed
 * and the pause button.
 */
class HudRenderer {

    private val bar = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val textR = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textAlign = Paint.Align.RIGHT
    }
    private val textC = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textAlign = Paint.Align.CENTER
    }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rect = RectF()

    // The pause button hit-box, exposed so GameView can test taps.
    val pauseButton = RectF()

    fun resize(w: Float, h: Float) {
        val s = h * 0.07f
        pauseButton.set(w - s - 16f, 16f, w - 16f, 16f + s)
    }

    fun draw(canvas: Canvas, world: GameWorld, fps: Int, showFps: Boolean) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        val p = world.player
        val unit = h * 0.018f

        // ---- Health bar ----
        val barW = w * 0.26f
        val barH = unit * 1.4f
        var bx = 20f
        var by = 22f
        drawBar(canvas, bx, by, barW, barH, p.hp / 100f, Color.rgb(60, 200, 90), "HP ${p.hp.roundToInt()}")

        // ---- Armor bar ----
        by += barH + 8f
        drawBar(canvas, bx, by, barW, barH, p.armor / 100f, Color.rgb(90, 160, 230), "ARMOR ${p.armor.roundToInt()}")

        // ---- Match timer (top centre) ----
        val mm = (world.timeLeft / 60f).toInt()
        val ss = (world.timeLeft % 60f).toInt()
        textC.textSize = unit * 2.2f
        textC.color = if (world.timeLeft < 30f) Color.rgb(230, 90, 80) else Color.WHITE
        canvas.drawText(String.format("%02d:%02d", mm, ss), w / 2f, unit * 2.6f, textC)
        textC.textSize = unit
        textC.color = Color.rgb(184, 199, 188)
        canvas.drawText("SURVIVE & ELIMINATE", w / 2f, unit * 4.0f, textC)

        // ---- Enemies remaining (top right block) ----
        textR.textSize = unit * 1.7f
        textR.color = Color.rgb(232, 179, 57)
        canvas.drawText("ENEMIES  ${world.enemiesAlive}", w - 20f - pauseButton.width() - 16f, unit * 2.0f, textR)
        textR.textSize = unit * 1.2f
        textR.color = Color.WHITE
        canvas.drawText("KILLS  ${p.kills}", w - 20f - pauseButton.width() - 16f, unit * 3.6f, textR)

        if (showFps) {
            textR.textSize = unit
            textR.color = Color.rgb(160, 220, 160)
            canvas.drawText("FPS $fps", w - 20f - pauseButton.width() - 16f, unit * 5.0f, textR)
        }

        // ---- Ammo + weapon (bottom centre-left) ----
        val wpn = p.weapon
        text.textSize = unit * 2.0f
        text.color = Color.WHITE
        val ammoStr = if (wpn.isReloading) "RELOADING..."
        else "${wpn.ammoInMag} / ${wpn.reserveAmmo}"
        canvas.drawText(ammoStr, 24f, h - 26f, text)
        text.textSize = unit * 1.3f
        text.color = Color.rgb(232, 179, 57)
        canvas.drawText(wpn.type.displayName, 24f, h - 26f - unit * 2.2f, text)

        // Weapon slot indicators.
        var sx = 24f
        val sy = h - 26f - unit * 4.2f
        for ((i, weap) in p.weapons.withIndex()) {
            bar.style = Paint.Style.FILL
            bar.color = if (i == p.currentIndex) Color.argb(220, 232, 179, 57) else Color.argb(120, 70, 70, 70)
            rect.set(sx, sy, sx + unit * 2.4f, sy + unit * 1.6f)
            canvas.drawRoundRect(rect, 6f, 6f, bar)
            textC.textSize = unit * 0.9f
            textC.color = if (i == p.currentIndex) Color.BLACK else Color.WHITE
            canvas.drawText(shortName(weap.type.displayName), rect.centerX(), rect.centerY() + unit * 0.3f, textC)
            sx += unit * 2.7f
        }

        // ---- Mini compass (top, under timer) ----
        drawCompass(canvas, w / 2f, h - unit * 3f, unit * 1.6f, world, h)

        // ---- Crosshair ----
        drawCrosshair(canvas, w / 2f, h / 2f, unit)

        // ---- Kill feed ----
        textC.textAlign = Paint.Align.CENTER
        var ky = h * 0.18f
        for (k in world.killFeed) {
            textC.textSize = unit * 1.3f
            textC.color = if (k.headshot) Color.rgb(232, 120, 57) else Color.rgb(230, 230, 230)
            canvas.drawText(k.text, w / 2f, ky, textC)
            ky += unit * 1.7f
        }

        // ---- Damage vignette ----
        if (p.hitFlash > 0f) {
            bar.style = Paint.Style.FILL
            bar.color = Color.argb((p.hitFlash * 140f).toInt().coerceIn(0, 140), 200, 0, 0)
            canvas.drawRect(0f, 0f, w, h, bar)
        }

        // ---- Pause button ----
        bar.style = Paint.Style.FILL
        bar.color = Color.argb(140, 20, 40, 28)
        canvas.drawRoundRect(pauseButton, 8f, 8f, bar)
        stroke.color = Color.WHITE; stroke.strokeWidth = 4f
        val pb = pauseButton
        val barW2 = pb.width() * 0.16f
        canvas.drawRect(pb.centerX() - barW2 * 1.6f, pb.top + pb.height() * 0.28f,
            pb.centerX() - barW2 * 0.4f, pb.bottom - pb.height() * 0.28f, stroke)
        canvas.drawRect(pb.centerX() + barW2 * 0.4f, pb.top + pb.height() * 0.28f,
            pb.centerX() + barW2 * 1.6f, pb.bottom - pb.height() * 0.28f, stroke)
    }

    private fun drawBar(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, frac: Float, color: Int, label: String) {
        bar.style = Paint.Style.FILL
        bar.color = Color.argb(150, 0, 0, 0)
        rect.set(x, y, x + w, y + h)
        canvas.drawRoundRect(rect, 6f, 6f, bar)
        bar.color = color
        rect.set(x, y, x + w * frac.coerceIn(0f, 1f), y + h)
        canvas.drawRoundRect(rect, 6f, 6f, bar)
        stroke.color = Color.argb(200, 255, 255, 255); stroke.strokeWidth = 2f
        rect.set(x, y, x + w, y + h)
        canvas.drawRoundRect(rect, 6f, 6f, stroke)
        text.textSize = h * 0.72f
        text.color = Color.WHITE
        canvas.drawText(label, x + 10f, y + h * 0.74f, text)
    }

    private fun drawCompass(canvas: Canvas, cx: Float, cy: Float, r: Float, world: GameWorld, screenH: Float) {
        bar.style = Paint.Style.FILL
        bar.color = Color.argb(120, 0, 0, 0)
        canvas.drawCircle(cx, cy, r, bar)
        stroke.color = Color.argb(200, 232, 179, 57); stroke.strokeWidth = 3f
        canvas.drawCircle(cx, cy, r, stroke)
        textC.textSize = r * 0.5f
        textC.color = Color.WHITE
        canvas.drawText("N", cx, cy - r + r * 0.5f, textC)

        // Plot nearest few enemies as blips relative to the player facing up = north.
        val p = world.player
        bar.color = Color.rgb(230, 80, 70)
        for (e in world.enemies) {
            if (!e.alive) continue
            var dx = e.x - p.x
            var dy = e.y - p.y
            val d = Math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
            if (d < 1f) continue
            val maxD = 1200f
            val rr = (d / maxD).coerceAtMost(1f) * (r - 6f)
            dx /= d; dy /= d
            canvas.drawCircle(cx + dx * rr, cy + dy * rr, 4f, bar)
        }
    }

    private fun drawCrosshair(canvas: Canvas, cx: Float, cy: Float, unit: Float) {
        stroke.color = Color.argb(220, 255, 255, 255)
        stroke.strokeWidth = 3f
        val g = unit * 0.7f
        val l = unit * 1.3f
        canvas.drawLine(cx - g - l, cy, cx - g, cy, stroke)
        canvas.drawLine(cx + g, cy, cx + g + l, cy, stroke)
        canvas.drawLine(cx, cy - g - l, cx, cy - g, stroke)
        canvas.drawLine(cx, cy + g, cx, cy + g + l, stroke)
        bar.style = Paint.Style.FILL
        bar.color = Color.argb(220, 232, 179, 57)
        canvas.drawCircle(cx, cy, 2.5f, bar)
    }

    private fun shortName(name: String): String = when (name) {
        "Assault Rifle" -> "AR"
        "Sniper" -> "SNP"
        "SMG" -> "SMG"
        "Shotgun" -> "SHG"
        else -> name.take(3).uppercase()
    }
}
