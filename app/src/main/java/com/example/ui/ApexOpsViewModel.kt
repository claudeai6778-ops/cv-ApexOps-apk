package com.example.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.MatchRoomDoc
import com.example.data.firebase.OnlineMultiplayerRepository
import com.example.data.firebase.RoomPlayerDoc
import com.example.data.local.LocalPreferencesRepository
import com.example.game.audio.SoundEngine
import com.example.game.engine.FpsEngine
import com.example.game.engine.RemotePlayerInput
import com.example.game.model.GameCatalog
import com.example.game.model.GameMode
import com.example.game.model.GameSettings
import com.example.game.model.Loadout
import com.example.game.model.LocalCareerStats
import com.example.game.model.MapId
import com.example.game.model.NetworkMode
import com.example.game.model.TeamSide
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppRoute {
    LOBBY,
    LOADOUT,
    OPERATORS,
    SETTINGS,
    ONLINE_LOBBY,
    MATCH
}

data class ActiveMatchConfig(
    val mapId: MapId,
    val mode: GameMode,
    val scoreLimit: Int,
    val isOnline: Boolean,
    val botsEnabled: Boolean,
    val roomId: String? = null,
    val localTeam: TeamSide = TeamSide.ALPHA
)

class ApexOpsViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val localPrefs = LocalPreferencesRepository(application)
    private val onlineRepo = OnlineMultiplayerRepository(application)
    private val auth: FirebaseAuth = Firebase.auth
    val soundEngine = SoundEngine()

    private val _route = MutableStateFlow(AppRoute.LOBBY)
    val route: StateFlow<AppRoute> = _route.asStateFlow()

    private val _networkMode = MutableStateFlow(NetworkMode.OFFLINE)
    val networkMode: StateFlow<NetworkMode> = _networkMode.asStateFlow()

    private val _selectedMap = MutableStateFlow(MapId.KILLHOUSE)
    val selectedMap: StateFlow<MapId> = _selectedMap.asStateFlow()

    private val _selectedMode = MutableStateFlow(GameMode.TDM)
    val selectedMode: StateFlow<GameMode> = _selectedMode.asStateFlow()

    val settings: StateFlow<GameSettings> = localPrefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, GameSettings())

    val loadouts: StateFlow<List<Loadout>> = localPrefs.loadoutsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, GameCatalog.defaultLoadouts)

    val activeLoadoutIndex: StateFlow<Int> = localPrefs.activeLoadoutIndexFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val careerStats: StateFlow<LocalCareerStats> = localPrefs.careerStatsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, LocalCareerStats())

    // Firebase Auth
    private val _currentUser = MutableStateFlow<FirebaseUser?>(auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _currentUser.value = user
        if (user != null) {
            onUserSignedIn(user)
        } else {
            stopOnlineListeners()
        }
    }

    // Online Multiplayer state
    private val _waitingRooms = MutableStateFlow<List<MatchRoomDoc>>(emptyList())
    val waitingRooms: StateFlow<List<MatchRoomDoc>> = _waitingRooms.asStateFlow()

    private val _activeRoom = MutableStateFlow<MatchRoomDoc?>(null)
    val activeRoom: StateFlow<MatchRoomDoc?> = _activeRoom.asStateFlow()

    private val _roomPlayers = MutableStateFlow<List<RoomPlayerDoc>>(emptyList())
    val roomPlayers: StateFlow<List<RoomPlayerDoc>> = _roomPlayers.asStateFlow()

    private val _onlineMessage = MutableStateFlow<String?>(null)
    val onlineMessage: StateFlow<String?> = _onlineMessage.asStateFlow()

    private val _activeMatch = MutableStateFlow<ActiveMatchConfig?>(null)
    val activeMatch: StateFlow<ActiveMatchConfig?> = _activeMatch.asStateFlow()

    var currentEngine: FpsEngine? = null
        private set

    private var roomsJob: Job? = null
    private var activeRoomJob: Job? = null
    private var roomPlayersJob: Job? = null
    private var cloudLoadoutsJob: Job? = null
    private var syncTickJob: Job? = null
    private var matchResultRecorded = false

    init {
        auth.addAuthStateListener(authListener)
        viewModelScope.launch {
            settings.collect { s ->
                soundEngine.masterVolume = s.masterVolume
                soundEngine.sfxVolume = s.sfxVolume
                soundEngine.hitmarkerEnabled = s.hitmarkerSound
                currentEngine?.settings = s
            }
        }
        auth.currentUser?.let { onUserSignedIn(it) }
    }

    fun navigateTo(target: AppRoute) {
        soundEngine.playUiClick()
        _route.value = target
    }

    fun navigateBack() {
        soundEngine.playUiClick()
        when (_route.value) {
            AppRoute.MATCH -> leaveMatchToLobby()
            AppRoute.SETTINGS -> _route.value = if (currentEngine != null) AppRoute.MATCH else AppRoute.LOBBY
            AppRoute.LOBBY -> Unit
            else -> _route.value = AppRoute.LOBBY
        }
    }

    fun setNetworkMode(mode: NetworkMode) {
        soundEngine.playUiClick()
        _networkMode.value = mode
    }

    fun selectMap(mapId: MapId) {
        soundEngine.playUiClick()
        _selectedMap.value = mapId
    }

    fun selectMode(mode: GameMode) {
        soundEngine.playUiClick()
        _selectedMode.value = mode
    }

    fun activeLoadout(): Loadout {
        val list = loadouts.value
        val idx = activeLoadoutIndex.value.coerceIn(0, (list.size - 1).coerceAtLeast(0))
        return list.getOrElse(idx) { GameCatalog.defaultLoadouts.first() }
    }

    fun setActiveLoadoutIndex(index: Int) {
        soundEngine.playUiEquip()
        viewModelScope.launch { localPrefs.setActiveLoadoutIndex(index) }
    }

    fun updateLoadout(loadout: Loadout) {
        viewModelScope.launch {
            localPrefs.saveLoadout(loadout)
            if (_currentUser.value != null) {
                onlineRepo.saveCloudLoadout(loadout)
            }
        }
    }

    fun equipOperator(operatorId: String) {
        soundEngine.playUiEquip()
        val cur = activeLoadout()
        updateLoadout(cur.copy(operatorId = operatorId))
    }

    fun updateSettings(newSettings: GameSettings) {
        viewModelScope.launch { localPrefs.saveSettings(newSettings) }
    }

    fun updateCallsign(name: String) {
        viewModelScope.launch { localPrefs.saveCallsign(name) }
    }

    fun clearOnlineMessage() {
        _onlineMessage.value = null
    }

    // --- Match Launch ---

    fun launchOfflineMatch() {
        soundEngine.playUiEquip()
        val cfg = ActiveMatchConfig(
            mapId = _selectedMap.value,
            mode = _selectedMode.value,
            scoreLimit = _selectedMode.value.defaultScoreLimit,
            isOnline = false,
            botsEnabled = true,
            roomId = null,
            localTeam = TeamSide.ALPHA
        )
        startEngineWithConfig(cfg)
    }

    fun launchOnlineRoomMatch(room: MatchRoomDoc) {
        val uid = auth.currentUser?.uid ?: return
        val mapId = enumValues<MapId>().firstOrNull { it.name == room.mapId } ?: MapId.KILLHOUSE
        val mode = enumValues<GameMode>().firstOrNull { it.name == room.mode } ?: GameMode.TDM
        val team = if (room.memberUids.indexOf(uid) % 2 == 0) TeamSide.ALPHA else TeamSide.BRAVO
        val cfg = ActiveMatchConfig(
            mapId = mapId,
            mode = mode,
            scoreLimit = room.scoreLimit.toInt().coerceIn(10, 50),
            isOnline = true,
            botsEnabled = room.botsEnabled,
            roomId = room.id,
            localTeam = team
        )
        startEngineWithConfig(cfg)
    }

    private fun startEngineWithConfig(cfg: ActiveMatchConfig) {
        matchResultRecorded = false
        val lo = activeLoadout()
        val uid = auth.currentUser?.uid ?: "local_player"
        val callsign = careerStats.value.callsign
        val engine = FpsEngine(
            mapId = cfg.mapId,
            gameMode = cfg.mode,
            scoreLimit = cfg.scoreLimit,
            loadout = lo,
            localUserId = uid,
            localCallsign = callsign,
            localTeam = cfg.localTeam,
            botsEnabled = cfg.botsEnabled,
            isOnlineMatch = cfg.isOnline,
            soundEngine = soundEngine,
            onScoreChanged = { alpha, bravo, finished ->
                val roomId = cfg.roomId
                if (cfg.isOnline && roomId != null) {
                    viewModelScope.launch {
                        onlineRepo.updateRoomScore(roomId, alpha, bravo, finished)
                    }
                }
            },
            onHapticEvent = { heavy -> triggerHaptic(heavy) }
        )
        engine.settings = settings.value
        currentEngine = engine
        _activeMatch.value = cfg
        _route.value = AppRoute.MATCH

        if (cfg.isOnline && cfg.roomId != null) {
            startOnlineSyncLoop(cfg.roomId, cfg.localTeam)
        }
    }

    fun recordFinishedMatch(kills: Int, deaths: Int, won: Boolean, xpEarned: Int) {
        if (matchResultRecorded) return
        matchResultRecorded = true
        viewModelScope.launch {
            localPrefs.recordMatchResult(kills, deaths, won, xpEarned)
            if (_currentUser.value != null) {
                onlineRepo.updateProfileAfterMatch(
                    callsign = careerStats.value.callsign,
                    operatorId = activeLoadout().operatorId,
                    killsAdded = kills,
                    deathsAdded = deaths,
                    won = won,
                    xpEarned = xpEarned
                )
            }
        }
    }

    fun leaveMatchToLobby() {
        syncTickJob?.cancel()
        syncTickJob = null
        val wasOnline = _activeMatch.value?.isOnline == true
        currentEngine = null
        _activeMatch.value = null
        _route.value = if (wasOnline) AppRoute.ONLINE_LOBBY else AppRoute.LOBBY
    }

    fun restartCurrentMatch() {
        val cfg = _activeMatch.value ?: return
        startEngineWithConfig(cfg)
    }

    // --- Online Firebase Auth & Multiplayer Room Operations ---

    private fun onUserSignedIn(user: FirebaseUser) {
        viewModelScope.launch {
            onlineRepo.ensureUserProfile(careerStats.value.callsign, activeLoadout().operatorId)
        }
        startWaitingRoomsListener(user.uid)
        startCloudLoadoutsListener(user.uid)
    }

    private fun startWaitingRoomsListener(uid: String) {
        roomsJob?.cancel()
        roomsJob = viewModelScope.launch {
            onlineRepo.observeWaitingRooms(uid)
                .catch { e ->
                    if (e is CancellationException) throw e
                    _onlineMessage.value = e.message ?: "Unable to fetch online rooms."
                }
                .collect { rooms ->
                    _waitingRooms.value = rooms
                }
        }
    }

    private fun startCloudLoadoutsListener(uid: String) {
        cloudLoadoutsJob?.cancel()
        cloudLoadoutsJob = viewModelScope.launch {
            onlineRepo.observeLoadouts(uid)
                .catch { e ->
                    if (e is CancellationException) throw e
                }
                .collect { remoteLoadouts ->
                    if (remoteLoadouts.isNotEmpty()) {
                        remoteLoadouts.forEach { localPrefs.saveLoadout(it) }
                    } else {
                        // Seed user's local loadouts to the cloud once
                        loadouts.value.forEach { onlineRepo.saveCloudLoadout(it) }
                    }
                }
        }
    }

    fun createOnlineRoom(roomName: String, mapId: MapId, mode: GameMode, scoreLimit: Int, botsEnabled: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        val lo = activeLoadout()
        viewModelScope.launch {
            onlineRepo.createRoom(
                roomName = roomName,
                mapId = mapId,
                mode = mode,
                scoreLimit = scoreLimit,
                botsEnabled = botsEnabled,
                callsign = careerStats.value.callsign,
                operatorId = lo.operatorId,
                weaponId = lo.primary.weaponId
            ).onSuccess { room ->
                attachRoomListeners(room.id, uid)
                _onlineMessage.value = "Room ${room.roomCode} created!"
            }.onFailure { err ->
                _onlineMessage.value = err.message ?: "Failed to create room."
            }
        }
    }

    fun joinOnlineRoom(code: String) {
        val uid = auth.currentUser?.uid ?: return
        val lo = activeLoadout()
        viewModelScope.launch {
            onlineRepo.joinRoomByCode(
                rawCode = code,
                callsign = careerStats.value.callsign,
                operatorId = lo.operatorId,
                weaponId = lo.primary.weaponId
            ).onSuccess { room ->
                attachRoomListeners(room.id, uid)
                if (room.status == "PLAYING") {
                    launchOnlineRoomMatch(room)
                }
            }.onFailure { err ->
                _onlineMessage.value = err.message ?: "Failed to join room."
            }
        }
    }

    fun startActiveOnlineRoom() {
        val room = _activeRoom.value ?: return
        viewModelScope.launch {
            onlineRepo.startRoomMatch(room.id)
                .onFailure { err ->
                    _onlineMessage.value = err.message ?: "Could not start match."
                }
        }
    }

    fun leaveActiveOnlineRoom() {
        val room = _activeRoom.value ?: return
        activeRoomJob?.cancel()
        roomPlayersJob?.cancel()
        syncTickJob?.cancel()
        viewModelScope.launch {
            onlineRepo.leaveRoom(room.id)
            _activeRoom.value = null
            _roomPlayers.value = emptyList()
        }
    }

    private fun attachRoomListeners(roomId: String, uid: String) {
        activeRoomJob?.cancel()
        roomPlayersJob?.cancel()
        activeRoomJob = viewModelScope.launch {
            onlineRepo.observeRoom(roomId, uid)
                .catch { e ->
                    if (e is CancellationException) throw e
                    _onlineMessage.value = e.message ?: "Room connection lost."
                }
                .collect { room ->
                    _activeRoom.value = room
                    if (room == null) {
                        _roomPlayers.value = emptyList()
                        return@collect
                    }
                    // Auto-deploy all lobby members when host starts the match
                    if (room.status == "PLAYING" && _route.value == AppRoute.ONLINE_LOBBY) {
                        launchOnlineRoomMatch(room)
                    }
                    // Mirror authoritative online scores into active match engine
                    val eng = currentEngine
                    if (eng != null && eng.isOnlineMatch) {
                        eng.alphaScore = maxOf(eng.alphaScore, room.alphaScore.toInt())
                        eng.bravoScore = maxOf(eng.bravoScore, room.bravoScore.toInt())
                    }
                }
        }
        roomPlayersJob = viewModelScope.launch {
            onlineRepo.observeRoomPlayers(roomId, uid)
                .catch { e ->
                    if (e is CancellationException) throw e
                }
                .collect { players ->
                    _roomPlayers.value = players
                    val eng = currentEngine
                    if (eng != null && eng.isOnlineMatch) {
                        val remoteInputs = players.map { doc ->
                            RemotePlayerInput(
                                userId = doc.userId,
                                callsign = doc.callsign,
                                team = if (doc.team == "BRAVO") TeamSide.BRAVO else TeamSide.ALPHA,
                                operatorId = doc.operatorId,
                                weaponId = doc.weaponId,
                                posX = doc.posX.toFloat(),
                                posY = doc.posY.toFloat(),
                                posZ = doc.posZ.toFloat(),
                                yaw = doc.yaw.toFloat(),
                                pitch = doc.pitch.toFloat(),
                                hp = doc.hp.toInt(),
                                alive = doc.alive,
                                crouching = doc.crouching,
                                sliding = doc.sliding,
                                firing = doc.firing,
                                kills = doc.kills.toInt(),
                                deaths = doc.deaths.toInt(),
                                score = doc.score.toInt()
                            )
                        }
                        eng.syncRemotePlayers(remoteInputs)
                    }
                }
        }
    }

    private fun startOnlineSyncLoop(roomId: String, team: TeamSide) {
        syncTickJob?.cancel()
        syncTickJob = viewModelScope.launch {
            while (true) {
                delay(140L)
                val eng = currentEngine ?: break
                val room = _activeRoom.value ?: continue
                val pkt = eng.buildLocalSyncPacket()
                onlineRepo.upsertPlayerState(
                    roomId = roomId,
                    callsign = careerStats.value.callsign,
                    team = team,
                    operatorId = activeLoadout().operatorId,
                    weaponId = pkt.weaponId,
                    memberUids = room.memberUids,
                    sync = pkt
                )
            }
        }
    }

    private fun stopOnlineListeners() {
        roomsJob?.cancel()
        activeRoomJob?.cancel()
        roomPlayersJob?.cancel()
        cloudLoadoutsJob?.cancel()
        syncTickJob?.cancel()
        _waitingRooms.value = emptyList()
        _activeRoom.value = null
        _roomPlayers.value = emptyList()
    }

    private fun triggerHaptic(heavy: Boolean) {
        if (!settings.value.hapticsEnabled) return
        val ctx = getApplication<Application>()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                val vib = vm.defaultVibrator
                vib.vibrate(VibrationEffect.createOneShot(if (heavy) 55L else 18L, if (heavy) 210 else 100))
            } else {
                @Suppress("DEPRECATION")
                val vib = ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vib.vibrate(VibrationEffect.createOneShot(if (heavy) 55L else 18L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vib.vibrate(if (heavy) 55L else 18L)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        auth.removeAuthStateListener(authListener)
        stopOnlineListeners()
        soundEngine.release()
    }
}
