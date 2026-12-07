package org.novyra.neonrush

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private val Cyan = Color(0xFF29B6F6)
private val Gold = Color(0xFFFFD54F)
private val Red = Color(0xFFFF5252)
private val Orange = Color(0xFFFF9800)
private val Green = Color(0xFF69F0AE)
private val Violet = Color(0xFFB388FF)
private val Pink = Color(0xFFFF4081)
private val Yellow = Color(0xFFFFEA00)

/** Fixed random star layout, built once. Only the scroll and twinkle change per frame. */
private class StarField(count: Int) {
    val x = FloatArray(count)
    val y = FloatArray(count)
    val size = FloatArray(count)
    val speed = FloatArray(count)
    val twinkle = FloatArray(count)

    init {
        val r = Random(7)
        for (i in 0 until count) {
            x[i] = r.nextFloat()
            y[i] = r.nextFloat()
            size[i] = 0.25f + r.nextFloat() * 0.6f
            speed[i] = 4f + r.nextFloat() * 12f
            twinkle[i] = r.nextFloat() * 6.28f
        }
    }
}

/**
 * Adaptive quality. If the game runs below about 40 frames per second, it switches to a
 * lighter look for the rest of the session: no halos, no background passers-by, half the stars.
 */
private object Quality {
    const val LOW_QUALITY_MS = 25f
    const val PAUSE_MS = 100f
    var low = false
    var frameMs = 16f
}

/** Lines the villagers say. English only. */
private val VillageLines = listOf(
    "Good morning!",
    "Watch out for red!",
    "Nice dodge!",
    "Gold is lucky today",
    "Keep rolling, little ball",
    "Welcome to the village!",
    "Stay nimble!"
)

/** Measures each villager line once and reuses the layout. */
private class VillageText(private val measurer: TextMeasurer) {
    private val cache = arrayOfNulls<TextLayoutResult>(VillageLines.size)

    fun layout(i: Int): TextLayoutResult {
        cache[i]?.let { return it }
        val made = measurer.measure(
            text = VillageLines[i],
            style = TextStyle(fontSize = 11.sp, color = Color(0xFF1B1B1B))
        )
        cache[i] = made
        return made
    }
}

/** House layout as fractions of the screen. */
private const val GROUND = 0.7f
private val HouseX = floatArrayOf(0.06f, 0.32f, 0.58f, 0.82f)
private val HouseW = floatArrayOf(0.17f, 0.13f, 0.17f, 0.14f)
private val HouseH = floatArrayOf(0.13f, 0.10f, 0.15f, 0.11f)
private val TreeX = floatArrayOf(0.46f, 0.76f, 0.95f)

/** Roof paths are built once per screen size, not every frame. */
private object Scenery {
    private var w = -1f
    private var h = -1f
    val roofs = Array(4) { Path() }

    fun update(width: Float, height: Float) {
        if (width == w && height == h) return
        w = width
        h = height
        val ground = height * GROUND
        for (i in 0 until 4) {
            val x0 = HouseX[i] * width - 4f
            val x1 = (HouseX[i] + HouseW[i]) * width + 4f
            val top = ground - HouseH[i] * height
            val peak = top - HouseH[i] * height * 0.6f
            roofs[i].reset()
            roofs[i].moveTo(x0, top)
            roofs[i].lineTo((x0 + x1) / 2f, peak)
            roofs[i].lineTo(x1, top)
            roofs[i].close()
        }
    }
}

/** Background passers-by. Pure decoration: they never affect the game. */
private class Crowd(count: Int) {
    val lane = FloatArray(count)
    val depth = FloatArray(count)
    val speed = FloatArray(count)
    val dir = FloatArray(count)

    init {
        val r = Random(11)
        for (i in 0 until count) {
            lane[i] = r.nextFloat()
            depth[i] = r.nextFloat()
            speed[i] = 0.02f + r.nextFloat() * 0.03f
            dir[i] = if (r.nextBoolean()) 1f else -1f
        }
    }
}

