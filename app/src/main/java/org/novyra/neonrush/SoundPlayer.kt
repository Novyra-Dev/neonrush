package org.novyra.neonrush

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool

/**
 * Background music and short sound effects. The phone does not vibrate.
 * The music loops, and pauses while the app is in the background.
 */
class SoundPlayer(context: Context) {
    private val music: MediaPlayer? = MediaPlayer.create(context, R.raw.music)?.apply {
        isLooping = true
        setVolume(MUSIC_VOLUME, MUSIC_VOLUME)
    }

    /** True while a run is in progress, so music only resumes when it should. */
    private var musicWanted = false
    private var musicOn = true
    private var effectsOn = true

    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(MAX_STREAMS)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val ids = HashMap<Sfx, Int>()

    init {
        for (sfx in Sfx.values()) {
            ids[sfx] = pool.load(context, resourceOf(sfx), 1)
        }
    }

    /** Starts the music from the beginning, at the start of a run. */
    fun playMusic() {
        musicWanted = true
        if (!musicOn) return
        music?.let {
            it.seekTo(0)
            it.start()
        }
    }

    /** Turns the music on or off. Turning it on starts it only during a run. */
    fun setMusicEnabled(on: Boolean) {
        musicOn = on
        if (on && musicWanted) music?.start() else music?.pause()
    }

    /** Turns sound effects on or off. */
    fun setEffectsEnabled(on: Boolean) {
        effectsOn = on
    }

    /** Stops the music, for example on game over. */
    fun stopMusic() {
        musicWanted = false
        music?.pause()
    }

    /** Called when the app goes to the background. */
    fun onBackground() {
        music?.pause()
    }

    /** Called when the app comes back. The music resumes only if a run is in progress. */
    fun onForeground() {
        if (musicWanted && musicOn) music?.start()
    }

    fun play(sfx: Sfx) {
        if (!effectsOn) return
        val id = ids[sfx] ?: return
        pool.play(id, EFFECT_VOLUME, EFFECT_VOLUME, 1, 0, 1f)
    }

    fun release() {
        music?.release()
        pool.release()
    }

    private fun resourceOf(sfx: Sfx): Int = when (sfx) {
        Sfx.COIN -> R.raw.sfx_coin
        Sfx.HIT -> R.raw.sfx_hit
        Sfx.SHIELD -> R.raw.sfx_shield
        Sfx.SLOW -> R.raw.sfx_slow
        Sfx.MAGNET -> R.raw.sfx_magnet
        Sfx.DOUBLE -> R.raw.sfx_double
        Sfx.EXPLODE -> R.raw.sfx_explode
        Sfx.ABSORB -> R.raw.sfx_absorb
        Sfx.GAMEOVER -> R.raw.sfx_gameover
        Sfx.ACHIEVEMENT -> R.raw.sfx_achievement
    }

    companion object {
        private const val MUSIC_VOLUME = 0.35f
        private const val EFFECT_VOLUME = 0.8f
        private const val MAX_STREAMS = 8
    }
}
