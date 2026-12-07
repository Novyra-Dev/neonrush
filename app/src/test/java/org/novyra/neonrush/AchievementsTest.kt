package org.novyra.neonrush

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementsTest {
    private val none = Totals(0, 0, 0)

    @Test
    fun firstGoldUnlocksAfterOneCoin() {
        val s = RunStats().apply { coins = 1 }
        assertTrue(Achievement.FIRST_GOLD.isUnlocked(s, none))
    }

    @Test
    fun hoarderUsesLifetimeCoinTotal() {
        val s = RunStats()
        assertFalse(Achievement.HOARDER.isUnlocked(s, Totals(99, 0, 0)))
        assertTrue(Achievement.HOARDER.isUnlocked(s, Totals(100, 0, 0)))
    }

    @Test
    fun regularUsesRunCount() {
        assertFalse(Achievement.REGULAR.isUnlocked(RunStats(), Totals(0, 0, 9)))
        assertTrue(Achievement.REGULAR.isUnlocked(RunStats(), Totals(0, 0, 10)))
    }

    @Test
    fun thousandNeedsOneRunScore() {
        val s = RunStats().apply { score = 1000 }
        assertTrue(Achievement.THOUSAND.isUnlocked(s, none))
        assertFalse(Achievement.THOUSAND.isUnlocked(RunStats(), none))
    }

    @Test
    fun outrunCountsChasersInOneRun() {
        val s = RunStats().apply { chaserDodges = 5 }
        assertTrue(Achievement.OUTRUN.isUnlocked(s, none))
    }

    @Test
    fun progressIsCappedAtTarget() {
        val s = RunStats().apply { bestCombo = 50 }
        assertEquals(5, Achievement.ON_FIRE.progress(s, none))
    }

    @Test
    fun everyAchievementHasUniqueId() {
        val ids = Achievement.values().map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }
}
