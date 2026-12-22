package com.example

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.model.GameCatalog
import com.example.game.model.NetworkMode
import com.example.ui.ApexOpsViewModel
import com.example.ui.AppRoute
import com.example.ui.screens.GameMatchScreen
import com.example.ui.screens.LoadoutGunsmithScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.OnlineLobbyScreen
import com.example.ui.screens.OperatorsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ApexOpsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Automatically lock to landscape & keep screen awake during combat
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        hideSystemBars()

        setContent {
            ApexOpsTheme {
                ApexOpsApp()
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
private fun ApexOpsApp(vm: ApexOpsViewModel = viewModel()) {
    val route by vm.route.collectAsStateWithLifecycle()
    val networkMode by vm.networkMode.collectAsStateWithLifecycle()
    val selectedMap by vm.selectedMap.collectAsStateWithLifecycle()
    val selectedMode by vm.selectedMode.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val loadouts by vm.loadouts.collectAsStateWithLifecycle()
    val activeIdx by vm.activeLoadoutIndex.collectAsStateWithLifecycle()
    val careerStats by vm.careerStats.collectAsStateWithLifecycle()
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val waitingRooms by vm.waitingRooms.collectAsStateWithLifecycle()
    val activeRoom by vm.activeRoom.collectAsStateWithLifecycle()
    val roomPlayers by vm.roomPlayers.collectAsStateWithLifecycle()
    val onlineMessage by vm.onlineMessage.collectAsStateWithLifecycle()

    val activeLoadout = loadouts.getOrElse(activeIdx) { GameCatalog.defaultLoadouts.first() }

    when (route) {
        AppRoute.LOBBY -> LobbyScreen(
            stats = careerStats,
            activeLoadout = activeLoadout,
            networkMode = networkMode,
            selectedMap = selectedMap,
            selectedMode = selectedMode,
            isSignedIn = currentUser != null,
            onSelectNetworkMode = vm::setNetworkMode,
            onSelectMap = vm::selectMap,
            onSelectMode = vm::selectMode,
            onNavigate = vm::navigateTo,
            onDeploy = {
                if (networkMode == NetworkMode.ONLINE) {
                    vm.navigateTo(AppRoute.ONLINE_LOBBY)
                } else {
                    vm.launchOfflineMatch()
                }
            }
        )

        AppRoute.LOADOUT -> LoadoutGunsmithScreen(
            loadouts = loadouts,
            activeIndex = activeIdx,
            onSelectLoadout = vm::setActiveLoadoutIndex,
            onUpdateLoadout = vm::updateLoadout,
            onBack = vm::navigateBack
        )

        AppRoute.OPERATORS -> OperatorsScreen(
            equippedOperatorId = activeLoadout.operatorId,
            onEquipOperator = vm::equipOperator,
            onBack = vm::navigateBack
        )

        AppRoute.SETTINGS -> SettingsScreen(
            settings = settings,
            callsign = careerStats.callsign,
            onUpdateSettings = vm::updateSettings,
            onUpdateCallsign = vm::updateCallsign,
            onBack = vm::navigateBack
        )

        AppRoute.ONLINE_LOBBY -> OnlineLobbyScreen(
            currentUser = currentUser,
            waitingRooms = waitingRooms,
            activeRoom = activeRoom,
            roomPlayers = roomPlayers,
            statusMessage = onlineMessage,
            onClearMessage = vm::clearOnlineMessage,
            onCreateRoom = vm::createOnlineRoom,
            onJoinRoom = vm::joinOnlineRoom,
            onStartRoomMatch = vm::startActiveOnlineRoom,
            onLeaveRoom = vm::leaveActiveOnlineRoom,
            onPlayOfflineInstead = {
                vm.setNetworkMode(NetworkMode.OFFLINE)
                vm.launchOfflineMatch()
            },
            onBack = vm::navigateBack
        )

        AppRoute.MATCH -> {
            val engine = vm.currentEngine
            if (engine != null) {
                GameMatchScreen(
                    engine = engine,
                    settings = settings,
                    onOpenSettings = { vm.navigateTo(AppRoute.SETTINGS) },
                    onMatchFinished = vm::recordFinishedMatch,
                    onRestart = vm::restartCurrentMatch,
                    onLeaveMatch = vm::leaveMatchToLobby
                )
            } else {
                vm.navigateTo(AppRoute.LOBBY)
            }
        }
    }
}
