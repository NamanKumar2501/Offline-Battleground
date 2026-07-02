package com.example.bg_offline.engine

/**
 * Pooled visual particle used for muzzle smoke, blood, explosions and sparks.
 */
class Particle {
    enum class Kind { BLOOD, SMOKE, SPARK, EXPLOSION }

    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var life = 0f
    var maxLife = 0f
    var size = 0f
    var kind = Kind.SPARK
    var active = false

    fun spawn(x: Float, y: Float, vx: Float, vy: Float, life: Float, size: Float, kind: Kind) {
        this.x = x; this.y = y; this.vx = vx; this.vy = vy
        this.life = life; this.maxLife = life; this.size = size
        this.kind = kind; this.active = true
    }

    fun update(dt: Float) {
        if (!active) return
        x += vx * dt
        y += vy * dt
        // Drag so smoke/blood settle.
        vx *= (1f - 2.5f * dt).coerceAtLeast(0f)
        vy *= (1f - 2.5f * dt).coerceAtLeast(0f)
        life -= dt
        if (life <= 0f) active = false
    }

    val alpha: Float get() = (life / maxLife).coerceIn(0f, 1f)
}
