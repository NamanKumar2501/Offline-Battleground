package com.example.bg_offline.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.example.bg_offline.model.Enemy
import com.example.bg_offline.model.Obstacle
import com.example.bg_offline.model.Pickup
import com.example.bg_offline.model.Player
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders the world in a stylised top-down low-poly look: ground texture grid,
 * soft drop-shadows, props, pickups, particles, bullets and characters with
 * simple walk/recoil/death animation.
 */
class GameRenderer {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 0, 0, 0) }
    private val rect = RectF()

    fun draw(canvas: Canvas, world: GameWorld, cam: Camera) {
        drawGround(canvas, cam)

        // Roads and water first (under props).
        for (o in world.obstacles) {
            if (o.kind == Obstacle.Kind.ROAD || o.kind == Obstacle.Kind.WATER) drawObstacle(canvas, o, cam)
        }
        // Pickups.
        for (pk in world.pickups) if (!pk.collected) drawPickup(canvas, pk, cam)

        // Solid props (sorted-ish: trees/bushes drawn after for overlap feel).
        for (o in world.obstacles) {
            when (o.kind) {
                Obstacle.Kind.ROAD, Obstacle.Kind.WATER, Obstacle.Kind.BUSH -> {}
                else -> drawObstacle(canvas, o, cam)
            }
        }

        // Characters.
        for (e in world.enemies) drawEnemy(canvas, e, cam)
        drawPlayer(canvas, world.player, cam)

        // Bushes last so they conceal whoever stands in them.
        for (o in world.obstacles) if (o.kind == Obstacle.Kind.BUSH) drawObstacle(canvas, o, cam)

        // Bullets + particles on top.
        drawBullets(canvas, world, cam)
        drawParticles(canvas, world, cam)
    }

    private fun drawGround(canvas: Canvas, cam: Camera) {
        canvas.drawColor(Color.rgb(46, 92, 50))
        // Subtle grid to convey movement / scale.
        paint.color = Color.argb(40, 30, 64, 34)
        paint.strokeWidth = 2f
        val grid = 200f
        val startX = -(cam.x % grid)
        val startY = -(cam.y % grid)
        var x = startX
        while (x < cam.viewportW) {
            canvas.drawLine(x, 0f, x, cam.viewportH, paint)
            x += grid
        }
        var y = startY
        while (y < cam.viewportH) {
            canvas.drawLine(0f, y, cam.viewportW, y, paint)
            y += grid
        }
    }

    private fun visible(cam: Camera, x: Float, y: Float, pad: Float): Boolean {
        val sx = cam.toScreenX(x)
        val sy = cam.toScreenY(y)
        return sx > -pad && sx < cam.viewportW + pad && sy > -pad && sy < cam.viewportH + pad
    }

    private fun drawObstacle(canvas: Canvas, o: Obstacle, cam: Camera) {
        if (o.destroyed) return
        if (!visible(cam, o.cx, o.cy, maxOf(o.w, o.h))) return
        val sx = cam.toScreenX(o.x)
        val sy = cam.toScreenY(o.y)
        when (o.kind) {
            Obstacle.Kind.ROAD -> { paint.color = Color.rgb(74, 70, 64); rect.set(sx, sy, sx + o.w, sy + o.h); canvas.drawRect(rect, paint) }
            Obstacle.Kind.WATER -> {
                paint.color = Color.rgb(48, 96, 140); rect.set(sx, sy, sx + o.w, sy + o.h)
                canvas.drawRoundRect(rect, 24f, 24f, paint)
                paint.color = Color.argb(70, 255, 255, 255)
                canvas.drawRoundRect(rect.left + 12, rect.top + 12, rect.right - 12, rect.top + 26, 8f, 8f, paint)
            }
            Obstacle.Kind.TREE -> {
                canvas.drawCircle(sx + o.w / 2f + 5f, sy + o.h / 2f + 6f, o.w * 0.6f, shadow)
                paint.color = Color.rgb(40, 100, 44); canvas.drawCircle(sx + o.w / 2f, sy + o.h / 2f, o.w * 0.6f, paint)
                paint.color = Color.rgb(54, 128, 58); canvas.drawCircle(sx + o.w / 2f - 6f, sy + o.h / 2f - 6f, o.w * 0.38f, paint)
            }
            Obstacle.Kind.BUSH -> {
                paint.color = Color.argb(190, 36, 88, 40)
                canvas.drawCircle(sx + o.w / 2f, sy + o.h / 2f, o.w * 0.55f, paint)
                paint.color = Color.argb(150, 52, 110, 54)
                canvas.drawCircle(sx + o.w * 0.35f, sy + o.h * 0.4f, o.w * 0.3f, paint)
            }
            Obstacle.Kind.ROCK -> {
                rect.set(sx + 6, sy + 8, sx + o.w + 6, sy + o.h + 8); paint.color = Color.argb(70, 0, 0, 0); canvas.drawRoundRect(rect, 14f, 14f, paint)
                paint.color = Color.rgb(120, 122, 126); rect.set(sx, sy, sx + o.w, sy + o.h); canvas.drawRoundRect(rect, 14f, 14f, paint)
                paint.color = Color.rgb(150, 152, 156); canvas.drawRoundRect(sx + 6, sy + 6, sx + o.w * 0.6f, sy + o.h * 0.6f, 10f, 10f, paint)
            }
            Obstacle.Kind.HOUSE, Obstacle.Kind.BUILDING -> {
                rect.set(sx + 8, sy + 10, sx + o.w + 8, sy + o.h + 10); paint.color = Color.argb(80, 0, 0, 0); canvas.drawRect(rect, paint)
                paint.color = if (o.kind == Obstacle.Kind.HOUSE) Color.rgb(122, 96, 72) else Color.rgb(96, 102, 110)
                rect.set(sx, sy, sx + o.w, sy + o.h); canvas.drawRect(rect, paint)
                paint.color = Color.argb(255, 60, 60, 66)
                canvas.drawRect(sx + 6, sy + 6, sx + o.w - 6, sy + 18, paint)
                // Doorway hint (hidden place / interior).
                paint.color = Color.rgb(30, 28, 26)
                canvas.drawRect(sx + o.w * 0.42f, sy + o.h - 16, sx + o.w * 0.58f, sy + o.h, paint)
            }
            Obstacle.Kind.BARREL -> {
                canvas.drawCircle(sx + o.w / 2f + 4f, sy + o.h / 2f + 5f, o.w * 0.5f, shadow)
                paint.color = Color.rgb(200, 90, 40); canvas.drawCircle(sx + o.w / 2f, sy + o.h / 2f, o.w * 0.5f, paint)
                paint.color = Color.rgb(40, 36, 34); canvas.drawCircle(sx + o.w / 2f, sy + o.h / 2f, o.w * 0.18f, paint)
            }
        }
    }

    private fun drawPickup(canvas: Canvas, pk: Pickup, cam: Camera) {
        if (!visible(cam, pk.x, pk.y, 60f)) return
        val sx = cam.toScreenX(pk.x)
        val sy = cam.toScreenY(pk.y)
        canvas.drawCircle(sx + 3, sy + 4, pk.radius, shadow)
        paint.color = when (pk.kind) {
            Pickup.Kind.AMMO -> Color.rgb(210, 180, 70)
            Pickup.Kind.HEALTH -> Color.rgb(220, 70, 80)
            Pickup.Kind.ARMOR -> Color.rgb(90, 150, 220)
            Pickup.Kind.WEAPON -> Color.rgb(180, 130, 220)
            Pickup.Kind.LOOT_BOX -> Color.rgb(200, 160, 60)
        }
        rect.set(sx - pk.radius, sy - pk.radius, sx + pk.radius, sy + pk.radius)
        canvas.drawRoundRect(rect, 8f, 8f, paint)
        paint.color = Color.WHITE
        paint.textSize = pk.radius * 1.1f
        paint.textAlign = Paint.Align.CENTER
        val ch = when (pk.kind) {
            Pickup.Kind.AMMO -> "A"; Pickup.Kind.HEALTH -> "+"; Pickup.Kind.ARMOR -> "S"
            Pickup.Kind.WEAPON -> "W"; Pickup.Kind.LOOT_BOX -> "?"
        }
        canvas.drawText(ch, sx, sy + pk.radius * 0.4f, paint)
        paint.textAlign = Paint.Align.LEFT
    }

    private fun drawPlayer(canvas: Canvas, p: Player, cam: Camera) {
        val sx = cam.toScreenX(p.x)
        var sy = cam.toScreenY(p.y)
        // Jump arc lifts the sprite a little.
        if (p.jumpTimer > 0f) sy -= sin((1f - p.jumpTimer / 0.45f) * Math.PI).toFloat() * 18f

        val r = GameConfig.PLAYER_RADIUS
        canvas.drawCircle(sx + 4, cam.toScreenY(p.y) + 6, r, shadow)

        if (!p.alive) { drawCorpse(canvas, sx, sy, r, Color.rgb(70, 120, 200), p.deathTimer, 1.2f); return }

        // Body.
        val bob = sin(p.walkPhase) * (if (p.moving) 2.5f else 0f)
        paint.color = if (p.hitFlash > 0f) Color.rgb(255, 120, 120) else Color.rgb(70, 120, 200)
        canvas.drawCircle(sx, sy + bob, r, paint)
        paint.color = Color.rgb(40, 80, 150)
        canvas.drawCircle(sx, sy + bob, r * 0.62f, paint)

        drawGun(canvas, sx, sy + bob, p.facing, r, p.muzzleFlash)
        // Direction indicator.
        paint.color = Color.WHITE
        canvas.drawCircle(sx + cos(p.facing) * r * 0.7f, sy + bob + sin(p.facing) * r * 0.7f, 4f, paint)
    }

    private fun drawEnemy(canvas: Canvas, e: Enemy, cam: Camera) {
        if (!visible(cam, e.x, e.y, 80f)) return
        val sx = cam.toScreenX(e.x)
        val sy = cam.toScreenY(e.y)
        val r = GameConfig.ENEMY_RADIUS
        canvas.drawCircle(sx + 4, sy + 6, r, shadow)

        if (!e.alive) { drawCorpse(canvas, sx, sy, r, Color.rgb(190, 70, 60), e.deathTimer, 0.9f); return }

        val bob = sin(e.walkPhase) * (if (e.moving) 2.5f else 0f)
        paint.color = if (e.hitFlash > 0f) Color.rgb(255, 160, 150) else Color.rgb(190, 70, 60)
        canvas.drawCircle(sx, sy + bob, r, paint)
        paint.color = Color.rgb(140, 45, 40)
        canvas.drawCircle(sx, sy + bob, r * 0.62f, paint)
        drawGun(canvas, sx, sy + bob, e.facing, r, e.muzzleFlash)

        // HP bar above enemy.
        if (e.hp < GameConfig.ENEMY_MAX_HP) {
            val bw = r * 2f
            paint.color = Color.argb(180, 0, 0, 0)
            canvas.drawRect(sx - r, sy - r - 12, sx - r + bw, sy - r - 6, paint)
            paint.color = Color.rgb(80, 210, 90)
            canvas.drawRect(sx - r, sy - r - 12, sx - r + bw * (e.hp / GameConfig.ENEMY_MAX_HP), sy - r - 6, paint)
        }
    }

    private fun drawGun(canvas: Canvas, sx: Float, sy: Float, facing: Float, r: Float, muzzle: Float) {
        val gx = sx + cos(facing) * r
        val gy = sy + sin(facing) * r
        val ex = sx + cos(facing) * (r + 22f)
        val ey = sy + sin(facing) * (r + 22f)
        paint.color = Color.rgb(30, 30, 34)
        paint.strokeWidth = 7f
        canvas.drawLine(gx, gy, ex, ey, paint)
        if (muzzle > 0f) {
            paint.color = Color.rgb(255, 220, 120)
            canvas.drawCircle(ex, ey, 9f, paint)
        }
    }

    private fun drawCorpse(canvas: Canvas, sx: Float, sy: Float, r: Float, color: Int, deathTimer: Float, maxT: Float) {
        val t = (1f - deathTimer / maxT).coerceIn(0f, 1f)
        paint.color = Color.argb((200 * (1f - t * 0.5f)).toInt(), Color.red(color), Color.green(color), Color.blue(color))
        // Flatten into an ellipse as it "falls".
        rect.set(sx - r - t * 6, sy - r * (1f - t * 0.6f), sx + r + t * 6, sy + r * (1f - t * 0.6f))
        canvas.drawOval(rect, paint)
    }

    private fun drawBullets(canvas: Canvas, world: GameWorld, cam: Camera) {
        paint.strokeWidth = 4f
        for (b in world.bullets) {
            if (!b.active) continue
            val sx = cam.toScreenX(b.x)
            val sy = cam.toScreenY(b.y)
            if (sx < -20 || sx > cam.viewportW + 20 || sy < -20 || sy > cam.viewportH + 20) continue
            paint.color = if (b.fromPlayer) Color.rgb(255, 240, 150) else Color.rgb(255, 140, 90)
            val tx = sx - b.vx * 0.012f
            val ty = sy - b.vy * 0.012f
            canvas.drawLine(tx, ty, sx, sy, paint)
        }
    }

    private fun drawParticles(canvas: Canvas, world: GameWorld, cam: Camera) {
        for (p in world.particles) {
            if (!p.active) continue
            val sx = cam.toScreenX(p.x)
            val sy = cam.toScreenY(p.y)
            if (sx < -40 || sx > cam.viewportW + 40 || sy < -40 || sy > cam.viewportH + 40) continue
            val a = (p.alpha * 255).toInt().coerceIn(0, 255)
            paint.color = when (p.kind) {
                Particle.Kind.BLOOD -> Color.argb(a, 170, 30, 30)
                Particle.Kind.SMOKE -> Color.argb((a * 0.6f).toInt(), 120, 120, 120)
                Particle.Kind.SPARK -> Color.argb(a, 255, 220, 120)
                Particle.Kind.EXPLOSION -> Color.argb(a, 255, 150, 40)
            }
            canvas.drawCircle(sx, sy, p.size, paint)
        }
    }
}
