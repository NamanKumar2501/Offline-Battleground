package com.example.bg_offline.engine

import com.example.bg_offline.model.Obstacle
import kotlin.math.abs

/**
 * Collision helpers: circle-vs-rectangle resolution for entity movement and a
 * line-of-sight raycast for AI vision and bullet blocking.
 */
object Collision {

    /**
     * Resolves a circle (entity) against all blocking obstacles, returning a
     * corrected position written into [out] (out[0]=x, out[1]=y).
     */
    fun resolveCircle(px: Float, py: Float, r: Float, obstacles: List<Obstacle>, out: FloatArray) {
        var x = px
        var y = py
        for (o in obstacles) {
            if (!o.blocksMovement) continue
            // Closest point on the rect to the circle centre.
            val cx = x.coerceIn(o.left, o.right)
            val cy = y.coerceIn(o.top, o.bottom)
            val dx = x - cx
            val dy = y - cy
            val d2 = dx * dx + dy * dy
            if (d2 < r * r) {
                val d = Vec2.len(dx, dy)
                if (d > 1e-4f) {
                    val push = r - d
                    x += dx / d * push
                    y += dy / d * push
                } else {
                    // Centre inside rect: push out along the smallest axis.
                    val toLeft = abs(x - o.left)
                    val toRight = abs(o.right - x)
                    val toTop = abs(y - o.top)
                    val toBottom = abs(o.bottom - y)
                    val m = minOf(toLeft, toRight, toTop, toBottom)
                    when (m) {
                        toLeft -> x = o.left - r
                        toRight -> x = o.right + r
                        toTop -> y = o.top - r
                        else -> y = o.bottom + r
                    }
                }
            }
        }
        // Keep inside world bounds.
        x = x.coerceIn(r, GameConfig.WORLD_W - r)
        y = y.coerceIn(r, GameConfig.WORLD_H - r)
        out[0] = x
        out[1] = y
    }

    /**
     * True if a straight line from (ax,ay) to (bx,by) is unobstructed by any
     * bullet-blocking obstacle. Used for AI line-of-sight. Bushes also block
     * vision so enemies can lose track of a hidden player.
     */
    fun hasLineOfSight(ax: Float, ay: Float, bx: Float, by: Float, obstacles: List<Obstacle>): Boolean {
        for (o in obstacles) {
            val sightBlocker = o.blocksBullets || o.concealing
            if (!sightBlocker) continue
            if (segmentIntersectsRect(ax, ay, bx, by, o.left, o.top, o.right, o.bottom)) return false
        }
        return true
    }

    /** True if the segment hits any bullet-blocking obstacle (for projectiles). */
    fun bulletBlocked(ax: Float, ay: Float, bx: Float, by: Float, obstacles: List<Obstacle>): Obstacle? {
        for (o in obstacles) {
            if (!o.blocksBullets) continue
            if (segmentIntersectsRect(ax, ay, bx, by, o.left, o.top, o.right, o.bottom)) return o
        }
        return null
    }

    private fun segmentIntersectsRect(
        x1: Float, y1: Float, x2: Float, y2: Float,
        rl: Float, rt: Float, rr: Float, rb: Float
    ): Boolean {
        // Quick check: either endpoint inside.
        if (x1 in rl..rr && y1 in rt..rb) return true
        if (x2 in rl..rr && y2 in rt..rb) return true
        return lineHits(x1, y1, x2, y2, rl, rt, rr, rt) ||
                lineHits(x1, y1, x2, y2, rr, rt, rr, rb) ||
                lineHits(x1, y1, x2, y2, rr, rb, rl, rb) ||
                lineHits(x1, y1, x2, y2, rl, rb, rl, rt)
    }

    private fun lineHits(
        x1: Float, y1: Float, x2: Float, y2: Float,
        x3: Float, y3: Float, x4: Float, y4: Float
    ): Boolean {
        val d = (x2 - x1) * (y4 - y3) - (y2 - y1) * (x4 - x3)
        if (abs(d) < 1e-6f) return false
        val t = ((x3 - x1) * (y4 - y3) - (y3 - y1) * (x4 - x3)) / d
        val u = ((x3 - x1) * (y2 - y1) - (y3 - y1) * (x2 - x1)) / d
        return t in 0f..1f && u in 0f..1f
    }
}