/**
 * Ring strokes for the current screen scale. Rebuilt only when the scale changes,
 * instead of allocating a new Stroke for every ring every frame.
 */
private object Strokes {
    private var scale = -1f
    var ring: Stroke = Stroke(1f)
    var ringSmall: Stroke = Stroke(1f)
    var player: Stroke = Stroke(1f)
    var magnet: Stroke = Stroke(1f)
    var chaser: Stroke = Stroke(1f)
    var diver: Stroke = Stroke(1f)

    fun update(s: Float) {
        if (s == scale) return
        scale = s
        ring = Stroke(width = 3.5f * s * 0.22f)
        ringSmall = Stroke(width = 3.5f * s * 0.7f * 0.22f)
        player = Stroke(width = 5f * s * 0.22f)
        magnet = Stroke(width = 3.5f * s * 0.45f)
        chaser = Stroke(width = 4.5f * s * 0.15f)
        diver = Stroke(width = 4f * s * 0.2f)
    }
}

/** Caches the background brush and rebuilds it only when the stage changes. */
private class BackgroundCache {
    var index = -1
    var brush: Brush = Brush.verticalGradient(listOf(Color.Black, Color.Black))
}

@Composable
fun GameScreen(store: ScoreStore, sound: SoundPlayer) {
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    // Changes every frame; only the canvas draw reads it, so it never recomposes the screen.
    var tick by remember { mutableLongStateOf(0L) }
    // Changes only when the phase changes, so menus and HUD are not rebuilt every frame.
    var phaseUi by remember { mutableStateOf(Phase.READY) }
    var best by remember { mutableIntStateOf(store.best()) }
    var newlyUnlocked by remember { mutableStateOf<List<Achievement>>(emptyList()) }
    var hudUi by remember { mutableStateOf(HudState()) }
    var lastRun by remember { mutableStateOf(RunStats()) }
    var showSettings by remember { mutableStateOf(false) }

    val engine: GameEngine? = remember(viewSize) {
        if (viewSize.width > 0 && viewSize.height > 0) {
            GameEngine(height = 100f * viewSize.height / viewSize.width)
        } else null
    }

    val stars = remember { StarField(70) }
    val bg = remember { BackgroundCache() }
    val crowd = remember { Crowd(12) }
    val measurer = rememberTextMeasurer()
    val village = remember(measurer) { VillageText(measurer) }

    // The game loop: one step per screen frame.
    LaunchedEffect(engine) {
        val g = engine ?: return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val before = g.phase
                    val frameMs = (now - last) / 1_000_000f
                    // Gaps this long are pauses (a call, switching apps), not slow frames.
                    if (before == Phase.PLAYING && frameMs < Quality.PAUSE_MS) {
                        Quality.frameMs = Quality.frameMs * 0.95f + frameMs * 0.05f
                        if (Quality.frameMs > Quality.LOW_QUALITY_MS) Quality.low = true
                    }
                    g.update((now - last) / 1_000_000_000f)
                    for (sfx in g.sounds) sound.play(sfx)
                    g.sounds.clear()
                    if (before == Phase.PLAYING && g.phase == Phase.OVER) {
                        store.submit(g.score)
                        newlyUnlocked = store.finishRun(g.stats)
                        sound.stopMusic()
                        if (newlyUnlocked.isNotEmpty()) sound.play(Sfx.ACHIEVEMENT)
                        lastRun = g.stats
                        best = store.best()
                    }
                }
                last = now
                if (g.phase != phaseUi) phaseUi = g.phase
                if (g.phase == Phase.PLAYING) {
                    val snap = HudState.of(g)
                    if (snap != hudUi) hudUi = snap
                }
                tick = now
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0B1026))
            .onSizeChanged { viewSize = it }
    ) {
        val e = engine

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(e) {
                    if (e == null) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        // While settings are open, the game behind must not start or move.
                        if (showSettings) return@awaitEachGesture
                        if (e.phase != Phase.PLAYING) {
                            newlyUnlocked = emptyList()
                            e.start()
                            sound.playMusic()
                        }
                        e.movePlayer(down.position.x / size.width * e.width)
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { c ->
                                e.movePlayer(c.position.x / size.width * e.width)
                                c.consume()
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
        ) {
            val frame = tick // reading this redraws the canvas each frame (no recomposition)
            if (e == null || frame < 0L) return@Canvas
            val s = size.width / e.width

            // Rebuild the background brush only when the stage changes.
            if (bg.index != e.stageIndex) {
                bg.brush = Brush.verticalGradient(listOf(Color(e.stage.top), Color(e.stage.bottom)))
                bg.index = e.stageIndex
            }

            // Screen shake on hit: a small random offset that fades out.
            val jitter = e.shake
            val jx = if (jitter > 0f) (Random.nextFloat() - 0.5f) * jitter * 6f * s else 0f
            val jy = if (jitter > 0f) (Random.nextFloat() - 0.5f) * jitter * 6f * s else 0f

            if (jx != 0f || jy != 0f) {
                translate(jx, jy) { drawWorld(e, stars, crowd, village, bg.brush, s) }
            } else {
                drawWorld(e, stars, crowd, village, bg.brush, s)
            }

            if (e.hitFlash > 0f) drawRect(Red.copy(alpha = e.hitFlash * 0.5f))
        }

        if (e != null && phaseUi == Phase.PLAYING) {
            Hud(hudUi)
        }

        if (e != null && phaseUi != Phase.PLAYING) {
            Overlay(
                e, best, phaseUi, newlyUnlocked, lastRun, store,
                onOpenSettings = { showSettings = true },
                reloadKey = showSettings
            )
        }

        if (showSettings) {
            SettingsScreen(
                store = store,
                sound = sound,
                onClose = { showSettings = false },
                onReset = { best = store.best() }
            )
        }
    }
}

