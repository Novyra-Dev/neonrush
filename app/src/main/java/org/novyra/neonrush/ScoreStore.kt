package org.novyra.neonrush

import android.content.Context

/** Keeps the best score, lifetime totals, and unlocked goals on the phone. */
class ScoreStore(context: Context) {
    private val prefs = context.getSharedPreferences("neonrush", Context.MODE_PRIVATE)

    fun best(): Int = prefs.getInt("best", 0)

    fun submit(score: Int) {
        if (score > best()) prefs.edit().putInt("best", score).apply()
    }

    fun totalCoins(): Int = prefs.getInt("total_coins", 0)

    fun totalDodges(): Int = prefs.getInt("total_dodges", 0)

    fun totalRuns(): Int = prefs.getInt("total_runs", 0)

    fun totals(): Totals = Totals(totalCoins(), totalDodges(), totalRuns())

    fun musicOn(): Boolean = prefs.getBoolean("music_on", true)

    fun setMusicOn(on: Boolean) {
        prefs.edit().putBoolean("music_on", on).apply()
    }

    fun effectsOn(): Boolean = prefs.getBoolean("effects_on", true)

    fun setEffectsOn(on: Boolean) {
        prefs.edit().putBoolean("effects_on", on).apply()
    }

    /** Erases the best score, lifetime totals, and goals. Sound settings are kept. */
    fun resetProgress() {
        prefs.edit()
            .remove("best")
            .remove("total_coins")
            .remove("total_dodges")
            .remove("total_runs")
            .remove("unlocked")
            .apply()
    }

    fun unlockedIds(): Set<String> = prefs.getStringSet("unlocked", null)?.toSet() ?: emptySet()

    /** Adds the run to the lifetime totals and returns the goals this run unlocked. */
    fun finishRun(stats: RunStats): List<Achievement> {
        val totals = Totals(
            coins = totalCoins() + stats.coins,
            dodges = totalDodges() + stats.dodges,
            runs = totalRuns() + 1
        )
        val already = unlockedIds()
        val newly = Achievement.values().filter {
            it.id !in already && it.isUnlocked(stats, totals)
        }
        prefs.edit()
            .putInt("total_coins", totals.coins)
            .putInt("total_dodges", totals.dodges)
            .putInt("total_runs", totals.runs)
            .putStringSet("unlocked", already + newly.map { it.id })
            .apply()
        return newly
    }
}
