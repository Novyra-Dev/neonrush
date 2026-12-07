package org.novyra.neonrush

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class Kind { COIN, ROCK, ZIGZAG, SHIELD, SLOW, MAGNET, DOUBLE, EXPLODER, CHASER, BOUNCER, DIVER }

enum class Phase { READY, PLAYING, OVER }

enum class FxKind { GOLD, RED, GREEN, VIOLET, ORANGE, PINK, YELLOW }

/** Sound effects the engine asks for. The screen plays them; the engine stays free of Android code. */
enum class Sfx { COIN, HIT, SHIELD, SLOW, MAGNET, DOUBLE, EXPLODE, ABSORB, GAMEOVER, ACHIEVEMENT }

class Item(var x: Float, var y: Float, val r: Float, val kind: Kind, val speedFactor: Float) {
    /** Where the item started sideways; zigzag rocks sway around this point. */
    val baseX = x
    var age = 0f
    /** Sideways speed in units per second. Used by explosion shards. */
    var vx = 0f
}

/**
 * A helper orb that follows the ball. It collects coins close to it and,
 * once every [GameEngine.COMPANION_RECHARGE] seconds, absorbs one rock hit.
 */
class Companion(var x: Float, var y: Float) {
    var ready = true
    var rechargeLeft = 0f
}

/** A short-lived spark. Purely visual; it never affects gameplay. */
class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val kind: FxKind
)

/**
 * Pure game logic, no Android classes, so it can be unit tested.
 * The world is [width] units wide (default 100) and [height] units tall (set from the screen's shape).
 */
