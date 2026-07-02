package com.example.bg_offline.engine

import com.example.bg_offline.model.WeaponType

/**
 * Side-effect sink the simulation uses to trigger audio, haptics and HUD
 * notifications, keeping [GameWorld] free of Android dependencies.
 */
interface GameEvents {
    fun onShoot(type: WeaponType)
    fun onReload()
    fun onHit()
    fun onEnemyDeath()
    fun onPlayerDeath()
    fun onExplosion()
    fun onPickup()
    fun onEnemyVoice()
    fun onFootstep()
    fun onVictory()
    fun onGameOver()
    fun onKill(text: String, headshot: Boolean)
}

/** Final summary shown on the result screen. */
data class GameResult(
    val win: Boolean,
    val kills: Int,
    val headshots: Int,
    val accuracy: Float,
    val survivalSeconds: Float,
    val enemiesRemaining: Int
)

/** Transient kill / headshot banner shown in the HUD. */
class KillNote(val text: String, val headshot: Boolean) {
    var timer = 3f
}