/** Draws everything in the playfield. Shake, if any, is applied by the caller. */
private fun DrawScope.drawWorld(
    e: GameEngine,
    stars: StarField,
    crowd: Crowd,
    village: VillageText,
    background: Brush,
    s: Float
) {
    Strokes.update(s)
    drawRect(background)
    drawStars(e, stars, s)
    if (e.stageIndex == VILLAGE_INDEX) drawVillage(e)
    drawGrid(e)
    if (!Quality.low) drawCrowd(e, crowd, village, s)

    for (item in e.items) drawItem(item, s)

    drawPlayer(e, s)

    for (p in e.particles) {
        val f = p.life / p.maxLife
        drawCircle(fxColor(p.kind).copy(alpha = f), s * (0.25f + 0.5f * f), Offset(p.x * s, p.y * s))
    }
}

private fun fxColor(kind: FxKind): Color = when (kind) {
    FxKind.GOLD -> Gold
    FxKind.RED -> Red
    FxKind.GREEN -> Green
    FxKind.VIOLET -> Violet
    FxKind.ORANGE -> Orange
    FxKind.PINK -> Pink
    FxKind.YELLOW -> Yellow
}

/** Soft neon halo: two faint rings around a point. */
private fun DrawScope.glow(color: Color, radius: Float, c: Offset) {
    if (Quality.low) return
    drawCircle(color.copy(alpha = 0.08f), radius * 2.4f, c)
    drawCircle(color.copy(alpha = 0.16f), radius * 1.6f, c)
}

/** One-ring halo for many small items: half the draw calls of [glow]. */
private fun DrawScope.glowSoft(color: Color, radius: Float, c: Offset) {
    if (Quality.low) return
    drawCircle(color.copy(alpha = 0.12f), radius * 2f, c)
}

/** Perspective grid along the bottom, scrolling toward the player. Tinted by the stage. */
private fun DrawScope.drawGrid(e: GameEngine) {
    val w = size.width
    val h = size.height
    val accent = Color(e.stage.accent)
    val shift = (e.elapsed * 0.5f) % 1f
    for (i in 0 until 8) {
        val t = (i + shift) / 8f
        val y = h * (0.62f + 0.38f * t * t)
        drawLine(accent.copy(alpha = 0.04f + 0.12f * t), Offset(0f, y), Offset(w, y), strokeWidth = 1.5f)
    }
}

