package com.example.bg_offline.data

import android.content.Context

/**
 * Persistent settings and high-score storage backed by SharedPreferences.
 * Fully offline; no network, login or backend involved.
 */
class Prefs(context: Context) {

    private val sp = context.applicationContext
        .getSharedPreferences("bg_offline_prefs", Context.MODE_PRIVATE)

    var soundEnabled: Boolean
        get() = sp.getBoolean(KEY_SOUND, true)
        set(v) = sp.edit().putBoolean(KEY_SOUND, v).apply()

    var musicEnabled: Boolean
        get() = sp.getBoolean(KEY_MUSIC, true)
        set(v) = sp.edit().putBoolean(KEY_MUSIC, v).apply()

    var vibrationEnabled: Boolean
        get() = sp.getBoolean(KEY_VIBRATION, true)
        set(v) = sp.edit().putBoolean(KEY_VIBRATION, v).apply()

    var difficulty: String
        get() = sp.getString(KEY_DIFFICULTY, "MEDIUM") ?: "MEDIUM"
        set(v) = sp.edit().putString(KEY_DIFFICULTY, v).apply()

    var highScore: Int
        get() = sp.getInt(KEY_HIGH_SCORE, 0)
        private set(v) = sp.edit().putInt(KEY_HIGH_SCORE, v).apply()

    var bestKills: Int
        get() = sp.getInt(KEY_BEST_KILLS, 0)
        private set(v) = sp.edit().putInt(KEY_BEST_KILLS, v).apply()

    /** Clears the stored high score and best kills. */
    fun resetScores() {
        sp.edit().putInt(KEY_HIGH_SCORE, 0).putInt(KEY_BEST_KILLS, 0).apply()
    }

    /** Saves the score if it beats the stored best. Returns true if it was a new record. */
    fun submitScore(score: Int, kills: Int): Boolean {
        var record = false
        if (score > highScore) { highScore = score; record = true }
        if (kills > bestKills) bestKills = kills
        return record
    }

    companion object {
        private const val KEY_SOUND = "sound"
        private const val KEY_MUSIC = "music"
        private const val KEY_VIBRATION = "vibration"
        private const val KEY_DIFFICULTY = "difficulty"
        private const val KEY_HIGH_SCORE = "high_score"
        private const val KEY_BEST_KILLS = "best_kills"
    }
}
