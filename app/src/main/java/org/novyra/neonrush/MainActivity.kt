package org.novyra.neonrush

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : ComponentActivity() {
    private lateinit var sound: SoundPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).let { c ->
            c.hide(WindowInsetsCompat.Type.systemBars())
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val store = ScoreStore(applicationContext)
        sound = SoundPlayer(applicationContext)
        sound.setMusicEnabled(store.musicOn())
        sound.setEffectsEnabled(store.effectsOn())
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                GameScreen(store, sound)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        sound.onBackground()
    }

    override fun onResume() {
        super.onResume()
        sound.onForeground()
    }

    override fun onDestroy() {
        sound.release()
        super.onDestroy()
    }
}
