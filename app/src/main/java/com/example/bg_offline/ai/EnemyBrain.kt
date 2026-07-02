package com.example.bg_offline.ai

import com.example.bg_offline.engine.Collision
import com.example.bg_offline.engine.GameConfig
import com.example.bg_offline.engine.GameWorld
import com.example.bg_offline.engine.Vec2
import com.example.bg_offline.model.Enemy
import com.example.bg_offline.model.Obstacle
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

object EnemyBrain {

    fun update(e: Enemy, world: GameWorld, dt: Float) {
        if (!e.alive) return
        val diff = world.difficulty
        val px = world.player.x
        val py = world.player.y

        val dist = Vec2.dist(e.x, e.y, px, py)
        val canSee = world.player.alive &&
                dist <= diff.enemyVisionRange &&
                Collision.hasLineOfSight(e.x, e.y, px, py, world.obstacles)

        if (canSee) {
            e.lastSeenX = px
            e.lastSeenY = py
            e.searchTimer = 6f
        }

        e.voiceTimer -= dt
        e.repositionTimer -= dt

        when (e.state) {
            Enemy.State.PATROL -> patrol(e, world, dt, canSee)
            Enemy.State.CHASE -> chase(e, world, dt, canSee, dist)
            Enemy.State.ATTACK -> attack(e, world, dt, canSee, dist)
            Enemy.State.SEARCH -> search(e, world, dt, canSee)
            Enemy.State.HIDE -> hide(e, world, dt, canSee)
        }

        steerTowardTarget(e, world, diff.enemySpeed, dt)
    }

    // ---- States ----

    private fun patrol(e: Enemy, world: GameWorld, dt: Float, canSee: Boolean) {
        if (canSee) { becomeAware(e, world); return }
        if (reachedTarget(e) || e.repositionTimer <= 0f) {
            pickWanderTarget(e, world, 600f)
            e.repositionTimer = 3f + world.rng.nextFloat() * 3f
        }
    }

    private fun chase(e: Enemy, world: GameWorld, dt: Float, canSee: Boolean, dist: Float) {
        if (canSee) {
            val attackRange = e.weapon.type.range * 0.72f
            if (dist <= attackRange) { e.state = Enemy.State.ATTACK; return }
            e.targetX = world.player.x
            e.targetY = world.player.y
        } else {
            e.state = Enemy.State.SEARCH
            e.searchTimer = 5f
        }
    }

    private fun attack(e: Enemy, world: GameWorld, dt: Float, canSee: Boolean, dist: Float) {
        if (!canSee) { e.state = Enemy.State.SEARCH; e.searchTimer = 5f; return }

        // Face the player.
        e.facing = atan2(world.player.y - e.y, world.player.x - e.x)

        // Keep at a fighting distance: back off if too close, close in if too far.
        val ideal = e.weapon.type.range * 0.5f
        when {
            dist < ideal * 0.6f -> { // retreat
                e.targetX = e.x - cos(e.facing) * 180f
                e.targetY = e.y - sin(e.facing) * 180f
            }
            dist > e.weapon.type.range * 0.72f -> { // advance
                e.targetX = world.player.x
                e.targetY = world.player.y
            }
            e.repositionTimer <= 0f -> { // strafe / change position while attacking
                val side = if (world.rng.nextBoolean()) 1f else -1f
                e.targetX = e.x + cos(e.facing + Math.PI.toFloat() / 2f) * 150f * side
                e.targetY = e.y + sin(e.facing + Math.PI.toFloat() / 2f) * 150f * side
                e.repositionTimer = 1.2f + world.rng.nextFloat()
                // Occasionally duck into cover.
                if (world.rng.nextFloat() < 0.25f) {
                    e.state = Enemy.State.HIDE
                    pickCoverTarget(e, world)
                    return
                }
            }
        }

        // Shooting.
        if (e.weapon.ammoInMag <= 0) {
            e.weapon.startReload()
        } else if (e.weapon.canFire()) {
            world.enemyShoot(e, world.difficulty.enemyAimError, world.difficulty.enemyFireCooldownMult)
        }

        maybeVoice(e, world)
    }

