package com.example.bg_offline

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.bg_offline.data.Prefs
import com.example.bg_offline.databinding.ActivitySettingsBinding

/**
 * Settings screen: Sound / Music / Vibration toggles and a high-score reset.
 * All values persist via [Prefs] (SharedPreferences) — completely offline.
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = Prefs(this)

        binding.switchSound.isChecked = prefs.soundEnabled
        binding.switchMusic.isChecked = prefs.musicEnabled
        binding.switchVibration.isChecked = prefs.vibrationEnabled

        binding.switchSound.setOnCheckedChangeListener { _, v -> prefs.soundEnabled = v }
        binding.switchMusic.setOnCheckedChangeListener { _, v -> prefs.musicEnabled = v }
        binding.switchVibration.setOnCheckedChangeListener { _, v -> prefs.vibrationEnabled = v }

        binding.btnResetScore.setOnClickListener {
            prefs.resetScores()
            Toast.makeText(this, "High score reset", Toast.LENGTH_SHORT).show()
        }
        binding.btnBack.setOnClickListener { finish() }
    }
}