/** Villagers walk behind the playfield. In the village stage each one sometimes says a line. */
private fun DrawScope.drawCrowd(e: GameEngine, crowd: Crowd, village: VillageText, s: Float) {
    val accent = Color(e.stage.accent)
    val inVillage = e.stageIndex == VILLAGE_INDEX
    for (i in crowd.lane.indices) {
        val raw = crowd.lane[i] + e.elapsed * crowd.speed[i] * crowd.dir[i]
        val x = (raw - floor(raw)) * size.width
        val d = crowd.depth[i]
        val sc = (0.6f + 0.6f * d) * s * 2.5f
        val baseY = size.height * (0.66f + 0.3f * d)
        val color = accent.copy(alpha = 0.10f + 0.12f * d)
        drawCircle(color, sc * 0.9f, Offset(x, baseY - sc * 7f))
        drawLine(color, Offset(x, baseY - sc * 5.5f), Offset(x, baseY), strokeWidth = sc * 1.2f)
        if (inVillage) {
            val line = villagerLine(e.elapsed, i)
            if (line >= 0) drawBubble(village.layout(line), Offset(x, baseY - sc * 9f))
        }
    }
}

/**
 * Which line villager i is saying right now, or -1 for silence.
 * Each villager talks for [BUBBLE_SECONDS] in every cycle, with its own timing.
 */
private fun villagerLine(elapsed: Float, i: Int): Int {
    val period = 7f + (i % 4)
    val t = elapsed + i * 1.7f
    val cycle = (t / period).toInt()
    val inCycle = t - cycle * period
    return if (inCycle < BUBBLE_SECONDS) cycle % VillageLines.size else -1
}

private const val BUBBLE_SECONDS = 2.5f

/** A speech bubble whose bottom edge sits at [above]. */
private fun DrawScope.drawBubble(text: TextLayoutResult, above: Offset) {
    val w = text.size.width + 12f
    val h = text.size.height + 8f
    val left = above.x - w / 2f
    val top = above.y - h
    drawRoundRect(
        Color.White.copy(alpha = 0.9f),
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(8f, 8f)
    )
    drawText(text, topLeft = Offset(left + 6f, top + 4f))
}

/** Village scenery: ground, houses with roofs and windows, and trees. */
private fun DrawScope.drawVillage(e: GameEngine) {
    val w = size.width
    val h = size.height
    Scenery.update(w, h)
    val ground = h * GROUND
    drawRect(Color(0xFF2E2116), topLeft = Offset(0f, ground), size = Size(w, h - ground))
    for (i in 0 until 4) {
        val x0 = HouseX[i] * w
        val x1 = (HouseX[i] + HouseW[i]) * w
        val top = ground - HouseH[i] * h
        drawRect(Color(0xFF5D4037).copy(alpha = 0.85f), topLeft = Offset(x0, top), size = Size(x1 - x0, ground - top))
        drawPath(Scenery.roofs[i], Color(0xFF8D3B2B).copy(alpha = 0.9f))
        drawRect(
            Color(0xFFFFE082).copy(alpha = 0.6f),
            topLeft = Offset(x0 + (x1 - x0) * 0.4f, top + (ground - top) * 0.3f),
            size = Size((x1 - x0) * 0.2f, (ground - top) * 0.25f)
        )
    }
    for (i in 0 until 3) {
        val tx = TreeX[i] * w
        val th = h * 0.16f
        drawRect(Color(0xFF3E2723), topLeft = Offset(tx - w * 0.006f, ground - th * 0.5f), size = Size(w * 0.012f, th * 0.5f))
        drawCircle(Color(0xFF2E7D32).copy(alpha = 0.9f), th * 0.35f, Offset(tx, ground - th * 0.6f))
    }
}

