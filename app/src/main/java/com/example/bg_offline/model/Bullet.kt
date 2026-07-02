package com.example.bg_offline.model

/**
 * A pooled projectile. Instances are reused via the bullet pool, so it exposes
 * an [active] flag and a [reset] rather than being recreated each shot.
 */
class Bullet {
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var life = 0f
    var damage = 0f
    var fromPlayer = false
    var active = false

    fun spawn(x: Float, y: Float, vx: Float, vy: Float, dmg: Float, fromPlayer: Boolean, life: Float) {
        this.x = x; this.y = y
        this.vx = vx; this.vy = vy
        this.damage = dmg
        this.fromPlayer = fromPlayer
        this.life = life
        this.active = true
    }

    fun deactivate() { active = false }
}