class GameEngine(
    val width: Float = 100f,
    val height: Float,
    private val rnd: Random = Random.Default
) {
    val playerR = 5f
    val playerY: Float get() = height - 18f

    var playerX = width / 2f
        private set
    var phase = Phase.READY
        private set
    var score = 0
    var lives = 3
    var combo = 0
    var elapsed = 0f
    var hitFlash = 0f
    var shieldLeft = 0f
        private set
    var slowLeft = 0f
        private set
    /** Seconds left on the magnet: coins near the ball are pulled in. */
    var magnetLeft = 0f
        private set
    /** Seconds left on double points: coins are worth twice as much. */
    var doubleLeft = 0f
        private set
    /** Screen shake strength, decays to 0. Drawn by the screen, not used for gameplay. */
    var shake = 0f
        private set
    val items = ArrayList<Item>()
    val particles = ArrayList<Particle>()
    /** Recent player x positions (oldest first), for the motion trail. Fixed array, no boxing. */
    private val trailBuf = FloatArray(TRAIL_LENGTH)
    var trailCount = 0
        private set
    val stats = RunStats()
    /** Sounds requested since the screen last played them. */
    val sounds = ArrayList<Sfx>()
    val buddy = Companion(width / 2f, height - 30f)

    /** Shards produced during this frame. Added after the item loop, so the list is not changed while iterating. */
    private val pendingShards = ArrayList<Item>()
    private var spawnTimer = 0f

    val level: Int get() = 1 + (elapsed / 15f).toInt()

    /** Which stage the current level is in. */
    val stageIndex: Int get() = (level - 1) % STAGES.size
    val stage: Stage get() = STAGES[stageIndex]

    private fun baseSpeed(): Float = min(110f, 45f + 5f * (level - 1))

    private fun spawnInterval(): Float = max(0.3f, 0.7f - 0.04f * (level - 1))

    private fun chaseSpeed(): Float = min(30f, 14f + 2f * (level - 1))

    fun start() {
        items.clear()
        pendingShards.clear()
        sounds.clear()
        particles.clear()
        trailCount = 0
        stats.reset()
        score = 0
        lives = 3
        combo = 0
        elapsed = 0f
        hitFlash = 0f
        shieldLeft = 0f
        slowLeft = 0f
        magnetLeft = 0f
        doubleLeft = 0f
        shake = 0f
        spawnTimer = 0f
        playerX = width / 2f
        buddy.x = playerX
        buddy.y = playerY - COMPANION_OFFSET
        buddy.ready = true
        buddy.rechargeLeft = 0f
        phase = Phase.PLAYING
    }

    fun movePlayer(x: Float) {
        playerX = x.coerceIn(playerR, width - playerR)
    }

    /** Trail point i, from oldest (0) to newest (trailCount - 1). */
    fun trailX(i: Int): Float = trailBuf[i]

    private fun pushTrail(x: Float) {
        if (trailCount < TRAIL_LENGTH) {
            trailBuf[trailCount] = x
            trailCount += 1
        } else {
            System.arraycopy(trailBuf, 1, trailBuf, 0, TRAIL_LENGTH - 1)
            trailBuf[TRAIL_LENGTH - 1] = x
        }
    }

    private fun spawn() {
        val roll = rnd.nextFloat()
        val kind = when {
            roll < 0.24f -> Kind.COIN
            roll < 0.27f -> Kind.SHIELD
            roll < 0.30f -> Kind.SLOW
            roll < 0.33f -> Kind.MAGNET
            roll < 0.36f -> Kind.DOUBLE
            level >= 2 && roll < 0.56f -> Kind.ZIGZAG
            level >= 2 && roll < 0.66f -> Kind.EXPLODER
            level >= 3 && roll < 0.76f -> Kind.CHASER
            level >= 2 && roll < 0.80f -> Kind.BOUNCER
            level >= 4 && roll < 0.86f -> Kind.DIVER
            else -> Kind.ROCK
        }
        val r = when (kind) {
            Kind.COIN -> 3f
            Kind.SHIELD, Kind.SLOW, Kind.MAGNET, Kind.DOUBLE -> 3.5f
            Kind.EXPLODER, Kind.BOUNCER, Kind.CHASER -> 4.5f
            Kind.DIVER -> 4f
            else -> 4f + rnd.nextFloat() * 3f
        }
        val x = r + rnd.nextFloat() * (width - 2f * r)
        val speed = 0.8f + rnd.nextFloat() * 0.5f
        val item = Item(x, -r, r, kind, speed)
        if (kind == Kind.BOUNCER) {
            // Starts moving sideways, in a random direction, and bounces off the walls.
            val sideways = 18f + rnd.nextFloat() * 12f
            item.vx = if (rnd.nextBoolean()) sideways else -sideways
        }
        items.add(item)
    }

    /** Adds a burst of sparks at (x, y). The total is capped so effects stay cheap. */
    fun burst(x: Float, y: Float, kind: FxKind, count: Int) {
        repeat(count) {
            val angle = rnd.nextFloat() * 6.2831855f
            val speed = 15f + rnd.nextFloat() * 35f
            val life = 0.4f + rnd.nextFloat() * 0.4f
            particles.add(
                Particle(x, y, kotlin.math.cos(angle) * speed, kotlin.math.sin(angle) * speed, life, life, kind)
            )
        }
        if (particles.size > MAX_PARTICLES) particles.subList(0, particles.size - MAX_PARTICLES).clear()
    }

    private fun stepEffects(dt: Float) {
        shake = max(0f, shake - dt * 2.5f)
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life -= dt
            if (p.life <= 0f) {
                it.remove()
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vy += 30f * dt
            }
        }
    }

    private fun updateCompanion(dt: Float) {
        // Glides after the ball with a little lag, hovering just above it.
        buddy.x += (playerX - buddy.x) * min(1f, 6f * dt)
        buddy.y = playerY - COMPANION_OFFSET
        if (!buddy.ready) {
            buddy.rechargeLeft -= dt
            if (buddy.rechargeLeft <= 0f) {
                buddy.ready = true
                buddy.rechargeLeft = 0f
            }
        }
    }

    private fun companionNear(item: Item): Boolean {
        val dx = buddy.x - item.x
        val dy = buddy.y - item.y
        return dx * dx + dy * dy <= COMPANION_RANGE * COMPANION_RANGE
    }

    private fun collectCoin(item: Item) {
        combo += 1
        stats.coins += 1
        stats.bestCombo = max(stats.bestCombo, combo)
        val multiplier = if (doubleLeft > 0f) 2 else 1
        score += 10 * min(combo, 5) * multiplier
        stats.score = score
        burst(item.x, item.y, FxKind.GOLD, 12)
        sounds.add(Sfx.COIN)
    }

    private fun isDiving(item: Item): Boolean {
        val aboveBy = playerY - item.y
        return kotlin.math.abs(item.x - playerX) < DIVE_X && aboveBy in 0f..DIVE_RANGE
    }

    /** Moves a coin toward the ball when the magnet is on and the coin is close enough. */
    private fun pullCoin(item: Item, dt: Float) {
        val dx = playerX - item.x
        val dy = playerY - item.y
        if (dx * dx + dy * dy > MAGNET_RANGE * MAGNET_RANGE) return
        val k = min(1f, 5f * dt)
        item.x += dx * k
        item.y += dy * k
    }

    /** A rock that reached the explosion line breaks into shards that fan out. */
    private fun explode(item: Item) {
        stats.explosions += 1
        burst(item.x, item.y, FxKind.ORANGE, 18)
        sounds.add(Sfx.EXPLODE)
        for (i in 0 until SHARDS) {
            val deg = -60f + 40f * i
            val shard = Item(item.x, item.y, 2.2f, Kind.ROCK, 1.2f)
            shard.vx = sin(deg * 0.017453292f) * 35f
            pendingShards.add(shard)
        }
    }

    fun update(rawDt: Float) {
        val dt = min(rawDt, 0.05f)
        stepEffects(dt)
        if (phase != Phase.PLAYING) return
        elapsed += dt
        hitFlash = max(0f, hitFlash - dt)
        shieldLeft = max(0f, shieldLeft - dt)
        slowLeft = max(0f, slowLeft - dt)
        magnetLeft = max(0f, magnetLeft - dt)
        doubleLeft = max(0f, doubleLeft - dt)
        stats.maxLevel = max(stats.maxLevel, level)

        pushTrail(playerX)
        updateCompanion(dt)

        spawnTimer -= dt
        if (spawnTimer <= 0f) {
            spawnTimer += spawnInterval()
            spawn()
        }

        val speed = baseSpeed() * (if (slowLeft > 0f) 0.5f else 1f)
        val iter = items.iterator()
        while (iter.hasNext()) {
            val item = iter.next()
            item.age += dt
            // A diver rushes down when it is lined up just above the ball.
            val mult = if (item.kind == Kind.DIVER && isDiving(item)) DIVE_MULTIPLIER else 1f
            item.y += speed * item.speedFactor * mult * dt

            when (item.kind) {
                Kind.ZIGZAG -> item.x = (item.baseX + sin(item.age * 3f) * 12f).coerceIn(item.r, width - item.r)
                Kind.COIN -> if (magnetLeft > 0f) pullCoin(item, dt)
                Kind.CHASER -> {
                    val maxStep = chaseSpeed() * dt
                    item.x += (playerX - item.x).coerceIn(-maxStep, maxStep)
                    item.x = item.x.coerceIn(item.r, width - item.r)
                }
                else -> {}
            }
            if (item.vx != 0f) {
                item.x += item.vx * dt
                if (item.x < item.r || item.x > width - item.r) item.vx = -item.vx
                item.x = item.x.coerceIn(item.r, width - item.r)
            }

            if (item.kind == Kind.COIN && companionNear(item)) {
                iter.remove()
                collectCoin(item)
                continue
            }

            if (item.kind == Kind.EXPLODER && item.y >= height * EXPLODE_LINE) {
                iter.remove()
                explode(item)
                continue
            }

            val dx = item.x - playerX
            val dy = item.y - playerY
            val reach = item.r + playerR
            if (dx * dx + dy * dy <= reach * reach) {
                iter.remove()
                when (item.kind) {
                    Kind.COIN -> collectCoin(item)
                    Kind.SHIELD -> {
                        shieldLeft = SHIELD_SECONDS
                        burst(item.x, item.y, FxKind.GREEN, 16)
        sounds.add(Sfx.SHIELD)
                    }
                    Kind.SLOW -> {
                        slowLeft = SLOW_SECONDS
                        stats.slowUses += 1
                        burst(item.x, item.y, FxKind.VIOLET, 16)
        sounds.add(Sfx.SLOW)
                    }
                    Kind.MAGNET -> {
                        magnetLeft = MAGNET_SECONDS
                        stats.magnetUses += 1
                        burst(item.x, item.y, FxKind.PINK, 16)
        sounds.add(Sfx.MAGNET)
                    }
                    Kind.DOUBLE -> {
                        doubleLeft = DOUBLE_SECONDS
                        burst(item.x, item.y, FxKind.YELLOW, 16)
        sounds.add(Sfx.DOUBLE)
                    }
                    Kind.ROCK, Kind.ZIGZAG, Kind.CHASER, Kind.EXPLODER, Kind.BOUNCER, Kind.DIVER -> {
                        if (shieldLeft > 0f) {
                            // The shield takes the hit: no life lost, combo kept.
                            shieldLeft = 0f
                            stats.shieldBlocks += 1
                            burst(item.x, item.y, FxKind.GREEN, 20)
        sounds.add(Sfx.ABSORB)
                        } else if (buddy.ready) {
                            buddy.ready = false
                            buddy.rechargeLeft = COMPANION_RECHARGE
                            burst(item.x, item.y, FxKind.VIOLET, 14)
        sounds.add(Sfx.ABSORB)
                        } else {
                            lives -= 1
                            combo = 0
                            hitFlash = 0.4f
                            shake = 1f
                            burst(item.x, item.y, FxKind.RED, 22)
        sounds.add(Sfx.HIT)
                            if (lives <= 0) {
                                sounds.add(Sfx.GAMEOVER)
                                phase = Phase.OVER
                                return
                            }
                        }
                    }
                }
            } else if (item.y - item.r > height) {
                iter.remove()
                when (item.kind) {
                    Kind.COIN -> combo = 0
                    Kind.ROCK, Kind.ZIGZAG, Kind.EXPLODER, Kind.BOUNCER, Kind.DIVER -> stats.dodges += 1
                    Kind.CHASER -> {
                        stats.dodges += 1
                        stats.chaserDodges += 1
                    }
                    else -> {}
                }
            }
        }

        if (pendingShards.isNotEmpty()) {
            items.addAll(pendingShards)
            pendingShards.clear()
        }
    }

    companion object {
        const val SHIELD_SECONDS = 8f
        const val SLOW_SECONDS = 6f
        const val MAGNET_SECONDS = 8f
        const val DOUBLE_SECONDS = 10f
        const val MAGNET_RANGE = 30f
        const val MAX_PARTICLES = 80
        const val TRAIL_LENGTH = 10
        /** Exploder rocks break apart at this fraction of the screen height. */
        const val EXPLODE_LINE = 0.55f
        const val SHARDS = 4
        /** Divers speed up by this factor when lined up above the ball. */
        const val DIVE_MULTIPLIER = 2.5f
        const val DIVE_X = 18f
        const val DIVE_RANGE = 60f
        /** How far above the ball the companion hovers. */
        const val COMPANION_OFFSET = 12f
        /** Coins this close to the companion are collected automatically. */
        const val COMPANION_RANGE = 12f
        const val COMPANION_RECHARGE = 10f
    }
}
