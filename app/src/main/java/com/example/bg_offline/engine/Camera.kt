package com.example.bg_offline.engine

import kotlin.math.max
import kotlin.math.min

/**
 * A smoothly-following camera with screen-shake support.
 * Converts world coordinates to screen coordinates.
 */
class Camera(var viewportW: Float = 0f, var viewportH: Float = 0f) {

    // Top-left of the camera in world space.
    var x = 0f
    var y = 0f

    private var shakeTime = 0f
    private var shakeMag = 0f
    private var shakeX = 0f
    private var shakeY = 0f
    private var seed = 1234567

    fun resize(w: Float, h: Float) {
        viewportW = w; viewportH = h
    }

    /** Smoothly move so that (targetX, targetY) sits in the screen centre. */
    fun follow(targetX: Float, targetY: Float, dt: Float) {
        val desiredX = targetX - viewportW / 2f
        val desiredY = targetY - viewportH / 2f
        val lerp = min(1f, dt * 6f)
        x += (desiredX - x) * lerp
        y += (desiredY - y) * lerp

        // Clamp to world bounds so we never show outside the map.
        x = clamp(x, 0f, max(0f, GameConfig.WORLD_W - viewportW))
        y = clamp(y, 0f, max(0f, GameConfig.WORLD_H - viewportH))

        updateShake(dt)
    }

    fun shake(magnitude: Float, duration: Float = 0.25f) {
        if (magnitude > shakeMag || shakeTime <= 0f) {
            shakeMag = magnitude
            shakeTime = duration
        }
    }

    private fun updateShake(dt: Float) {
        if (shakeTime > 0f) {
            shakeTime -= dt
            val m = shakeMag * (shakeTime.coerceAtLeast(0f))
            shakeX = (nextRand() - 0.5f) * 2f * m
            shakeY = (nextRand() - 0.5f) * 2f * m
        } else {
            shakeX = 0f; shakeY = 0f; shakeMag = 0f
        }
    }

    fun toScreenX(worldX: Float): Float = worldX - x + shakeX
    fun toScreenY(worldY: Float): Float = worldY - y + shakeY

    fun toWorldX(screenX: Float): Float = screenX + x - shakeX
    fun toWorldY(screenY: Float): Float = screenY + y - shakeY

    private fun nextRand(): Float {
        // Deterministic xorshift to avoid Math.random allocation churn.
        seed = seed xor (seed shl 13)
        seed = seed xor (seed ushr 17)
        seed = seed xor (seed shl 5)
        return ((seed ushr 8) and 0xFFFFFF) / 16777215f
    }

    private fun clamp(v: Float, lo: Float, hi: Float) = if (v < lo) lo else if (v > hi) hi else v
}
