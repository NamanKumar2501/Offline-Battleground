package com.example.bg_offline.engine

import com.example.bg_offline.ai.EnemyBrain
import com.example.bg_offline.model.Bullet
import com.example.bg_offline.model.Enemy
import com.example.bg_offline.model.Obstacle
import com.example.bg_offline.model.Pickup
import com.example.bg_offline.model.Player
import com.example.bg_offline.model.WeaponType
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random


class GameWorld(
    val difficulty: GameConfig.Difficulty,
    val input: InputState,
    val camera: Camera,
    val events: GameEvents,
    seed: Long = System.nanoTime()
) {
    enum class State { RUNNING, WON, LOST }

    val rng = Random(seed)

    lateinit var player: Player
    val enemies = ArrayList<Enemy>(GameConfig.ENEMY_COUNT)
    var obstacles: List<Obstacle> = emptyList()
    val pickups = ArrayList<Pickup>()

    private val bulletPool = ObjectPool(256) { Bullet() }
    private val particlePool = ObjectPool(512) { Particle() }
    val bullets get() = bulletPool.all
    val particles get() = particlePool.all

    val killFeed = ArrayList<KillNote>()

    var state = State.RUNNING
        private set
    var timeLeft = GameConfig.MATCH_DURATION_SEC
        private set
    var elapsed = 0f
        private set

    var enemiesAlive = GameConfig.ENEMY_COUNT
        private set

    private val scratch = FloatArray(2)
    private var prevFiring = false
    private var footstepTimer = 0f
    // ---- Setup ----

    fun start() {
        val gen = MapGenerator(rng).generate()
        obstacles = gen.obstacles
        pickups.clear()
        pickups.addAll(gen.pickups)

        val pStart = gen.randomSpawn()
        player = Player(pStart.first, pStart.second)

        enemies.clear()
        repeat(GameConfig.ENEMY_COUNT) { i ->
            val sp = gen.randomSpawn(minDistFrom = pStart.first to pStart.second, minDist = 750f)
            val e = Enemy(sp.first, sp.second, i)
            e.targetX = sp.first
            e.targetY = sp.second
            e.repositionTimer = rng.nextFloat() * 2f
            enemies.add(e)
        }
        enemiesAlive = GameConfig.ENEMY_COUNT
        state = State.RUNNING
    }

    // ---- Main update ----

    fun update(dt: Float) {
        if (state != State.RUNNING) {
            updateParticles(dt)   // let lingering effects fade on the end screen
            return
        }

        elapsed += dt
        timeLeft -= dt
        if (timeLeft <= 0f) {
            timeLeft = 0f
            endMatch(win = false)
        }

        updatePlayer(dt)
        for (e in enemies) {
            if (e.alive) EnemyBrain.update(e, this, dt) else e.deathTimer -= dt
            e.weapon.update(dt)
            if (e.muzzleFlash > 0f) e.muzzleFlash -= dt
            if (e.hitFlash > 0f) e.hitFlash -= dt
        }
        updateBullets(dt)
        updateParticles(dt)
        updatePickups()
        updateKillFeed(dt)

        camera.follow(player.x, player.y, dt)

        if (enemiesAlive <= 0 && state == State.RUNNING) endMatch(win = true)
    }

    // ---- Player ----

    private fun updatePlayer(dt: Float) {
        val p = player
        p.weapon.update(dt)
        if (p.muzzleFlash > 0f) p.muzzleFlash -= dt
        if (p.hitFlash > 0f) p.hitFlash -= dt
        if (p.jumpTimer > 0f) p.jumpTimer -= dt

        if (!p.alive) {
            p.deathTimer -= dt
            return
        }

        // ---- Movement ----
        var mx = input.moveX
        var my = input.moveY
        val mag = Vec2.len(mx, my)
        p.moving = mag > 0.08f
        if (mag > 1f) { mx /= mag; my /= mag }

        var speed = GameConfig.PLAYER_WALK_SPEED
        p.sprinting = input.sprinting && p.moving && !input.aiming
        if (p.sprinting) speed *= GameConfig.PLAYER_SPRINT_MULT
        if (input.aiming) speed *= GameConfig.PLAYER_AIM_MULT

        if (p.moving) {
            moveCircle(p.x, p.y, mx * speed * dt, my * speed * dt, GameConfig.PLAYER_RADIUS)
            p.x = scratch[0]; p.y = scratch[1]
            p.walkPhase += dt * (if (p.sprinting) 16f else 10f)
            footstepTimer -= dt
            if (footstepTimer <= 0f) {
                events.onFootstep()
                footstepTimer = if (p.sprinting) 0.28f else 0.42f
            }
        }

        // ---- Facing (single-stick + aim assist toward nearest visible enemy) ----
        val aimTarget = nearestVisibleEnemy(p.x, p.y, p.weapon.type.range)
        if ((input.firing || input.aiming) && aimTarget != null) {
            p.facing = atan2(aimTarget.y - p.y, aimTarget.x - p.x)
        } else if (p.moving) {
            p.facing = atan2(my, mx)
        }

        // ---- Jump (small dodge hop) ----
        if (input.consumeJump() && p.jumpTimer <= 0f) {
            p.jumpTimer = 0.45f
        }

        // ---- Weapon switch / reload ----
        if (input.consumeSwitch()) {
            p.nextWeapon()
        }
        if (input.consumeReload()) {
            if (p.weapon.ammoInMag < p.weapon.type.magSize && p.weapon.reserveAmmo > 0) {
                p.weapon.startReload()
                events.onReload()
            }
        }
        if (p.weapon.ammoInMag <= 0 && !p.weapon.isReloading && p.weapon.reserveAmmo > 0) {
            p.weapon.startReload()
            events.onReload()
        }

        // ---- Firing ----
        val wantFire = input.firing && p.alive
        val trigger = if (p.weapon.type.auto) wantFire else (wantFire && !prevFiring)
        if (trigger && p.weapon.canFire()) firePlayer()
        prevFiring = wantFire
    }

    private fun firePlayer() {
        val p = player
        val w = p.weapon
        w.onFired()
        p.muzzleFlash = 0.06f
        events.onShoot(w.type)
        camera.shake(if (w.type == WeaponType.SNIPER) 14f else 6f, 0.18f)
        val mx = p.x + cos(p.facing) * (GameConfig.PLAYER_RADIUS + 6f)
        val my = p.y + sin(p.facing) * (GameConfig.PLAYER_RADIUS + 6f)
        spawnMuzzleSmoke(mx, my, p.facing)
        repeat(w.type.pellets) {
            val ang = p.facing + (rng.nextFloat() - 0.5f) * 2f * w.type.spread
            spawnBullet(mx, my, ang, w.type.bulletSpeed, w.type.damage, fromPlayer = true)
            p.shotsFired++
        }
    }

    // ---- Enemy combat hooks (called by EnemyBrain) ----

    fun moveEnemy(e: Enemy, dx: Float, dy: Float) {
        moveCircle(e.x, e.y, dx, dy, GameConfig.ENEMY_RADIUS)
        e.x = scratch[0]; e.y = scratch[1]
    }

    fun enemyShoot(e: Enemy, aimError: Float, cooldownMult: Float) {
        val w = e.weapon
        w.onFired()
        w.cooldown *= cooldownMult
        e.muzzleFlash = 0.06f
        events.onShoot(WeaponType.ASSAULT_RIFLE)
        val mx = e.x + cos(e.facing) * (GameConfig.ENEMY_RADIUS + 6f)
        val my = e.y + sin(e.facing) * (GameConfig.ENEMY_RADIUS + 6f)
        spawnMuzzleSmoke(mx, my, e.facing)
        val ang = e.facing + (rng.nextFloat() - 0.5f) * 2f * aimError
        val dmg = w.type.damage * difficulty.enemyDamageMult
        spawnBullet(mx, my, ang, w.type.bulletSpeed, dmg, fromPlayer = false)
    }

    fun enemyVoice(e: Enemy) {
        events.onEnemyVoice()
    }

    // ---- Bullets ----

    private fun spawnBullet(x: Float, y: Float, angle: Float, speed: Float, dmg: Float, fromPlayer: Boolean) {
        val b = bulletPool.obtain { it.active }
        b.spawn(x, y, cos(angle) * speed, sin(angle) * speed, dmg, fromPlayer, GameConfig.BULLET_LIFETIME)
    }

    private fun updateBullets(dt: Float) {
        for (b in bulletPool.all) {
            if (!b.active) continue
            val nx = b.x + b.vx * dt
            val ny = b.y + b.vy * dt
            b.life -= dt
            if (b.life <= 0f) { b.deactivate(); continue }

            // Obstacle blocking (and barrel damage) along travel segment.
            val hitObs = Collision.bulletBlocked(b.x, b.y, nx, ny, obstacles)
            if (hitObs != null) {
                spawnSparks(b.x, b.y)
                if (hitObs.kind == Obstacle.Kind.BARREL && !hitObs.destroyed) {
                    hitObs.hp -= b.damage
                    if (hitObs.hp <= 0f) explodeBarrel(hitObs)
                }
                b.deactivate()
                continue
            }

            // Entity hits.
            if (b.fromPlayer) {
                var hit: Enemy? = null
                var bestT = Float.MAX_VALUE
                for (e in enemies) {
                    if (!e.alive) continue
                    val t = segCircleHit(b.x, b.y, nx, ny, e.x, e.y, GameConfig.ENEMY_RADIUS)
                    if (t in 0f..1f && t < bestT) { bestT = t; hit = e }
                }
                if (hit != null) {
                    onEnemyHit(hit, b)
                    b.deactivate()
                    continue
                }
            } else {
                if (player.alive) {
                    val t = segCircleHit(b.x, b.y, nx, ny, player.x, player.y, GameConfig.PLAYER_RADIUS)
                    if (t in 0f..1f) {
                        onPlayerHit(b)
                        b.deactivate()
                        continue
                    }
                }
            }
            b.x = nx; b.y = ny
        }
    }

    private fun onEnemyHit(e: Enemy, b: Bullet) {
        val headshot = rng.nextFloat() < 0.18f
        val dmg = if (headshot) b.damage * GameConfig.HEADSHOT_MULT else b.damage
        player.shotsHit++
        events.onHit()
        spawnBlood(e.x, e.y)
        val killed = e.applyDamage(dmg)
        if (killed) {
            enemiesAlive--
            player.kills++
            if (headshot) player.headshots++
            spawnBlood(e.x, e.y, big = true)
            events.onEnemyDeath()
            addKill(if (headshot) "HEADSHOT KILL" else "ENEMY DOWN", headshot)
        } else if (headshot) {
            addKill("HEADSHOT", true)
        }
    }

    private fun onPlayerHit(b: Bullet) {
        val headshot = rng.nextFloat() < 0.12f
        val dmg = if (headshot) b.damage * GameConfig.HEADSHOT_MULT else b.damage
        events.onHit()
        camera.shake(8f, 0.2f)
        spawnBlood(player.x, player.y)
        val died = player.applyDamage(dmg)
        if (died) {
            events.onPlayerDeath()
            spawnBlood(player.x, player.y, big = true)
            endMatch(win = false)
        }
    }

    private fun explodeBarrel(o: Obstacle) {
        o.destroyed = true
        events.onExplosion()
        camera.shake(20f, 0.4f)
        spawnExplosion(o.cx, o.cy)
        val radius = 200f
        // Damage enemies.
        for (e in enemies) {
            if (!e.alive) continue
            val d = Vec2.dist(e.x, e.y, o.cx, o.cy)
            if (d < radius) {
                val killed = e.applyDamage(90f * (1f - d / radius))
                if (killed) {
                    enemiesAlive--
                    player.kills++
                    events.onEnemyDeath()
                    addKill("ENEMY DOWN", false)
                }
            }
        }
        // Damage player.
        if (player.alive) {
            val d = Vec2.dist(player.x, player.y, o.cx, o.cy)
            if (d < radius) {
                val died = player.applyDamage(70f * (1f - d / radius))
                if (died) { events.onPlayerDeath(); endMatch(false) }
            }
        }
        // Chain-react nearby barrels.
        for (other in obstacles) {
            if (other === o || other.kind != Obstacle.Kind.BARREL || other.destroyed) continue
            if (Vec2.dist(other.cx, other.cy, o.cx, o.cy) < radius) {
                other.hp = 0f
                explodeBarrel(other)
            }
        }
    }

    // ---- Pickups ----

    private fun updatePickups() {
        if (!player.alive) return
        for (pk in pickups) {
            if (pk.collected) continue
            if (Vec2.distSq(player.x, player.y, pk.x, pk.y) <
                (pk.radius + GameConfig.PLAYER_RADIUS) * (pk.radius + GameConfig.PLAYER_RADIUS)
            ) {
                collect(pk)
            }
        }
    }

    private fun collect(pk: Pickup) {
        pk.collected = true
        events.onPickup()
        when (pk.kind) {
            Pickup.Kind.AMMO -> player.weapon.addAmmo(player.weapon.type.magSize * 2)
            Pickup.Kind.HEALTH -> player.heal(40f)
            Pickup.Kind.ARMOR -> player.addArmor(50f)
            Pickup.Kind.WEAPON -> {
                val idx = player.weapons.indexOfFirst { it.type == pk.weaponType }
                if (idx >= 0) {
                    player.weapons[idx].addAmmo(player.weapons[idx].type.magSize * 3)
                    player.switchTo(idx)
                }
            }
            Pickup.Kind.LOOT_BOX -> {
                player.heal(25f); player.addArmor(25f)
                player.weapon.addAmmo(player.weapon.type.magSize * 2)
            }
        }
    }

    // ---- Particles ----

    private fun updateParticles(dt: Float) {
        for (p in particlePool.all) if (p.active) p.update(dt)
    }

    private fun spawnMuzzleSmoke(x: Float, y: Float, angle: Float) {
        repeat(3) {
            val p = particlePool.obtain { it.active }
            val sp = 40f + rng.nextFloat() * 60f
            val a = angle + (rng.nextFloat() - 0.5f) * 0.6f
            p.spawn(x, y, cos(a) * sp, sin(a) * sp, 0.35f, 10f + rng.nextFloat() * 8f, Particle.Kind.SMOKE)
        }
    }

    private fun spawnSparks(x: Float, y: Float) {
        repeat(4) {
            val p = particlePool.obtain { it.active }
            val a = rng.nextFloat() * Math.PI.toFloat() * 2f
            val sp = 80f + rng.nextFloat() * 120f
            p.spawn(x, y, cos(a) * sp, sin(a) * sp, 0.25f, 4f, Particle.Kind.SPARK)
        }
    }

    private fun spawnBlood(x: Float, y: Float, big: Boolean = false) {
        val n = if (big) 14 else 6
        repeat(n) {
            val p = particlePool.obtain { it.active }
            val a = rng.nextFloat() * Math.PI.toFloat() * 2f
            val sp = 60f + rng.nextFloat() * 140f
            p.spawn(x, y, cos(a) * sp, sin(a) * sp, 0.4f + rng.nextFloat() * 0.3f,
                3f + rng.nextFloat() * 4f, Particle.Kind.BLOOD)
        }
    }

    private fun spawnExplosion(x: Float, y: Float) {
        repeat(30) {
            val p = particlePool.obtain { it.active }
            val a = rng.nextFloat() * Math.PI.toFloat() * 2f
            val sp = 120f + rng.nextFloat() * 260f
            val k = if (rng.nextBoolean()) Particle.Kind.EXPLOSION else Particle.Kind.SMOKE
            p.spawn(x, y, cos(a) * sp, sin(a) * sp, 0.5f + rng.nextFloat() * 0.5f,
                14f + rng.nextFloat() * 16f, k)
        }
    }

    // ---- Kill feed ----

    private fun addKill(text: String, headshot: Boolean) {
        events.onKill(text, headshot)
        killFeed.add(0, KillNote(text, headshot))
        while (killFeed.size > 4) killFeed.removeAt(killFeed.size - 1)
    }

    private fun updateKillFeed(dt: Float) {
        val it = killFeed.iterator()
        while (it.hasNext()) {
            val k = it.next()
            k.timer -= dt
            if (k.timer <= 0f) it.remove()
        }
    }

    // ---- Helpers ----

    private fun nearestVisibleEnemy(x: Float, y: Float, range: Float): Enemy? {
        var best: Enemy? = null
        var bestD = range * range
        for (e in enemies) {
            if (!e.alive) continue
            val d = Vec2.distSq(x, y, e.x, e.y)
            if (d < bestD && Collision.hasLineOfSight(x, y, e.x, e.y, obstacles)) {
                bestD = d; best = e
            }
        }
        return best
    }

    private fun moveCircle(x: Float, y: Float, dx: Float, dy: Float, r: Float) {
        // Resolve X and Y separately for smooth wall sliding.
        Collision.resolveCircle(x + dx, y, r, obstacles, scratch)
        val rx = scratch[0]
        Collision.resolveCircle(rx, y + dy, r, obstacles, scratch)
        val ry = scratch[1]
        scratch[0] = rx; scratch[1] = ry
    }

    /** Returns the parametric t in [0,1] where a segment first enters a circle, or -1. */
    private fun segCircleHit(
        ax: Float, ay: Float, bx: Float, by: Float,
        cx: Float, cy: Float, r: Float
    ): Float {
        val dx = bx - ax; val dy = by - ay
        val fx = ax - cx; val fy = ay - cy
        val a = dx * dx + dy * dy
        if (a < 1e-6f) return if (fx * fx + fy * fy <= r * r) 0f else -1f
        val b = 2f * (fx * dx + fy * dy)
        val c = fx * fx + fy * fy - r * r
        var disc = b * b - 4f * a * c
        if (disc < 0f) return -1f
        disc = kotlin.math.sqrt(disc)
        val t1 = (-b - disc) / (2f * a)
        if (t1 in 0f..1f) return t1
        val t2 = (-b + disc) / (2f * a)
        if (t2 in 0f..1f) return t2
        return -1f
    }

    private fun endMatch(win: Boolean) {
        if (state != State.RUNNING) return
        state = if (win) State.WON else State.LOST
        if (win) events.onVictory() else events.onGameOver()
    }

    fun buildResult(): GameResult = GameResult(
        win = state == State.WON,
        kills = player.kills,
        headshots = player.headshots,
        accuracy = player.accuracy,
        survivalSeconds = elapsed,
        enemiesRemaining = enemiesAlive
    )
}
