package com.example.bg_offline.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.bg_offline.data.Prefs
import com.example.bg_offline.engine.GameConfig
import com.example.bg_offline.engine.GameResult
import kotlin.math.roundToInt

/**
 * MVVM ViewModel mediating between the UI (Activities / GameView) and the
 * model layer (GameWorld simulation + persistent Prefs). Holds difficulty
 * selection, computes the final score and persists the high score.
 */
class GameViewModel(app: Application) : AndroidViewModel(app) {

    val prefs = Prefs(app)

    var difficulty: GameConfig.Difficulty = GameConfig.Difficulty.fromName(prefs.difficulty)
        set(value) {
            field = value
            prefs.difficulty = value.name
        }

    var lastResult: GameResult? = null
        private set

    var lastScore: Int = 0
        private set

    var newRecord: Boolean = false
        private set

    /** Computes a score from a finished match and persists best results. */
    fun submit(result: GameResult): Int {
        lastResult = result
        val score = computeScore(result)
        lastScore = score
        newRecord = prefs.submitScore(score, result.kills)
        return score
    }

    private fun computeScore(r: GameResult): Int {
        var s = r.kills * 100
        s += r.headshots * 50
        s += (r.survivalSeconds * 2f).roundToInt()
        s += (r.accuracy * 200f).roundToInt()
        if (r.win) s += 1000
        // Difficulty multiplier rewards harder runs.
        val mult = when (difficulty) {
            GameConfig.Difficulty.EASY -> 1.0f
            GameConfig.Difficulty.MEDIUM -> 1.35f
            GameConfig.Difficulty.HARD -> 1.8f
        }
        return (s * mult).roundToInt()
    }
}
