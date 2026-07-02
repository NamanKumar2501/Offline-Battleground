package com.example.bg_offline.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.bg_offline.engine.InputState
import com.example.bg_offline.engine.Vec2

/**
 * On-screen touch controls: a floating virtual joystick on the left for
 * movement and action buttons on the right (Fire, Aim, Sprint, Reload, Jump,
 * Switch). Translates multi-touch pointers into an [InputState].
 */
class Controls(private val input: InputState) {

    private var w = 0f
    private var h = 0f

    // Joystick state.
    private var stickPointer = -1
    private var baseX = 0f
    private var baseY = 0f
    private var knobX = 0f
    private var knobY = 0f
    private val stickRadius get() = h * 0.16f
    private val knobRadius get() = h * 0.07f

    private class Btn(val id: String, var cx: Float = 0f, var cy: Float = 0f, var r: Float = 0f, val label: String)

    private val buttons = listOf(
        Btn("fire", label = "FIRE"),
        Btn("aim", label = "AIM"),
        Btn("reload", label = "RELOAD"),
        Btn("sprint", label = "RUN"),
        Btn("jump", label = "JUMP"),
        Btn("switch", label = "SWAP")
    )

    // pointerId -> control id ("stick" or a button id)
    private val pointerMap = HashMap<Int, String>()
    private val pressed = HashSet<String>()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
    }

    fun resize(width: Float, height: Float) {
        w = width; h = height
        val r = h * 0.085f
        val margin = h * 0.06f
        // Right cluster.
        val fire = buttons.first { it.id == "fire" }
        fire.r = h * 0.12f
        fire.cx = w - margin - fire.r
        fire.cy = h - margin - fire.r

        val aim = buttons.first { it.id == "aim" }
        aim.r = r; aim.cx = fire.cx - fire.r - r - 14f; aim.cy = fire.cy

        val reload = buttons.first { it.id == "reload" }
        reload.r = r; reload.cx = fire.cx; reload.cy = fire.cy - fire.r - r - 14f

        val sprint = buttons.first { it.id == "sprint" }
        sprint.r = r; sprint.cx = aim.cx; sprint.cy = aim.cy - r - r - 14f

        val jump = buttons.first { it.id == "jump" }
        jump.r = r; jump.cx = reload.cx - r - r - 14f; jump.cy = reload.cy - r * 0.4f

        val swap = buttons.first { it.id == "switch" }
        swap.r = r * 0.85f; swap.cx = sprint.cx - r - 10f; swap.cy = h - margin - swap.r
    }

    // ---- Touch handling ----

    fun onDown(pointerId: Int, x: Float, y: Float) {
        val btn = hitButton(x, y)
        if (btn != null) {
            pointerMap[pointerId] = btn.id
            press(btn.id)
            return
        }
        if (stickPointer == -1 && x < w * 0.5f) {
            stickPointer = pointerId
            pointerMap[pointerId] = "stick"
            baseX = x; baseY = y; knobX = x; knobY = y
        }
    }

    fun onMove(pointerId: Int, x: Float, y: Float) {
        if (pointerMap[pointerId] == "stick") {
            var dx = x - baseX
            var dy = y - baseY
            val d = Vec2.len(dx, dy)
            val max = stickRadius
            if (d > max) { dx = dx / d * max; dy = dy / d * max }
            knobX = baseX + dx
            knobY = baseY + dy
            input.moveX = dx / max
            input.moveY = dy / max
        }
    }

    fun onUp(pointerId: Int) {
        when (val id = pointerMap.remove(pointerId)) {
            null -> {}
            "stick" -> {
                stickPointer = -1
                input.moveX = 0f; input.moveY = 0f
            }
            else -> release(id)
        }
    }

    fun reset() {
        pointerMap.clear()
        pressed.clear()
        stickPointer = -1
        input.reset()
    }

    private fun press(id: String) {
        pressed.add(id)
        when (id) {
            "fire" -> input.firing = true
            "aim" -> input.aiming = true
            "sprint" -> input.sprinting = true
            "reload" -> input.reloadRequested = true
            "jump" -> input.jumpRequested = true
            "switch" -> input.switchWeaponRequested = true
        }
    }

    private fun release(id: String) {
        pressed.remove(id)
        when (id) {
            "fire" -> input.firing = false
            "aim" -> input.aiming = false
            "sprint" -> input.sprinting = false
        }
    }

    private fun hitButton(x: Float, y: Float): Btn? {
        for (b in buttons) {
            if (Vec2.distSq(x, y, b.cx, b.cy) <= b.r * b.r) return b
        }
        return null
    }

    // ---- Rendering ----

    fun draw(canvas: Canvas) {
        // Joystick.
        if (stickPointer != -1) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 4f
            paint.color = Color.argb(120, 255, 255, 255)
            canvas.drawCircle(baseX, baseY, stickRadius, paint)
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(150, 232, 179, 57)
            canvas.drawCircle(knobX, knobY, knobRadius, paint)
        } else {
            // Hint ring at default location.
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.color = Color.argb(50, 255, 255, 255)
            canvas.drawCircle(w * 0.18f, h - h * 0.22f, stickRadius, paint)
        }

        // Buttons.
        for (b in buttons) {
            val down = pressed.contains(b.id)
            paint.style = Paint.Style.FILL
            paint.color = when (b.id) {
                "fire" -> if (down) Color.argb(220, 215, 70, 60) else Color.argb(150, 180, 50, 45)
                "aim" -> if (down) Color.argb(220, 90, 160, 220) else Color.argb(140, 60, 110, 160)
                else -> if (down) Color.argb(210, 232, 179, 57) else Color.argb(130, 90, 90, 90)
            }
            canvas.drawCircle(b.cx, b.cy, b.r, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.color = Color.argb(160, 255, 255, 255)
            canvas.drawCircle(b.cx, b.cy, b.r, paint)
            text.textSize = b.r * 0.4f
            text.color = Color.WHITE
            canvas.drawText(b.label, b.cx, b.cy + text.textSize * 0.35f, text)
        }
    }
}