    private fun search(e: Enemy, world: GameWorld, dt: Float, canSee: Boolean) {
        if (canSee) { becomeAware(e, world); return }
        e.searchTimer -= dt
        // Head to the last seen position, then wander nearby.
        if (reachedTarget(e)) {
            val ang = world.rng.nextFloat() * Math.PI.toFloat() * 2f
            val r = 120f + world.rng.nextFloat() * 220f
            e.targetX = (e.lastSeenX + cos(ang) * r)
            e.targetY = (e.lastSeenY + sin(ang) * r)
        }
        if (e.searchTimer <= 0f) {
            e.state = Enemy.State.PATROL
            pickWanderTarget(e, world, 600f)
        }
    }

    private fun hide(e: Enemy, world: GameWorld, dt: Float, canSee: Boolean) {
        // Reload safely behind cover, then re-engage.
        if (e.weapon.ammoInMag < e.weapon.type.magSize) e.weapon.startReload()
        if (reachedTarget(e) && !e.weapon.isReloading) {
            e.state = Enemy.State.ATTACK
            e.repositionTimer = 0.5f
        }
        if (canSee && !e.weapon.isReloading && e.weapon.ammoInMag > 0) {
            e.state = Enemy.State.ATTACK
        }
    }

    // ---- Helpers ----

    private fun becomeAware(e: Enemy, world: GameWorld) {
        val was = e.state
        e.state = Enemy.State.CHASE
        e.targetX = world.player.x
        e.targetY = world.player.y
        if (was == Enemy.State.PATROL) maybeVoice(e, world, force = true)
    }

    private fun maybeVoice(e: Enemy, world: GameWorld, force: Boolean = false) {
        if (force || e.voiceTimer <= 0f) {
            world.enemyVoice(e)
            e.voiceTimer = 4f + world.rng.nextFloat() * 5f
        }
    }

    private fun pickWanderTarget(e: Enemy, world: GameWorld, radius: Float) {
        val ang = world.rng.nextFloat() * Math.PI.toFloat() * 2f
        val r = 150f + world.rng.nextFloat() * radius
        e.targetX = (e.x + cos(ang) * r).coerceIn(80f, GameConfig.WORLD_W - 80f)
        e.targetY = (e.y + sin(ang) * r).coerceIn(80f, GameConfig.WORLD_H - 80f)
    }

    private fun pickCoverTarget(e: Enemy, world: GameWorld) {
        // Move to the opposite side of the nearest solid obstacle from the player.
        var best: Obstacle? = null
        var bestD = Float.MAX_VALUE
        for (o in world.obstacles) {
            if (!o.blocksBullets) continue
            val d = Vec2.dist(e.x, e.y, o.cx, o.cy)
            if (d < bestD) { bestD = d; best = o }
        }
        val o = best
        if (o != null) {
            val ang = atan2(o.cy - world.player.y, o.cx - world.player.x)
            e.targetX = o.cx + cos(ang) * (o.w / 2f + 40f)
            e.targetY = o.cy + sin(ang) * (o.h / 2f + 40f)
        } else {
            pickWanderTarget(e, world, 300f)
        }
    }

    private fun reachedTarget(e: Enemy): Boolean =
        Vec2.distSq(e.x, e.y, e.targetX, e.targetY) < 40f * 40f

    private fun steerTowardTarget(e: Enemy, world: GameWorld, speed: Float, dt: Float) {
        val dx = e.targetX - e.x
        val dy = e.targetY - e.y
        val d = Vec2.len(dx, dy)
        if (d > 6f) {
            val nx = dx / d
            val ny = dy / d
            world.moveEnemy(e, nx * speed * dt, ny * speed * dt)
            e.moving = true
            // Face movement direction unless actively aiming in ATTACK.
            if (e.state != Enemy.State.ATTACK) e.facing = atan2(ny, nx)
            e.walkPhase += dt * 10f
        } else {
            e.moving = false
        }
    }
}
