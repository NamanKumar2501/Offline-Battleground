package com.example.bg_offline.engine

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.example.bg_offline.audio.AudioManager
import com.example.bg_offline.model.WeaponType
import com.example.bg_offline.ui.Controls
import com.example.bg_offline.ui.HudRenderer

/**
 * The live game surface. Owns the fixed-timestep game loop on its own thread,
 * drives the [GameWorld] simulation, renders the world + HUD + controls, routes
 * touch input and forwards audio/haptic events. Targets 60 FPS.
 */
class GameView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : SurfaceView(context, attrs), SurfaceHolder.Callback, GameEvents {

    interface Listener {
        fun onMatchEnded(result: GameResult)
        fun onPauseRequested()
    }

    var listener: Listener? = null
    var audio: AudioManager? = null
    var difficulty: GameConfig.Difficulty = GameConfig.Difficulty.MEDIUM
    var showFps = true

    private val input = InputState()
    private val camera = Camera()
    private val controls = Controls(input)
    private val hud = HudRenderer()
    private val renderer = GameRenderer()

    @Volatile private lateinit var world: GameWorld

    @Volatile private var running = false
    @Volatile var paused = false
    private var thread: Thread? = null
    private var resultReported = false

    private var fps = 0
    private var fpsAccum = 0
    private var fpsTimer = 0f

    init {
        holder.addCallback(this)
        isFocusable = true
    }

    /** Builds a fresh match. Call before the surface starts rendering. */
    fun newGame() {
        world = GameWorld(difficulty, input, camera, this)
        world.start()
        resultReported = false
        paused = false
        controls.reset()
    }

    // ---- Surface lifecycle ----

    override fun surfaceCreated(holder: SurfaceHolder) {
        camera.resize(width.toFloat(), height.toFloat())
        controls.resize(width.toFloat(), height.toFloat())
        hud.resize(width.toFloat(), height.toFloat())
        if (!::world.isInitialized) newGame()
        startLoop()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, w: Int, h: Int) {
        camera.resize(w.toFloat(), h.toFloat())
        controls.resize(w.toFloat(), h.toFloat())
        hud.resize(w.toFloat(), h.toFloat())
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        stopLoop()
    }

    private fun startLoop() {
        if (running) return
        running = true
        thread = Thread({ loop() }, "GameLoop").also { it.start() }
    }

    private fun stopLoop() {
        running = false
        try { thread?.join(500) } catch (_: InterruptedException) {}
        thread = null
    }

    fun pause() { paused = true }
    fun resume() { paused = false }

    // ---- Game loop (fixed timestep, ~60 Hz) ----

    private fun loop() {
        val step = 1f / GameConfig.TARGET_FPS
        var last = System.nanoTime()
        var accumulator = 0f
        while (running) {
            val now = System.nanoTime()
            var frame = (now - last) / 1_000_000_000f
            last = now
            if (frame > 0.1f) frame = 0.1f   // clamp after stalls
            accumulator += frame

            if (!paused) {
                while (accumulator >= step) {
                    world.update(step)
                    accumulator -= step
                }
            } else {
                accumulator = 0f
            }

            render()

            // FPS accounting.
            fpsAccum++
            fpsTimer += frame
            if (fpsTimer >= 1f) { fps = fpsAccum; fpsAccum = 0; fpsTimer = 0f }

            // Report match end once, on the UI thread.
            if (!resultReported && world.state != GameWorld.State.RUNNING) {
                resultReported = true
                val res = world.buildResult()
                post { listener?.onMatchEnded(res) }
            }

            // Sleep to cap frame-rate and save battery.
            val elapsed = (System.nanoTime() - now) / 1_000_000f
            val sleep = (1000f / GameConfig.TARGET_FPS - elapsed).toLong()
            if (sleep > 1) { try { Thread.sleep(sleep) } catch (_: InterruptedException) {} }
        }
    }

    private fun render() {
        val h = holder
        if (!h.surface.isValid) return
        var canvas: Canvas? = null
        try {
            canvas = h.lockCanvas()
            if (canvas != null) {
                renderer.draw(canvas, world, camera)
                hud.draw(canvas, world, fps, showFps)
                if (world.player.alive && world.state == GameWorld.State.RUNNING) controls.draw(canvas)
            }
        } finally {
            if (canvas != null) try { h.unlockCanvasAndPost(canvas) } catch (_: Exception) {}
        }
    }

    // ---- Touch ----

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (paused || world.state != GameWorld.State.RUNNING) return true
        val action = event.actionMasked
        when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val idx = event.actionIndex
                val id = event.getPointerId(idx)
                val x = event.getX(idx); val y = event.getY(idx)
                if (hud.pauseButton.contains(x, y)) {
                    post { listener?.onPauseRequested() }
                    return true
                }
                controls.onDown(id, x, y)
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    controls.onMove(event.getPointerId(i), event.getX(i), event.getY(i))
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                val idx = event.actionIndex
                controls.onUp(event.getPointerId(idx))
            }
        }
        return true
    }

    // ---- GameEvents -> audio + haptics ----

    override fun onShoot(type: WeaponType) {
        audio?.play("gunshot", if (type == WeaponType.SNIPER) 1f else 0.8f)
    }
    override fun onReload() { audio?.play("reload") }
    override fun onHit() { audio?.play("hit", 0.7f); audio?.vibrate(15) }
    override fun onEnemyDeath() { audio?.play("death", 0.8f) }
    override fun onPlayerDeath() { audio?.play("death"); audio?.vibrate(300) }
    override fun onExplosion() { audio?.play("explosion"); audio?.vibrate(140) }
    override fun onPickup() { audio?.play("pickup") }
    override fun onEnemyVoice() { audio?.play("enemy_voice", 0.7f) }
    override fun onFootstep() { audio?.play("footstep", 0.35f) }
    override fun onVictory() { audio?.play("victory") }
    override fun onGameOver() { audio?.play("game_over") }
    override fun onKill(text: String, headshot: Boolean) { if (headshot) audio?.vibrate(40) }
}
