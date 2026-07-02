package com.example.bg_offline.engine

import com.example.bg_offline.model.Obstacle
import com.example.bg_offline.model.Pickup
import com.example.bg_offline.model.WeaponType
import kotlin.random.Random

/**
 * Procedurally builds a fresh battleground every match: roads, water, houses,
 * buildings, trees, rocks, bushes (cover/hidden spots), explosive barrels and
 * scattered pickups. The randomness guarantees no two matches look alike.
 */
class MapGenerator(private val rng: Random = Random.Default) {

    val obstacles = ArrayList<Obstacle>()
    val pickups = ArrayList<Pickup>()

    fun generate(): MapGenerator {
        obstacles.clear()
        pickups.clear()

        val w = GameConfig.WORLD_W
        val h = GameConfig.WORLD_H

        // ---- Roads (cosmetic, non-blocking) crossing the map ----
        val roadH = 90f
        val ry = rng.nextFloat() * (h - 600f) + 300f
        obstacles.add(Obstacle(Obstacle.Kind.ROAD, 0f, ry, w, roadH))
        val rx = rng.nextFloat() * (w - 600f) + 300f
        obstacles.add(Obstacle(Obstacle.Kind.ROAD, rx, 0f, roadH, h))

        // ---- Water area (blocks movement) ----
        val lakeW = 500f + rng.nextFloat() * 400f
        val lakeH = 400f + rng.nextFloat() * 300f
        val lakeX = rng.nextFloat() * (w - lakeW - 400f) + 200f
        val lakeY = rng.nextFloat() * (h - lakeH - 400f) + 200f
        obstacles.add(Obstacle(Obstacle.Kind.WATER, lakeX, lakeY, lakeW, lakeH))

        // ---- Houses & buildings (with interiors = hidden places) ----
        repeat(7) {
            val bw = 220f + rng.nextFloat() * 180f
            val bh = 200f + rng.nextFloat() * 160f
            val (bx, by) = freeRect(bw, bh) ?: return@repeat
            val kind = if (rng.nextBoolean()) Obstacle.Kind.HOUSE else Obstacle.Kind.BUILDING
            obstacles.add(Obstacle(kind, bx, by, bw, bh))
        }

        // ---- Rocks ----
        repeat(22) {
            val s = 50f + rng.nextFloat() * 70f
            val (px, py) = freeRect(s, s) ?: return@repeat
            obstacles.add(Obstacle(Obstacle.Kind.ROCK, px, py, s, s * 0.8f))
        }

        // ---- Trees ----
        repeat(60) {
            val s = 55f + rng.nextFloat() * 35f
            val (px, py) = freeRect(s, s) ?: return@repeat
            obstacles.add(Obstacle(Obstacle.Kind.TREE, px, py, s, s))
        }

        // ---- Bushes (concealment / hidden places) ----
        repeat(40) {
            val s = 60f + rng.nextFloat() * 60f
            val (px, py) = freeRect(s, s) ?: return@repeat
            obstacles.add(Obstacle(Obstacle.Kind.BUSH, px, py, s, s))
        }

        // ---- Explosive barrels ----
        repeat(14) {
            val s = 42f
            val (px, py) = freeRect(s, s) ?: return@repeat
            obstacles.add(Obstacle(Obstacle.Kind.BARREL, px, py, s, s))
        }

        // ---- Pickups scattered around ----
        repeat(8) { pickups.add(makePickup(Pickup.Kind.AMMO)) }
        repeat(5) { pickups.add(makePickup(Pickup.Kind.HEALTH)) }
        repeat(4) { pickups.add(makePickup(Pickup.Kind.ARMOR)) }
        repeat(6) { pickups.add(makePickup(Pickup.Kind.LOOT_BOX)) }
        repeat(4) {
            val wt = WeaponType.LOADOUT[rng.nextInt(WeaponType.LOADOUT.size)]
            pickups.add(makePickup(Pickup.Kind.WEAPON, wt))
        }

        return this
    }

    private fun makePickup(kind: Pickup.Kind, wt: WeaponType? = null): Pickup {
        val p = freePoint()
        return Pickup(kind, p.first, p.second, wt)
    }

    /** Finds a free top-left for a rectangle of (w,h) that doesn't overlap blockers. */
    private fun freeRect(w: Float, h: Float): Pair<Float, Float>? {
        val margin = 120f
        repeat(30) {
            val x = margin + rng.nextFloat() * (GameConfig.WORLD_W - w - margin * 2)
            val y = margin + rng.nextFloat() * (GameConfig.WORLD_H - h - margin * 2)
            if (!overlapsBlocking(x, y, w, h, 40f)) return x to y
        }
        return null
    }

    private fun freePoint(): Pair<Float, Float> {
        repeat(40) {
            val x = 150f + rng.nextFloat() * (GameConfig.WORLD_W - 300f)
            val y = 150f + rng.nextFloat() * (GameConfig.WORLD_H - 300f)
            if (!pointInBlocking(x, y)) return x to y
        }
        return GameConfig.WORLD_W / 2f to GameConfig.WORLD_H / 2f
    }

    private fun overlapsBlocking(x: Float, y: Float, w: Float, h: Float, pad: Float): Boolean {
        for (o in obstacles) {
            if (!o.blocksMovement && o.kind != Obstacle.Kind.BUSH) continue
            if (x < o.right + pad && x + w > o.left - pad &&
                y < o.bottom + pad && y + h > o.top - pad
            ) return true
        }
        return false
    }

    private fun pointInBlocking(x: Float, y: Float): Boolean {
        for (o in obstacles) {
            if (!o.blocksMovement) continue
            if (o.contains(x, y)) return true
        }
        return false
    }

    /** Returns a random spawn position that is clear of blocking obstacles. */
    fun randomSpawn(minDistFrom: Pair<Float, Float>? = null, minDist: Float = 0f): Pair<Float, Float> {
        repeat(80) {
            val p = freePoint()
            if (minDistFrom != null) {
                val d = Vec2.dist(p.first, p.second, minDistFrom.first, minDistFrom.second)
                if (d < minDist) return@repeat
            }
            return p
        }
        return freePoint()
    }
}
