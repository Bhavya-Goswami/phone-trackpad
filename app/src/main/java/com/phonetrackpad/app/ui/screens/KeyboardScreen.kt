package com.phonetrackpad.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.phonetrackpad.app.bluetooth.ConsumerReportBuilder
import com.phonetrackpad.app.bluetooth.HidKeyCodes
import com.phonetrackpad.app.bluetooth.KeyboardReportBuilder
import com.phonetrackpad.app.haptics.AppHaptics
import com.phonetrackpad.app.haptics.HapticPattern
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeyboardScreen(
    haptics: AppHaptics,
    onBack: () -> Unit,
    onKeyboardReport: (ByteArray) -> Unit,
    onConsumerReport: (ByteArray) -> Unit
) {
    val scope = rememberCoroutineScope()

    fun tapKey(vararg keys: Int, modifiers: Int = 0) {
        haptics.play(HapticPattern.CLICK)
        scope.launch {
            onKeyboardReport(KeyboardReportBuilder.build(modifiers, *keys))
            delay(30)
            onKeyboardReport(KeyboardReportBuilder.release())
        }
    }

    fun tapConsumer(bits: Int) {
        haptics.play(HapticPattern.GESTURE)
        scope.launch {
            onConsumerReport(ConsumerReportBuilder.build(bits))
            delay(40)
            onConsumerReport(ConsumerReportBuilder.release())
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text("Keyboard", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Quick keys for the connected host.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        ControlPanel("Media", Modifier.padding(top = 18.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MediaButton("Play", { Icon(Icons.Outlined.Pause, null) }) {
                    tapConsumer(ConsumerReportBuilder.PLAY_PAUSE)
                }
                MediaButton("Prev", { Icon(Icons.Outlined.SkipPrevious, null) }) {
                    tapConsumer(ConsumerReportBuilder.PREV)
                }
                MediaButton("Next", { Icon(Icons.Outlined.SkipNext, null) }) {
                    tapConsumer(ConsumerReportBuilder.NEXT)
                }
                MediaButton("Mute", { Icon(Icons.AutoMirrored.Outlined.VolumeOff, null) }) {
                    tapConsumer(ConsumerReportBuilder.MUTE)
                }
                MediaButton("Vol -", { Icon(Icons.AutoMirrored.Outlined.VolumeUp, null) }) {
                    tapConsumer(ConsumerReportBuilder.VOL_DOWN)
                }
                MediaButton("Vol +", { Icon(Icons.AutoMirrored.Outlined.VolumeUp, null) }) {
                    tapConsumer(ConsumerReportBuilder.VOL_UP)
                }
            }
        }

        ControlPanel("Keys", Modifier.padding(top = 14.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                KeyButton("Esc") { tapKey(HidKeyCodes.ESC) }
                KeyButton("Tab") { tapKey(HidKeyCodes.TAB) }
                KeyButton("Space") { tapKey(HidKeyCodes.SPACE) }
                KeyButton("Enter") { tapKey(HidKeyCodes.ENTER) }
                KeyButton("Back") { tapKey(HidKeyCodes.BACKSPACE) }
                KeyButton("Up") { tapKey(HidKeyCodes.UP) }
                KeyButton("Down") { tapKey(HidKeyCodes.DOWN) }
                KeyButton("Left") { tapKey(HidKeyCodes.LEFT) }
                KeyButton("Right") { tapKey(HidKeyCodes.RIGHT) }
            }
        }
    }
}

@Composable
private fun ControlPanel(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Keyboard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 10.dp))
            }
            content()
        }
    }
}

@Composable
private fun MediaButton(label: String, icon: @Composable () -> Unit, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, shape = RoundedCornerShape(8.dp)) {
        icon()
        Text(label, Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun KeyButton(label: String, onClick: () -> Unit) {
    Button(onClick = onClick, shape = RoundedCornerShape(8.dp)) {
        Text(label)
    }
}