private fun DrawScope.drawStars(e: GameEngine, stars: StarField, s: Float) {
    val step = if (Quality.low) 2 else 1
    for (i in stars.x.indices step step) {
        val y = (stars.y[i] * e.height + e.elapsed * stars.speed[i]) % e.height
        val alpha = 0.3f + 0.25f * sin(e.elapsed * 2f + stars.twinkle[i])
        drawCircle(Color.White.copy(alpha = alpha), stars.size[i] * s, Offset(stars.x[i] * e.width * s, y * s))
    }
}

private fun DrawScope.drawItem(item: Item, s: Float) {
    val c = Offset(item.x * s, item.y * s)
    val r = item.r * s
    when (item.kind) {
        Kind.COIN -> {
            // Spinning coin: width changes with the flip.
            glowSoft(Gold, r, c)
            val rw = max(r * abs(cos(item.age * 5f)), r * 0.12f)
            drawOval(Gold, topLeft = Offset(c.x - rw, c.y - r), size = Size(rw * 2f, r * 2f))
            drawOval(
                Color(0xFFFFF9C4),
                topLeft = Offset(c.x - rw * 0.4f, c.y - r * 0.7f),
                size = Size(rw * 0.8f, r * 0.5f)
            )
        }
        Kind.ROCK -> drawRock(c, r, Red, Color(0xFF7F1D1D))
        Kind.ZIGZAG -> drawRock(c, r, Orange, Color(0xFF4E2A00))
        Kind.SHIELD -> {
            glowSoft(Green, r, c)
            drawCircle(Color(0xFF1B5E20), r, c)
            drawCircle(Green, r * 0.7f, c)
            spinningRing(c, r, Green, item.age * 240f, Strokes.ring)
            drawCircle(Color.White, r * 0.3f, c)
        }
        Kind.SLOW -> {
            glowSoft(Violet, r, c)
            drawCircle(Color(0xFF311B92), r, c)
            drawCircle(Violet, r * 0.7f, c)
            spinningRing(c, r, Violet, -item.age * 180f, Strokes.ring)
            drawCircle(Color.White, r * 0.3f, c)
        }
        Kind.MAGNET -> {
            // Horseshoe magnet that sways a little.
            glowSoft(Pink, r, c)
            drawArc(
                color = Pink,
                startAngle = 180f + sin(item.age * 3f) * 15f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(c.x - r * 0.9f, c.y - r * 0.9f),
                size = Size(r * 1.8f, r * 1.8f),
                style = Strokes.magnet
            )
            drawCircle(Color.White, r * 0.25f, Offset(c.x, c.y + r * 0.35f))
        }
        Kind.EXPLODER -> {
            // Bomb rock: its fuse spark flickers, then it breaks apart at the explosion line.
            glowSoft(Orange, r, c)
            drawCircle(Color(0xFF3E2723), r, c)
            drawCircle(Red, r * 0.6f, c)
            drawCircle(
                Gold.copy(alpha = 0.5f + 0.5f * sin(item.age * 20f)),
                r * 0.3f,
                Offset(c.x, c.y - r)
            )
        }
        Kind.CHASER -> {
            // Hunter rock: a pulsing ring shows it is following the ball.
            val hunter = Color(0xFFE040FB)
            glowSoft(hunter, r, c)
            drawCircle(Color(0xFF4A148C), r, c)
            drawCircle(hunter, r * 0.75f, c)
            drawCircle(hunter.copy(alpha = 0.4f + 0.3f * sin(item.age * 8f)), r * 1.3f, c, style = Strokes.chaser)
        }
        Kind.BOUNCER -> {
            // Bouncing rock: silver, with a short motion streak behind it.
            val silver = Color(0xFFE0E0E0)
            glowSoft(silver, r, c)
            drawCircle(Color(0xFF424242), r, c)
            drawCircle(silver, r * 0.8f, Offset(c.x - r * 0.1f, c.y - r * 0.1f))
            val streak = if (item.vx > 0f) -r * 1.6f else r * 1.6f
            drawCircle(silver.copy(alpha = 0.25f), r * 0.5f, Offset(c.x + streak, c.y))
        }
        Kind.DIVER -> {
            // Diver: crimson, with a ring that flares when it is about to rush.
            val crimson = Color(0xFFFF1744)
            glowSoft(crimson, r, c)
            drawCircle(Color(0xFF4A0010), r, c)
            drawCircle(crimson, r * 0.75f, c)
            drawCircle(crimson.copy(alpha = 0.5f + 0.5f * sin(item.age * 12f)), r * 1.4f, c, style = Strokes.diver)
        }
        Kind.DOUBLE -> {
            // Two rings turning in opposite directions.
            glowSoft(Yellow, r, c)
            drawCircle(Color(0xFF7A6A00), r, c)
            drawCircle(Yellow, r * 0.7f, c)
            spinningRing(c, r, Yellow, item.age * 200f, Strokes.ring)
            spinningRing(c, r * 0.7f, Color.White, -item.age * 260f, Strokes.ringSmall)
        }
    }
}

