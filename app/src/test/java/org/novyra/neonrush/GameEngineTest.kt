package org.novyra.neonrush

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {
    /** A started engine where the companion will not absorb hits, so tests see the player's own hits. */
    private fun newEngine() = GameEngine(height = 200f, rnd = Random(1)).also {
        it.start()
        it.buddy.ready = false
        it.buddy.rechargeLeft = 1000f
    }

    @Test
    fun coinAddsScoreAndCombo() {
        val e = newEngine()
        e.items.add(Item(e.playerX, e.playerY, 3f, Kind.COIN, 1f))
        e.update(0.016f)
        assertEquals(10, e.score)
        assertEquals(1, e.combo)
    }

    @Test
    fun rockCostsOneLifeAndResetsCombo() {
        val e = newEngine()
        e.combo = 3
        e.items.add(Item(e.playerX, e.playerY, 4f, Kind.ROCK, 1f))
        e.update(0.016f)
        assertEquals(2, e.lives)
        assertEquals(0, e.combo)
    }

    @Test
    fun threeRocksEndTheGame() {
        val e = newEngine()
        repeat(3) {
            e.items.add(Item(e.playerX, e.playerY, 4f, Kind.ROCK, 1f))
            e.update(0.016f)
        }
        assertEquals(Phase.OVER, e.phase)
    }

    @Test
    fun missedCoinResetsCombo() {
        val e = newEngine()
        e.combo = 3
        e.items.add(Item(5f, e.height + 10f, 3f, Kind.COIN, 1f))
        e.update(0.016f)
        assertEquals(0, e.combo)
    }

    @Test
    fun playerStaysInsideTheScreen() {
        val e = newEngine()
        e.movePlayer(-50f)
        assertEquals(e.playerR, e.playerX, 0.001f)
        e.movePlayer(500f)
        assertEquals(e.width - e.playerR, e.playerX, 0.001f)
    }

    @Test
    fun nothingMovesBeforeStart() {
        val e = GameEngine(height = 200f, rnd = Random(1))
        e.update(1f)
        assertEquals(0f, e.elapsed, 0f)
        assertEquals(Phase.READY, e.phase)
    }

    @Test
    fun shieldAbsorbsOneRockWithoutLosingLife() {
        val e = newEngine()
        e.items.add(Item(e.playerX, e.playerY, 3.5f, Kind.SHIELD, 1f))
        e.update(0.016f)
        e.items.add(Item(e.playerX, e.playerY, 4f, Kind.ROCK, 1f))
        e.update(0.016f)
        assertEquals(3, e.lives)
    }

    @Test
    fun shieldIsUsedUpAfterOneHit() {
        val e = newEngine()
        e.items.add(Item(e.playerX, e.playerY, 3.5f, Kind.SHIELD, 1f))
        e.update(0.016f)
        e.items.add(Item(e.playerX, e.playerY, 4f, Kind.ROCK, 1f))
        e.update(0.016f)
        e.items.add(Item(e.playerX, e.playerY, 4f, Kind.ROCK, 1f))
        e.update(0.016f)
        assertEquals(2, e.lives)
    }

    @Test
    fun slowTimeHalvesFallSpeed() {
        val normal = newEngine()
        normal.items.add(Item(5f, 0f, 3f, Kind.COIN, 1f))
        normal.update(0.1f)
        val normalY = normal.items[0].y

        val slow = newEngine()
        slow.items.add(Item(slow.playerX, slow.playerY, 3.5f, Kind.SLOW, 1f))
        slow.update(0.016f)
        slow.items.clear()
        slow.items.add(Item(5f, 0f, 3f, Kind.COIN, 1f))
        slow.update(0.1f)
        val slowY = slow.items[0].y

        assertEquals(normalY / 2f, slowY, 0.01f)
    }

    @Test
    fun zigzagRockSwaysSideways() {
        val e = newEngine()
        val rock = Item(50f, 0f, 4f, Kind.ZIGZAG, 0f)
        e.items.add(rock)
        repeat(10) { e.update(0.05f) }
        assertEquals(true, kotlin.math.abs(rock.x - rock.baseX) > 1f)
    }

    @Test
    fun particlesAreCapped() {
        val e = newEngine()
        repeat(100) { e.burst(50f, 50f, FxKind.GOLD, 10) }
        assertEquals(GameEngine.MAX_PARTICLES, e.particles.size)
    }

    @Test
    fun particlesExpire() {
        // An engine that was never started spawns nothing, so only the sparks are counted.
        val e = GameEngine(height = 200f, rnd = Random(1))
        e.burst(50f, 50f, FxKind.RED, 10)
        repeat(100) { e.update(0.05f) }
        assertEquals(0, e.particles.size)
    }

    @Test
    fun hitStartsShake() {
        val e = newEngine()
        e.items.add(Item(e.playerX, e.playerY, 4f, Kind.ROCK, 1f))
        e.update(0.016f)
        assertEquals(true, e.shake > 0f)
    }

    @Test
    fun doublePointsDoublesCoinScore() {
        val e = newEngine()
        e.items.add(Item(e.playerX, e.playerY, 3.5f, Kind.DOUBLE, 1f))
        e.update(0.016f)
        e.items.add(Item(e.playerX, e.playerY, 3f, Kind.COIN, 1f))
        e.update(0.016f)
        assertEquals(20, e.score)
    }

    @Test
    fun magnetPullsNearbyCoins() {
        val e = newEngine()
        e.items.add(Item(e.playerX, e.playerY, 3.5f, Kind.MAGNET, 1f))
        e.update(0.016f)
        val coin = Item(e.playerX + 20f, e.playerY - 10f, 3f, Kind.COIN, 1f)
        e.items.add(coin)
        val before = coin.x
        e.update(0.1f)
        assertEquals(true, coin.x < before)
    }

    @Test
    fun magnetIgnoresFarCoins() {
        val e = newEngine()
        e.items.add(Item(e.playerX, e.playerY, 3.5f, Kind.MAGNET, 1f))
        e.update(0.016f)
        val coin = Item(e.playerX + 60f, e.playerY - 10f, 3f, Kind.COIN, 1f)
        e.items.add(coin)
        val before = coin.x
        e.update(0.1f)
        assertEquals(before, coin.x, 0.001f)
    }

    @Test
    fun stageChangesEveryLevelAndWraps() {
        val e = newEngine()
        assertEquals("Neon City", e.stage.name)
        e.elapsed = 15f
        assertEquals("Toxic Sea", e.stage.name)
        e.elapsed = 15f * STAGES.size
        assertEquals("Neon City", e.stage.name)
    }

    @Test
    fun runStatsCountCoinsAndCombo() {
        val e = newEngine()
        e.items.add(Item(e.playerX, e.playerY, 3f, Kind.COIN, 1f))
        e.update(0.016f)
        e.items.add(Item(e.playerX, e.playerY, 3f, Kind.COIN, 1f))
        e.update(0.016f)
        assertEquals(2, e.stats.coins)
        assertEquals(2, e.stats.bestCombo)
    }

    @Test
    fun trailKeepsOnlyRecentPoints() {
        val e = newEngine()
        repeat(30) { e.update(0.016f) }
        assertEquals(GameEngine.TRAIL_LENGTH, e.trailCount)
    }

    @Test
    fun exploderBreaksIntoShardsAtTheLine() {
        val e = newEngine()
        e.items.add(Item(50f, e.height * 0.56f, 4.5f, Kind.EXPLODER, 1f))
        e.update(0.016f)
        assertEquals(0, e.items.count { it.kind == Kind.EXPLODER })
        assertEquals(GameEngine.SHARDS, e.items.count { it.kind == Kind.ROCK && it.r < 3f })
        assertEquals(1, e.stats.explosions)
    }

    @Test
    fun chaserMovesTowardThePlayer() {
        val e = newEngine()
        val chaser = Item(e.playerX - 40f, 10f, 4f, Kind.CHASER, 1f)
        e.items.add(chaser)
        val before = chaser.x
        e.update(0.05f)
        assertTrue(chaser.x > before)
    }

    @Test
    fun dodgingAChaserCountsForOutrun() {
        val e = newEngine()
        e.items.add(Item(5f, e.height + 10f, 4f, Kind.CHASER, 1f))
        e.update(0.016f)
        assertEquals(1, e.stats.chaserDodges)
    }

    @Test
    fun diverSpeedsUpWhenLinedUp() {
        val e = newEngine()
        val diver = Item(e.playerX, e.playerY - 30f, 4f, Kind.DIVER, 1f)
        e.items.add(diver)
        val before = diver.y
        e.update(0.05f)
        assertEquals(45f * GameEngine.DIVE_MULTIPLIER * 0.05f, diver.y - before, 0.01f)
    }

    @Test
    fun bouncerBouncesOffTheWall() {
        val e = newEngine()
        val bouncer = Item(e.width - 4.5f, 10f, 4.5f, Kind.BOUNCER, 1f)
        bouncer.vx = 20f
        e.items.add(bouncer)
        e.update(0.05f)
        assertTrue(bouncer.vx < 0f)
        assertEquals(e.width - 4.5f, bouncer.x, 0.001f)
    }

    @Test
    fun companionCollectsNearbyCoins() {
        val e = newEngine()
        e.items.add(Item(e.buddy.x, e.playerY - GameEngine.COMPANION_OFFSET, 3f, Kind.COIN, 1f))
        e.update(0.016f)
        assertEquals(1, e.stats.coins)
        assertEquals(10, e.score)
    }

    @Test
    fun companionAbsorbsOneHitThenRecharges() {
        val e = newEngine()
        e.buddy.ready = true
        e.buddy.rechargeLeft = 0f
        e.items.add(Item(e.playerX, e.playerY, 4f, Kind.ROCK, 1f))
        e.update(0.016f)
        assertEquals(3, e.lives)
        assertEquals(false, e.buddy.ready)

        e.items.add(Item(e.playerX, e.playerY, 4f, Kind.ROCK, 1f))
        e.update(0.016f)
        assertEquals(2, e.lives)

        e.buddy.rechargeLeft = 0.1f
        e.update(0.05f)
        e.update(0.05f)
        assertEquals(true, e.buddy.ready)
    }

    @Test
    fun villageIsTheVillageStage() {
        assertEquals("Village", STAGES[VILLAGE_INDEX].name)
    }

    @Test
    fun coinQueuesCoinSound() {
        val e = newEngine()
        e.items.add(Item(e.playerX, e.playerY, 3f, Kind.COIN, 1f))
        e.update(0.016f)
        assertTrue(e.sounds.contains(Sfx.COIN))
    }

    @Test
    fun losingTheLastLifeQueuesHitAndGameOver() {
        val e = newEngine()
        e.lives = 1
        e.items.add(Item(e.playerX, e.playerY, 4f, Kind.ROCK, 1f))
        e.update(0.016f)
        assertTrue(e.sounds.contains(Sfx.HIT))
        assertTrue(e.sounds.contains(Sfx.GAMEOVER))
    }
}
