package com.example.bg_offline.model

/**
 * Definition of a weapon archetype. Four are provided: Assault Rifle, Sniper,
 * SMG and Shotgun. Each has distinct damage, fire-rate, magazine, spread, etc.
 */
enum class WeaponType(
    val displayName: String,
    val damage: Float,
    val fireInterval: Float,   // seconds between shots
    val magSize: Int,
    val reloadTime: Float,     // seconds
    val spread: Float,         // radians of random cone
    val bulletSpeed: Float,    // world units / sec
    val pellets: Int,          // bullets per trigger pull (shotgun > 1)
    val range: Float,          // effective travel range
    val auto: Boolean          // holds-to-fire?
) {
    ASSAULT_RIFLE("Assault Rifle", 24f, 0.11f, 30, 1.9f, 0.045f, 1500f, 1, 1400f, true),
    SNIPER("Sniper", 85f, 1.15f, 5, 2.6f, 0.004f, 2400f, 1, 2600f, false),
    SMG("SMG", 16f, 0.07f, 35, 1.6f, 0.075f, 1300f, 1, 1000f, true),
    SHOTGUN("Shotgun", 14f, 0.85f, 7, 2.2f, 0.16f, 1100f, 8, 650f, false);

    companion object {
        val LOADOUT = listOf(ASSAULT_RIFLE, SMG, SNIPER, SHOTGUN)
    }
}

/**
 * Runtime state of a weapon instance (ammo, reload progress, cooldown).
 */
class Weapon(val type: WeaponType) {
    var ammoInMag = type.magSize
    var reserveAmmo = type.magSize * 4
    var cooldown = 0f
    var reloadTimer = 0f
    val isReloading get() = reloadTimer > 0f

    fun update(dt: Float) {
        if (cooldown > 0f) cooldown -= dt
        if (reloadTimer > 0f) {
            reloadTimer -= dt
            if (reloadTimer <= 0f) finishReload()
        }
    }

    fun canFire(): Boolean = cooldown <= 0f && !isReloading && ammoInMag > 0

    /** Marks one trigger pull as fired; caller spawns the actual bullets. */
    fun onFired() {
        ammoInMag--
        cooldown = type.fireInterval
    }

    fun startReload() {
        if (isReloading) return
        if (ammoInMag >= type.magSize) return
        if (reserveAmmo <= 0) return
        reloadTimer = type.reloadTime
    }

    private fun finishReload() {
        val needed = type.magSize - ammoInMag
        val take = minOf(needed, reserveAmmo)
        ammoInMag += take
        reserveAmmo -= take
    }

    fun addAmmo(amount: Int) {
        reserveAmmo += amount
    }
}
