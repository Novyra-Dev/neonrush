package org.novyra.neonrush

import kotlin.math.min

/** Counters for one run. Pure data, reset at the start of each run. */
class RunStats {
    var coins = 0
    var bestCombo = 0
    var maxLevel = 1
    var shieldBlocks = 0
    var slowUses = 0
    var magnetUses = 0
    var dodges = 0
    var explosions = 0
    var chaserDodges = 0
    var score = 0

    fun reset() {
        coins = 0
        bestCombo = 0
        maxLevel = 1
        shieldBlocks = 0
        slowUses = 0
        magnetUses = 0
        dodges = 0
        explosions = 0
        chaserDodges = 0
        score = 0
    }
}

/** Lifetime totals, including the run that just ended when a run is finished. */
class Totals(val coins: Int, val dodges: Int, val runs: Int)

/**
 * Goals. Some count inside one run, some add up across runs (see [Totals]).
 */
enum class Achievement(
    val id: String,
    val title: String,
    val hint: String,
    val target: Int,
    private val progressOf: (RunStats, Totals) -> Int
) {
    FIRST_GOLD("first_gold", "First Gold", "Collect a coin", 1, { s, _ -> s.coins }),
    ON_FIRE("on_fire", "On Fire", "Reach a x5 combo", 5, { s, _ -> s.bestCombo }),
    STAGE_RUNNER("stage_runner", "Stage Runner", "Reach level 3", 3, { s, _ -> s.maxLevel }),
    VETERAN("veteran", "Veteran", "Reach level 5", 5, { s, _ -> s.maxLevel }),
    UNBROKEN("unbroken", "Unbroken", "Block a hit with the shield", 1, { s, _ -> s.shieldBlocks }),
    TIME_LORD("time_lord", "Time Lord", "Use slow time", 1, { s, _ -> s.slowUses }),
    MAGNETIC("magnetic", "Magnetic", "Use the magnet", 1, { s, _ -> s.magnetUses }),
    HOARDER("hoarder", "Hoarder", "Collect 100 coins in total", 100, { _, t -> t.coins }),
    UNTOUCHABLE("untouchable", "Untouchable", "Dodge 200 rocks in total", 200, { _, t -> t.dodges }),
    BLAST_ZONE("blast_zone", "Blast Zone", "See 3 rocks explode in one run", 3, { s, _ -> s.explosions }),
    OUTRUN("outrun", "Outrun", "Dodge 5 chasers in one run", 5, { s, _ -> s.chaserDodges }),
    THOUSAND("thousand", "Thousand", "Score 1000 in one run", 1000, { s, _ -> s.score }),
    REGULAR("regular", "Regular", "Play 10 runs in total", 10, { _, t -> t.runs });

    fun progress(stats: RunStats, totals: Totals): Int =
        min(target, progressOf(stats, totals))

    fun isUnlocked(stats: RunStats, totals: Totals): Boolean =
        progress(stats, totals) >= target
}
