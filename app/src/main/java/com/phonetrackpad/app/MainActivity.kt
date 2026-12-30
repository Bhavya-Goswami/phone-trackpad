package com.phonetrackpad.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.phonetrackpad.app.bluetooth.HidService
import com.phonetrackpad.app.bluetooth.HidUiState
import com.phonetrackpad.app.bluetooth.LinkState
import com.phonetrackpad.app.data.SettingsRepository
import com.phonetrackpad.app.haptics.AppHaptics
import com.phonetrackpad.app.haptics.HapticPattern
import com.phonetrackpad.app.ui.navigation.Routes
import com.phonetrackpad.app.ui.screens.AboutScreen
import com.phonetrackpad.app.ui.screens.HomeScreen
import com.phonetrackpad.app.ui.screens.KeyboardScreen
import com.phonetrackpad.app.ui.screens.SettingsScreen
import com.phonetrackpad.app.ui.screens.TrackpadScreen
import com.phonetrackpad.app.ui.theme.PhoneTrackpadTheme
import com.phonetrackpad.app.util.Permissions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var hidService: HidService? = null
    private var serviceBound = false
    private val serviceFlow = MutableStateFlow<HidService?>(null)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as HidService.LocalBinder
            hidService = binder.getService()
            serviceFlow.value = hidService
            serviceBound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            hidService = null
            serviceFlow.value = null
            serviceBound = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val app = application as PhoneTrackpadApp
            PhoneTrackpadTheme {
                Surface(Modifier.fillMaxSize()) {
                    AppRoot(
                        serviceFlow = serviceFlow,
                        settingsRepository = app.settingsRepository,
                        haptics = app.haptics,
                        onEnsureService = { ensureService() }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (Permissions.bluetoothGranted(this)) {
            ensureService()
        }
    }

    override fun onStop() {
        // Keep FGS running; only unbind
        if (serviceBound) try {
            unbindService(connection)
            serviceBound = false
        } catch (_: Exception) {
        }
        super.onStop()
    }

    private fun ensureService() {
        HidService.start(this)
        if (!serviceBound) {
            serviceBound = bindService(
                Intent(this, HidService::class.java),
                connection,
                Context.BIND_AUTO_CREATE
            )
        }
    }
}

@Composable
private fun AppRoot(
    serviceFlow: MutableStateFlow<HidService?>,
    settingsRepository: SettingsRepository,
    haptics: AppHaptics,
    onEnsureService: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val nav = rememberNavController()
    val service by serviceFlow.collectAsState()
    val fallbackState = remember { MutableStateFlow(HidUiState(message = "Waiting for service…")) }
    val hidState by (service?.state ?: fallbackState).collectAsState()
    val settings by settingsRepository.settings.collectAsState(
        initial = SettingsRepository.AppSettings()
    )

    LaunchedEffect(service, hidState.link, settings.lastDeviceAddress) {
        val address = settings.lastDeviceAddress
        if (service != null && address != null && hidState.link == LinkState.READY) {
            service?.connect(address)
        }
    }

    LaunchedEffect(settings.hapticsEnabled) {
        haptics.enabled = settings.hapticsEnabled
    }

    LaunchedEffect(hidState.link) {
        when (hidState.link) {
            LinkState.CONNECTED -> haptics.play(HapticPattern.PAIR)
            LinkState.READY -> { /* quiet */ }
            LinkState.ERROR -> haptics.play(HapticPattern.ERROR)
            else -> Unit
        }
    }

    var permissionReady by remember { mutableStateOf(Permissions.bluetoothGranted(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        permissionReady = Permissions.bluetoothGranted(context)
        if (permissionReady) onEnsureService()
    }

    DisposableEffect(permissionReady) {
        if (permissionReady) onEnsureService()
        onDispose { }
    }

    fun requestPerms() {
        permissionLauncher.launch(Permissions.required())
    }

    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                state = if (permissionReady) hidState
                else hidState.copy(message = "Bluetooth permissions required"),
                onConnect = { addr ->
                    if (!permissionReady) {
                        requestPerms()
                        return@HomeScreen
                    }
                    service?.connect(addr)
                    scope.launch { settingsRepository.setLastDevice(addr) }
                },
                onDisconnect = {
                    service?.disconnect()
                    haptics.play(HapticPattern.DISCONNECT)
                },
                onRefresh = {
                    if (!permissionReady) requestPerms()
                    else service?.refreshBonded()
                },
                onOpenTrackpad = { nav.navigate(Routes.TRACKPAD) },
                onOpenKeyboard = { nav.navigate(Routes.KEYBOARD) },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                onOpenAbout = { nav.navigate(Routes.ABOUT) },
                onRequestPermissions = { requestPerms() }
            )
        }
        composable(Routes.TRACKPAD) {
            TrackpadScreen(
                state = hidState,
                trackpadSettings = settings.trackpad,
                haptics = haptics,
                onBack = { nav.popBackStack() },
                onMouseReport = { report -> service?.sendMouse(report) },
                onKeyboardReport = { report -> service?.sendKeyboard(report) },
                onReleaseAllInputs = { service?.releaseAllInputs() }
            )
        }
        composable(Routes.KEYBOARD) {
            KeyboardScreen(
                haptics = haptics,
                onBack = { nav.popBackStack() },
                onKeyboardReport = { service?.sendKeyboard(it) },
                onConsumerReport = { service?.sendConsumer(it) }
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                settings = settings,
                onBack = { nav.popBackStack() },
                onSensitivity = { scope.launch { settingsRepository.setSensitivity(it) } },
                onAcceleration = { scope.launch { settingsRepository.setAcceleration(it) } },
                onScrollSensitivity = { scope.launch { settingsRepository.setScrollSensitivity(it) } },
                onLongPressRightClickMs = { scope.launch { settingsRepository.setLongPressRightClickMs(it) } },
                onRightClickMode = { scope.launch { settingsRepository.setRightClickMode(it) } },
                onNaturalScroll = { scope.launch { settingsRepository.setNaturalScroll(it) } },
                onHaptics = { scope.launch { settingsRepository.setHaptics(it) } },
                onTapToClick = { scope.launch { settingsRepository.setTapToClick(it) } }
            )
        }
        composable(Routes.ABOUT) {
            AboutScreen(onBack = { nav.popBackStack() })
        }
    }

    // Prompt once if missing
    LaunchedEffect(Unit) {
        if (!permissionReady) requestPerms()
    }
}
