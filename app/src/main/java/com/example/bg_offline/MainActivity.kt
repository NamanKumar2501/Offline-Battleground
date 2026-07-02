package com.example.bg_offline

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.bg_offline.data.Prefs
import com.example.bg_offline.databinding.ActivityMainBinding
import com.example.bg_offline.engine.GameConfig
import com.example.bg_offline.game.GameActivity

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = Prefs(this)

        setupDifficulty()

        binding.btnPlay.setOnClickListener {
            startActivity(Intent(this, GameActivity::class.java))
        }
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        binding.btnExit.setOnClickListener { finishAffinity() }
    }

    override fun onResume() {
        super.onResume()
        binding.highScore.text = "BEST SCORE: ${prefs.highScore}   •   KILLS: ${prefs.bestKills}"
        syncDifficultySelection()
    }

    private fun setupDifficulty() {
        binding.difficultyGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            prefs.difficulty = when (checkedId) {
                binding.btnEasy.id -> GameConfig.Difficulty.EASY.name
                binding.btnHard.id -> GameConfig.Difficulty.HARD.name
                else -> GameConfig.Difficulty.MEDIUM.name
            }
        }
    }

    private fun syncDifficultySelection() {
        val id = when (GameConfig.Difficulty.fromName(prefs.difficulty)) {
            GameConfig.Difficulty.EASY -> binding.btnEasy.id
            GameConfig.Difficulty.HARD -> binding.btnHard.id
            GameConfig.Difficulty.MEDIUM -> binding.btnMedium.id
        }
        binding.difficultyGroup.check(id)
    }
}
