package org.novyra.neonrush

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Settings: music and sound switches, reset of saved progress, and the credits line. */
@Composable
fun SettingsScreen(store: ScoreStore, sound: SoundPlayer, onClose: () -> Unit, onReset: () -> Unit) {
    var music by remember { mutableStateOf(store.musicOn()) }
    var effects by remember { mutableStateOf(store.effectsOn()) }
    var confirmReset by remember { mutableStateOf(false) }
    var resetDone by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull() ?: ""
    }

    // The system back button closes settings instead of leaving the game.
    BackHandler(onBack = onClose)

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0B1026))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("SETTINGS", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(24.dp))

        SettingRow("Music", music) {
            music = it
            store.setMusicOn(it)
            sound.setMusicEnabled(it)
        }
        SettingRow("Sound effects", effects) {
            effects = it
            store.setEffectsOn(it)
            sound.setEffectsEnabled(it)
        }

        Spacer(Modifier.height(24.dp))
        TextButton(onClick = {
            if (confirmReset) {
                store.resetProgress()
                confirmReset = false
                resetDone = true
                onReset()
            } else {
                confirmReset = true
                resetDone = false
            }
        }) {
            Text(
                if (confirmReset) "Tap again to erase progress" else "Reset progress",
                color = Color(0xFFFF5252),
                fontSize = 16.sp
            )
        }
        if (resetDone) {
            Text("Progress erased", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
        }

        Spacer(Modifier.weight(1f))

        TextButton(onClick = onClose) {
            Text("Back", color = Color(0xFF29B6F6), fontSize = 18.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text("From Novyra", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
        Text("Version $version", color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
    }
}

@Composable
private fun SettingRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White, fontSize = 18.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
