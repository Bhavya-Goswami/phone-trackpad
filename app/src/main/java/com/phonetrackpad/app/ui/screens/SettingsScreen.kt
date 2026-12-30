package com.phonetrackpad.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.phonetrackpad.app.data.SettingsRepository
import com.phonetrackpad.app.gesture.RightClickMode
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: SettingsRepository.AppSettings,
    onBack: () -> Unit,
    onSensitivity: (Float) -> Unit,
    onAcceleration: (Float) -> Unit,
    onScrollSensitivity: (Float) -> Unit,
    onLongPressRightClickMs: (Long) -> Unit,
    onRightClickMode: (RightClickMode) -> Unit,
    onNaturalScroll: (Boolean) -> Unit,
    onHaptics: (Boolean) -> Unit,
    onTapToClick: (Boolean) -> Unit
) {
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
                Text("Settings", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Tune pointer feel and feedback.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SettingsPanel("Pointer", Modifier.padding(top = 18.dp)) {
            LabeledSlider(
                label = "Sensitivity",
                value = settings.trackpad.sensitivity,
                range = 0.3f..3f,
                onChange = onSensitivity
            )
            LabeledSlider(
                label = "Acceleration",
                value = settings.trackpad.acceleration,
                range = 0f..1.5f,
                onChange = onAcceleration
            )
            LabeledSlider(
                label = "Scroll speed",
                value = settings.trackpad.scrollSensitivity,
                range = 0.02f..0.25f,
                onChange = onScrollSensitivity
            )
            ToggleRow("Natural scrolling", settings.trackpad.naturalScrolling, onNaturalScroll)
            ToggleRow("Tap to click", settings.trackpad.tapToClick, onTapToClick)
            Text("Right-click gesture", style = MaterialTheme.typography.titleMedium)
            RightClickMode.values().forEach { mode ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = settings.trackpad.rightClickMode == mode,
                        onClick = { onRightClickMode(mode) }
                    )
                    Text(mode.label())
                }
            }
            if (settings.trackpad.rightClickMode == RightClickMode.LONG_PRESS) {
                LabeledSlider(
                    label = "Long press (ms)",
                    value = settings.trackpad.longPressRightClickMs.toFloat(),
                    range = 300f..1000f,
                    onChange = { onLongPressRightClickMs(it.toLong()) }
                )
            }
        }

        SettingsPanel("Feedback", Modifier.padding(top = 14.dp)) {
            ToggleRow("Haptics", settings.hapticsEnabled, onHaptics)
        }
    }
}

private fun RightClickMode.label(): String = when (this) {
    RightClickMode.TWO_FINGER_TAP -> "Two-finger tap"
    RightClickMode.LONG_PRESS -> "Long press"
    RightClickMode.SHELF -> "Right-side shelf"
}

@Composable
private fun SettingsPanel(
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
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(Modifier.padding(14.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(
                String.format(Locale.ROOT, "%.2f", value),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.35f))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
