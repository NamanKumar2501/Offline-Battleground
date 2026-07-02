package com.example.bg_offline.engine

import kotlin.math.hypot
import kotlin.math.sqrt


class Vec2(var x: Float = 0f, var y: Float = 0f) {

    fun set(nx: Float, ny: Float): Vec2 {
        x = nx; y = ny; return this
    }

    fun set(o: Vec2): Vec2 = set(o.x, o.y)

    fun add(ox: Float, oy: Float): Vec2 {
        x += ox; y += oy; return this
    }

    fun length(): Float = hypot(x, y)

    fun lengthSq(): Float = x * x + y * y

    fun normalize(): Vec2 {
        val l = length()
        if (l > 1e-5f) { x /= l; y /= l }
        return this
    }

    fun copy(): Vec2 = Vec2(x, y)

    companion object {
        fun dist(ax: Float, ay: Float, bx: Float, by: Float): Float =
            hypot(ax - bx, ay - by)

        fun distSq(ax: Float, ay: Float, bx: Float, by: Float): Float {
            val dx = ax - bx; val dy = ay - by
            return dx * dx + dy * dy
        }

        fun len(dx: Float, dy: Float): Float = sqrt(dx * dx + dy * dy)
    }
}