private fun DrawScope.drawRock(c: Offset, r: Float, lit: Color, crater: Color) {
    glowSoft(lit, r, c)
    drawCircle(lit.copy(alpha = 0.55f), r, c)
    drawCircle(lit, r * 0.85f, Offset(c.x - r * 0.12f, c.y - r * 0.12f))
    drawCircle(crater, r * 0.3f, Offset(c.x + r * 0.25f, c.y + r * 0.2f))
    drawCircle(crater, r * 0.18f, Offset(c.x - r * 0.35f, c.y + r * 0.3f))
}

private fun DrawScope.spinningRing(c: Offset, r: Float, color: Color, startDeg: Float, stroke: Stroke) {
    drawArc(
        color = color,
        startAngle = startDeg,
        sweepAngle = 120f,
        useCenter = false,
        topLeft = Offset(c.x - r * 1.25f, c.y - r * 1.25f),
        size = Size(r * 2.5f, r * 2.5f),
        style = stroke
    )
}

private fun DrawScope.drawPlayer(e: GameEngine, s: Float) {
    val pc = Offset(e.playerX * s, e.playerY * s)
    val r = e.playerR * s

    // Magnet range, shown as a faint circle while the magnet is on.
    if (e.magnetLeft > 0f) {
        drawCircle(Pink.copy(alpha = 0.07f), GameEngine.MAGNET_RANGE * s, pc)
    }

    // Motion trail: older points are smaller and fainter.
    val n = e.trailCount
    for (i in 0 until n) {
        val f = (i + 1f) / n
        drawCircle(Cyan.copy(alpha = 0.3f * f), r * (0.35f + 0.65f * f), Offset(e.trailX(i) * s, pc.y))
    }

    glow(if (e.doubleLeft > 0f) Yellow else Cyan, r, pc)
    drawCircle(if (e.hitFlash > 0f) Color(0xFFFF8A80) else Cyan, r, pc)
    drawCircle(Color.White.copy(alpha = 0.85f), r * 0.35f, pc)

    if (e.shieldLeft > 0f) {
        spinningRing(pc, r, Green, e.elapsed * 300f, Strokes.player)
        spinningRing(pc, r, Green, e.elapsed * 300f + 180f, Strokes.player)
    }

    // Companion orb: bright when it can absorb a hit, dim while recharging.
    val cc = Offset(e.buddy.x * s, e.buddy.y * s)
    val cr = 2.2f * s
    val companionColor = if (e.buddy.ready) Color(0xFFB2EBF2) else Color(0xFF455A64)
    drawCircle(companionColor.copy(alpha = 0.18f), cr * 2.2f, cc)
    drawCircle(companionColor, cr, cc)
}

