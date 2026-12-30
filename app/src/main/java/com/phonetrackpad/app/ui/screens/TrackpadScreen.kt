package com.phonetrackpad.app.ui.screens

import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.phonetrackpad.app.bluetooth.HidUiState
import com.phonetrackpad.app.bluetooth.KeyboardReportBuilder
import com.phonetrackpad.app.bluetooth.LinkState
import com.phonetrackpad.app.gesture.TrackpadEngine
import com.phonetrackpad.app.gesture.TrackpadEvent
import com.phonetrackpad.app.gesture.TrackpadSettings
import com.phonetrackpad.app.haptics.AppHaptics
import com.phonetrackpad.app.haptics.HapticPattern
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TrackpadScreen(
    state: HidUiState,
    trackpadSettings: TrackpadSettings,
    haptics: AppHaptics,
    onBack: () -> Unit,
    onMouseReport: (ByteArray) -> Unit,
    onKeyboardReport: (ByteArray) -> Unit,
    onReleaseAllInputs: () -> Unit
) {
    val engine = remember { TrackpadEngine(trackpadSettings) }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    DisposableEffect(trackpadSettings) {
        engine.settings = trackpadSettings
        onDispose { }
    }
    DisposableEffect(Unit) {
        engine.onEvent = { event ->
            when (event) {
                is TrackpadEvent.MouseReport -> onMouseReport(event.report)
                TrackpadEvent.LeftClick -> haptics.play(HapticPattern.CLICK)
                TrackpadEvent.RightClick -> haptics.play(HapticPattern.RIGHT_CLICK)
                TrackpadEvent.MiddleClick -> haptics.play(HapticPattern.CLICK)
                is TrackpadEvent.KeyboardShortcut -> {
                    haptics.play(HapticPattern.GESTURE)
                    scope.launch {
                        onKeyboardReport(
                            KeyboardReportBuilder.build(
                                event.modifiers,
                                *event.keys
                            )
                        )
                        delay(36)
                        onKeyboardReport(KeyboardReportBuilder.release())
                    }
                }
            }
        }
        onDispose {
            engine.cancel()
            onReleaseAllInputs()
            engine.onEvent = null
        }
    }
    DisposableEffect(view) {
        val wasKeepingScreenOn = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = wasKeepingScreenOn }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = 12.dp, top = 78.dp, end = 12.dp, bottom = 16.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                .onSizeChanged { size -> engine.setSurfaceSize(size.width, size.height) }
                .pointerInteropFilter { event ->
                    if (state.link != LinkState.CONNECTED) return@pointerInteropFilter false
                    if (event.actionMasked == MotionEvent.ACTION_MOVE && event.pointerCount == 1) {
                        // Reserved for future precision zones.
                    }
                    engine.onTouch(event)
                    true
                }
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(trackpadSettings.clickShelfHeightRatio)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .border(1.dp, MaterialTheme.colorScheme.outline),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "LEFT",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .border(1.dp, MaterialTheme.colorScheme.outline),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "RIGHT",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Column(Modifier.weight(1f)) {
                    Text("Trackpad", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (state.link == LinkState.CONNECTED)
                            state.hostName ?: "Connected"
                        else "Not connected",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state.link == LinkState.CONNECTED)
                            MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

    }
}
