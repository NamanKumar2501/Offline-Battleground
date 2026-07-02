package com.example.bg_offline.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.bg_offline.data.Prefs

/**
 * Central audio + haptics manager.
 *
 * Sound effects are looked up by name in res/raw at runtime, so the project
 * compiles and runs even with NO audio files present (every call simply
 * no-ops). To enable audio, drop free/open-source .ogg/.wav files into
 * app/src/main/res/raw using the names listed in [SFX] (e.g. gunshot.ogg,
 * reload.ogg, footstep.ogg ...) and looping music as bg_music.
 *
 * This keeps the build asset-free and license-clean while remaining fully
 * wired for sound the moment assets are added.
 */
class AudioManager(context: Context, private val prefs: Prefs) {

    private val appContext = context.applicationContext

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(12)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    // key -> loaded soundId (>0) ; 0 means "missing / not loaded"
    private val loaded = HashMap<String, Int>()

    private var music: MediaPlayer? = null

    private val vibrator: Vibrator? = run {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    init {
        for (name in SFX) load(name)
    }

    private fun load(name: String) {
        val resId = appContext.resources.getIdentifier(name, "raw", appContext.packageName)
        if (resId != 0) {
            loaded[name] = soundPool.load(appContext, resId, 1)
        }
    }

    fun play(name: String, volume: Float = 1f) {
        if (!prefs.soundEnabled) return
        val id = loaded[name] ?: return
        if (id > 0) soundPool.play(id, volume, volume, 1, 0, 1f)
    }

    // ---- Music ----

    fun startMusic() {
        if (!prefs.musicEnabled) return
        if (music != null) return
        val resId = appContext.resources.getIdentifier("bg_music", "raw", appContext.packageName)
        if (resId == 0) return
        music = MediaPlayer.create(appContext, resId)?.apply {
            isLooping = true
            setVolume(0.45f, 0.45f)
            start()
        }
    }

    fun stopMusic() {
        music?.let {
            try { if (it.isPlaying) it.stop() } catch (_: IllegalStateException) {}
            it.release()
        }
        music = null
    }

    fun pauseMusic() { music?.let { if (it.isPlaying) it.pause() } }
    fun resumeMusic() { if (prefs.musicEnabled) music?.start() }

    // ---- Haptics ----

    fun vibrate(ms: Long) {
        if (!prefs.vibrationEnabled) return
        val v = vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION") v.vibrate(ms)
        }
    }

    fun release() {
        stopMusic()
        soundPool.release()
    }

    companion object {
        // Expected raw resource names (without extension).
        val SFX = listOf(
            "gunshot", "reload", "footstep", "hit",
            "death", "explosion", "pickup", "enemy_voice", "victory", "game_over"
        )
    }
}