/** Everything the HUD shows. Compared each frame, so the HUD only recomposes when a value changes. */
private data class HudState(
    val score: Int = 0,
    val combo: Int = 0,
    val lives: Int = 3,
    val level: Int = 1,
    val stageName: String = "",
    val stageAccent: Long = 0xFF29B6F6,
    val shieldSec: Int = 0,
    val slowSec: Int = 0,
    val magnetSec: Int = 0,
    val doubleSec: Int = 0
) {
    companion object {
        fun of(e: GameEngine) = HudState(
            score = e.score,
            combo = e.combo,
            lives = e.lives,
            level = e.level,
            stageName = e.stage.name,
            stageAccent = e.stage.accent,
            shieldSec = ceil(e.shieldLeft).toInt(),
            slowSec = ceil(e.slowLeft).toInt(),
            magnetSec = ceil(e.magnetLeft).toInt(),
            doubleSec = ceil(e.doubleLeft).toInt()
        )
    }
}

@Composable
private fun Hud(h: HudState) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 36.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text("SCORE", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
            Text("${h.score}", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            if (h.combo >= 2) {
                Text("x${min(h.combo, 5)} combo", color = Gold, fontSize = 14.sp)
            }
            if (h.shieldSec > 0) Text("SHIELD ${h.shieldSec}s", color = Green, fontSize = 14.sp)
            if (h.slowSec > 0) Text("SLOW ${h.slowSec}s", color = Violet, fontSize = 14.sp)
            if (h.magnetSec > 0) Text("MAGNET ${h.magnetSec}s", color = Pink, fontSize = 14.sp)
            if (h.doubleSec > 0) Text("x2 POINTS ${h.doubleSec}s", color = Yellow, fontSize = 14.sp)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("LEVEL ${h.level}", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
            Text(h.stageName.uppercase(), color = Color(h.stageAccent), fontSize = 12.sp)
            Text("♥".repeat(h.lives.coerceAtLeast(0)), color = Red, fontSize = 24.sp)
        }
    }
}

@Composable
private fun Overlay(
    e: GameEngine,
    best: Int,
    phase: Phase,
    newly: List<Achievement>,
    lastRun: RunStats,
    store: ScoreStore,
    onOpenSettings: () -> Unit,
    @Suppress("UNUSED_PARAMETER") reloadKey: Boolean
) {
    val unlocked = store.unlockedIds()
    val next = Achievement.values().firstOrNull { it.id !in unlocked }
    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            if (phase == Phase.READY) "NEON RUSH" else "GAME OVER",
            style = TextStyle(
                color = Color.White,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                shadow = Shadow(color = Cyan, blurRadius = 28f)
            )
        )
        if (phase == Phase.OVER) {
            Text("Score ${e.score}", color = Gold, fontSize = 24.sp)
        }
        Text("Best $best", color = Color.White.copy(alpha = 0.7f), fontSize = 18.sp)
        if (newly.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                "Unlocked: " + newly.joinToString { it.title },
                color = Gold, fontSize = 16.sp, textAlign = TextAlign.Center
            )
        }
        if (next != null) {
            Spacer(Modifier.height(10.dp))
            val progress = next.progress(lastRun, store.totals())
            Text(
                "Next goal: ${next.title} $progress/${next.target}",
                color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp
            )
            Text(next.hint, color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp)
        }
        Text(
            "Goals ${unlocked.size}/${Achievement.values().size}",
            color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp
        )
        Spacer(Modifier.height(24.dp))
        Text("Tap to play", color = Cyan, fontSize = 18.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text("Drag to move", color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp, textAlign = TextAlign.Center)
        Text("Collect gold, dodge red", color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text("Green shield blocks one hit", color = Green.copy(alpha = 0.8f), fontSize = 14.sp, textAlign = TextAlign.Center)
        Text("Violet slows time", color = Violet.copy(alpha = 0.8f), fontSize = 14.sp, textAlign = TextAlign.Center)
        Text("Pink magnet pulls gold", color = Pink.copy(alpha = 0.8f), fontSize = 14.sp, textAlign = TextAlign.Center)
        Text("Yellow doubles points", color = Yellow.copy(alpha = 0.8f), fontSize = 14.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Text(
            "Settings",
            color = Color.White,
            fontSize = 16.sp,
            modifier = Modifier
                .clickable { onOpenSettings() }
                .padding(12.dp)
        )
    }
}
