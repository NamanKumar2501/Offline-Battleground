package com.example.bg_offline.game

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.example.bg_offline.MainActivity
import com.example.bg_offline.audio.AudioManager
import com.example.bg_offline.databinding.ActivityGameBinding
import com.example.bg_offline.engine.GameResult
import com.example.bg_offline.engine.GameView
import com.example.bg_offline.viewmodel.GameViewModel
import kotlin.math.roundToInt

class GameActivity : AppCompatActivity(), GameView.Listener {
    private lateinit var binding: ActivityGameBinding
    private val vm: GameViewModel by viewModels()
    private lateinit var audio: AudioManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGameBinding.inflate(layoutInflater)
        setContentView(binding.root)
        goImmersive()

        audio = AudioManager(this, vm.prefs)

        binding.gameView.apply {
            difficulty = vm.difficulty
            this.audio = this@GameActivity.audio
            listener = this@GameActivity
            newGame()
        }

        // Pause menu.
        binding.btnResume.setOnClickListener { hidePause() }
        binding.btnRestartPause.setOnClickListener { restart() }
        binding.btnMenuPause.setOnClickListener { toMenu() }

        // Result menu.
        binding.btnRestart.setOnClickListener { restart() }
        binding.btnMenu.setOnClickListener { toMenu() }
    }

    // ---- GameView.Listener ----

    override fun onMatchEnded(result: GameResult) {
        val score = vm.submit(result)
        showResult(result, score, vm.newRecord)
    }

    override fun onPauseRequested() {
        if (binding.resultOverlay.visibility == View.VISIBLE) return
        showPause()
    }

    // ---- Overlays ----

    private fun showPause() {
        binding.gameView.pause()
        audio.pauseMusic()
        binding.pauseOverlay.visibility = View.VISIBLE
    }

    private fun hidePause() {
        binding.pauseOverlay.visibility = View.GONE
        audio.resumeMusic()
        binding.gameView.resume()
    }

    private fun showResult(result: GameResult, score: Int, record: Boolean) {
        binding.resultTitle.text = if (result.win) "VICTORY" else "GAME OVER"
        binding.statKills.text = "Kills: ${result.kills} / 10"
        binding.statHeadshots.text = "Headshots: ${result.headshots}"
        binding.statAccuracy.text = "Accuracy: ${(result.accuracy * 100).roundToInt()}%"
        val mm = (result.survivalSeconds / 60f).toInt()
        val ss = (result.survivalSeconds % 60f).toInt()
        binding.statSurvival.text = String.format("Survival: %d:%02d", mm, ss)
        binding.statScore.text = "Score: $score"
        binding.statRecord.visibility = if (record) View.VISIBLE else View.GONE
        binding.resultOverlay.visibility = View.VISIBLE
    }

    private fun restart() {
        binding.pauseOverlay.visibility = View.GONE
        binding.resultOverlay.visibility = View.GONE
        binding.gameView.newGame()
        binding.gameView.resume()
        audio.resumeMusic()
    }

    private fun toMenu() {
        startActivity(Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        })
        finish()
    }

    // ---- Lifecycle ----

    override fun onResume() {
        super.onResume()
        goImmersive()
        audio.startMusic()
    }

    override fun onPause() {
        super.onPause()
        if (binding.resultOverlay.visibility != View.VISIBLE) showPause()
        audio.pauseMusic()
    }

    override fun onDestroy() {
        super.onDestroy()
        audio.release()
    }

    @SuppressLint("MissingSuperCall", "GestureBackNavigation")
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        when {
            binding.resultOverlay.visibility == View.VISIBLE -> toMenu()
            binding.pauseOverlay.visibility == View.VISIBLE -> hidePause()
            else -> showPause()
        }
    }

    private fun goImmersive() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            )
    }
}

