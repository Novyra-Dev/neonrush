package org.novyra.neonrush

/** A stage has its own background and accent color. Colors are ARGB longs, so this file stays pure. */
data class Stage(val name: String, val top: Long, val bottom: Long, val accent: Long)

/** The stage changes every level and cycles through this list. */
val STAGES = listOf(
    Stage("Neon City", 0xFF0B1026, 0xFF241046, 0xFF29B6F6),
    Stage("Toxic Sea", 0xFF03221A, 0xFF0B3D2E, 0xFF64FFDA),
    Stage("Magma Ridge", 0xFF2A0A05, 0xFF5C1A0A, 0xFFFF9800),
    Stage("Ice Void", 0xFF061A2E, 0xFF0D3B5C, 0xFF80D8FF),
    Stage("Deep Space", 0xFF050510, 0xFF1A0F2E, 0xFFB388FF),
    Stage("Candy Storm", 0xFF2B0A2E, 0xFF4A1A4F, 0xFFFF80AB),
    Stage("Village", 0xFF1E2F4A, 0xFF4A3A2A, 0xFFFFCC80)
)

/** Index of the village stage in [STAGES]. It is the only stage with houses and speech bubbles. */
const val VILLAGE_INDEX = 6
