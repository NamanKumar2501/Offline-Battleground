package com.example.bg_offline.engine

/**
 * Central tuning constants for the whole game. Keeping them in one place keeps
 * the simulation code readable and makes balancing trivial.
 *
 * World units are "pixels in world space"; the camera maps them to the screen.
 */
object GameConfig {

    // ---- Match ----
    const val MATCH_DURATION_SEC = 300f      // exactly 5 minutes
    const val ENEMY_COUNT = 10
    const val TARGET_FPS = 60

    // ---- World ----
    const val WORLD_W = 4000f
    const val WORLD_H = 4000f

    // ---- Player ----
    const val PLAYER_RADIUS = 26f
    const val PLAYER_MAX_HP = 100f
    const val PLAYER_MAX_ARMOR = 100f
    const val PLAYER_WALK_SPEED = 170f       // world units / second
    const val PLAYER_SPRINT_MULT = 1.7f
    const val PLAYER_AIM_MULT = 0.55f

    // ---- Enemy ----
    const val ENEMY_RADIUS = 24f
    const val ENEMY_MAX_HP = 100f

    // ---- Combat ----
    const val HEADSHOT_MULT = 2.5f
    const val BULLET_LIFETIME = 1.6f

    // ---- Difficulty scaling ----
    enum class Difficulty(
        val label: String,
        val enemyDamageMult: Float,
        val enemySpeed: Float,
        val enemyVisionRange: Float,
        val enemyFireCooldownMult: Float,
        val enemyAimError: Float
    ) {
        EASY("EASY", 0.6f, 110f, 520f, 1.6f, 0.30f),
        MEDIUM("MEDIUM", 1.0f, 140f, 680f, 1.0f, 0.18f),
        HARD("HARD", 1.5f, 165f, 850f, 0.7f, 0.08f);

        companion object {
            fun fromName(name: String?): Difficulty =
                entries.firstOrNull { it.name == name } ?: MEDIUM
        }
    }
}
