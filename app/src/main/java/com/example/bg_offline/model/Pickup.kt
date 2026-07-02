package com.example.bg_offline.model

/**
 * Ground items the player can walk over to collect: loot boxes, ammo, health
 * kits, armor and weapon pickups.
 */
class Pickup(
    val kind: Kind,
    val x: Float,
    val y: Float,
    val weaponType: WeaponType? = null
) {
    enum class Kind { LOOT_BOX, AMMO, HEALTH, ARMOR, WEAPON }

    var collected = false
    val radius = 22f
}
