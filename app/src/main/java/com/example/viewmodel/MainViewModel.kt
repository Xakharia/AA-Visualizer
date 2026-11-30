package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AAVisualizerApp
import com.example.model.AppRouting
import com.example.model.AudioAnalysisFrame
import com.example.model.AudioInputSource
import com.example.model.DeviceRouting
import com.example.model.EqProfile
import com.example.model.LyricsUiState
import com.example.model.OutputDeviceType
import com.example.model.PlaybackMetadata
import com.example.model.VisualizerConfig
import com.example.service.AudioMonitorService
import com.example.service.MediaSessionBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AAVisualizerApp
    private val container = app.container
    private val repo = container.repository

    val analysisFrame: StateFlow<AudioAnalysisFrame> = container.analysisEngine.analysisFrame
    val activeInputSource: StateFlow<AudioInputSource> = container.analysisEngine.activeSource
    val engineStatus: StateFlow<String> = container.analysisEngine.statusText
    val hasActiveProjection: StateFlow<Boolean> = container.analysisEngine.hasActiveProjection
    val dspStatus: StateFlow<String> = container.dspProcessor.dspStatus
    val currentDevice: StateFlow<OutputDeviceType> = container.outputMonitor.currentDevice
    val deviceDetailName: StateFlow<String> = container.outputMonitor.deviceDetailName
    val currentPlayback: StateFlow<PlaybackMetadata> = container.currentPlayback
    val activeMediaSessions: StateFlow<List<PlaybackMetadata>> = MediaSessionBridge.activeSessionsList
    val profiles: StateFlow<List<EqProfile>> = container.profiles
    val activeProfile: StateFlow<EqProfile> = container.activeProfile
    val eqEnabled: StateFlow<Boolean> = container.eqEnabled
    val lyricsState: StateFlow<LyricsUiState> = container.lyricsState
    val notificationAccessGranted: StateFlow<Boolean> = MediaSessionBridge.notificationAccessGranted

    val visualizerConfig: StateFlow<VisualizerConfig> = repo.visualizerConfig.stateIn(
        viewModelScope, SharingStarted.Eagerly, VisualizerConfig()
    )
    val deviceRoutings: StateFlow<List<DeviceRouting>> = repo.deviceRoutings.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyList()
    )
    val appRoutings: StateFlow<List<AppRouting>> = repo.appRoutings.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyList()
    )
    val autoEqSwitchEnabled: StateFlow<Boolean> = repo.autoEqSwitchEnabled.stateIn(
        viewModelScope, SharingStarted.Eagerly, true
    )
    val autoLyricsEnabled: StateFlow<Boolean> = repo.autoLyricsEnabled.stateIn(
        viewModelScope, SharingStarted.Eagerly, true
    )

    val albumBitmap: StateFlow<Bitmap?> = currentPlayback.map { meta ->
        meta.artworkBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val albumAccentColors: StateFlow<Pair<Color?, Color?>> = albumBitmap.map { bmp ->
        extractBitmapPalette(bmp)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null to null)

    private val _isFullscreen = MutableStateFlow(false)
    val isFullscreen: StateFlow<Boolean> = _isFullscreen.asStateFlow()

    private val _isCarFullscreen = MutableStateFlow(true)
    val isCarFullscreen: StateFlow<Boolean> = _isCarFullscreen.asStateFlow()

    private val _isScreensaverPreview = MutableStateFlow(false)
    val isScreensaverPreview: StateFlow<Boolean> = _isScreensaverPreview.asStateFlow()

    private val _mediaVolumePercent = MutableStateFlow(readMediaVolumePercent())
    val mediaVolumePercent: StateFlow<Int> = _mediaVolumePercent.asStateFlow()

    fun setFullscreen(fullscreen: Boolean) {
        _isFullscreen.value = fullscreen
    }

    fun setCarFullscreen(fullscreen: Boolean) {
        _isCarFullscreen.value = fullscreen
    }

    fun setScreensaverPreview(active: Boolean) {
        _isScreensaverPreview.value = active
    }

    fun refreshSystemStatus() {
        MediaSessionBridge.pollActiveSessions(app)
        container.outputMonitor.refresh()
        _mediaVolumePercent.value = readMediaVolumePercent()
    }

    // Playback Controls
    fun togglePlayPause() {
        if (activeInputSource.value == AudioInputSource.LOCAL_FILE &&
            currentPlayback.value.packageName == app.packageName
        ) {
            container.builtinPlayer.togglePlayPause()
        } else {
            MediaSessionBridge.togglePlayPause()
        }
    }

    fun nextTrack() {
        MediaSessionBridge.skipNext()
    }

    fun prevTrack() {
        MediaSessionBridge.skipPrev()
    }

    fun selectMediaApp(packageName: String) {
        MediaSessionBridge.selectMediaApp(app, packageName)
    }

    fun playLocalAudioUri(uri: Uri) {
        viewModelScope.launch {
            repo.setAudioInputSource(AudioInputSource.LOCAL_FILE)
            container.analysisEngine.switchSource(AudioInputSource.LOCAL_FILE)
            container.builtinPlayer.playLocalFile(uri)
        }
    }

    fun switchInputSource(source: AudioInputSource) {
        viewModelScope.launch {
            repo.setAudioInputSource(source)
            if (source != AudioInputSource.LOCAL_FILE) {
                container.builtinPlayer.pause()
            }
            val extSession = MediaSessionBridge.externalSessionId.value
            container.analysisEngine.switchSource(source, externalSessionId = extSession)
        }
    }

    fun startPlaybackCaptureWithProjection(resultCode: Int, data: Intent) {
        viewModelScope.launch {
            repo.setAudioInputSource(AudioInputSource.PLAYBACK_CAPTURE)
            container.builtinPlayer.pause()
            val intent = Intent(app, AudioMonitorService::class.java).apply {
                action = AudioMonitorService.ACTION_START_PROJECTION
                putExtra(AudioMonitorService.EXTRA_RESULT_CODE, resultCode)
                putExtra(AudioMonitorService.EXTRA_DATA_INTENT, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                app.startForegroundService(intent)
            } else {
                app.startService(intent)
            }
        }
    }

    fun adjustMediaVolume(deltaSteps: Int): Int {
        if (deltaSteps == 0) return _mediaVolumePercent.value
        val audioMgr = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioMgr != null) {
            val direction = if (deltaSteps > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
            runCatching {
                audioMgr.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
            }
        }
        val updated = readMediaVolumePercent()
        _mediaVolumePercent.value = updated
        return updated
    }

    private fun readMediaVolumePercent(): Int {
        val audioMgr = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 50
        val max = audioMgr.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audioMgr.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        return ((cur.toFloat() / max.toFloat()) * 100f).roundToInt()
    }

    // Equalizer & Profiles
    fun selectProfile(profileId: Long) {
        viewModelScope.launch { repo.setActiveProfileId(profileId) }
    }

    fun cycleNextProfile() {
        val list = profiles.value
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == activeProfile.value.id }
        val next = list[(idx + 1) % list.size]
        selectProfile(next.id)
    }

    fun toggleEqEnabled() {
        viewModelScope.launch { repo.setEqEnabled(!eqEnabled.value) }
    }

    fun updateBand(index: Int, valueDb: Float) {
        val current = activeProfile.value
        val updatedBands = current.bandsDb.toMutableList().apply {
            if (index in indices) this[index] = valueDb.coerceIn(-12f, 12f)
        }
        saveEditedProfile(current.copy(bandsDb = updatedBands))
    }

    fun updateBassBoost(strength: Int) {
        saveEditedProfile(activeProfile.value.copy(bassBoost = strength.coerceIn(0, 1000)))
    }

    fun updateTreble(db: Float) {
        saveEditedProfile(activeProfile.value.copy(trebleBoostDb = db.coerceIn(-12f, 12f)))
    }

    fun updateMasterGain(db: Float) {
        saveEditedProfile(activeProfile.value.copy(masterGainDb = db.coerceIn(-12f, 12f)))
    }

    fun updateBalance(balance: Float) {
        saveEditedProfile(activeProfile.value.copy(balance = balance.coerceIn(-1f, 1f)))
    }

    fun toggleAgc() {
        val current = activeProfile.value
        saveEditedProfile(current.copy(agcEnabled = !current.agcEnabled))
    }

    fun toggleSmartBass() {
        val current = activeProfile.value
        saveEditedProfile(current.copy(smartBassEnabled = !current.smartBassEnabled))
    }

    fun toggleLimiter() {
        val current = activeProfile.value
        saveEditedProfile(current.copy(limiterEnabled = !current.limiterEnabled))
    }

    private fun saveEditedProfile(updated: EqProfile) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.updateProfile(updated)
        }
    }

    fun createCustomProfile(name: String, copyCurrent: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            val newId = repo.createCustomProfile(name, if (copyCurrent) activeProfile.value else null)
            repo.setActiveProfileId(newId)
        }
    }

    fun duplicateProfile(profile: EqProfile) {
        viewModelScope.launch(Dispatchers.IO) {
            val newId = repo.duplicateProfile(profile)
            repo.setActiveProfileId(newId)
        }
    }

    fun renameProfile(profile: EqProfile, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.renameCustomProfile(profile, newName)
        }
    }

    fun moveProfileOrder(profileId: Long, delta: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.moveProfileOrder(profileId, delta)
        }
    }

    fun deleteCustomProfile(profileId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteCustomProfile(profileId)
            if (activeProfile.value.id == profileId) {
                repo.setActiveProfileId(1L)
            }
        }
    }

    // Routing
    fun setDeviceRouting(deviceType: OutputDeviceType, profileId: Long, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.setDeviceRouting(deviceType, profileId, enabled)
        }
    }

    fun setAppRouting(packageName: String, appLabel: String, profileId: Long, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.setAppRouting(packageName, appLabel, profileId, enabled)
        }
    }

    fun deleteAppRouting(packageName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteAppRouting(packageName)
        }
    }

    fun setAutoEqSwitch(enabled: Boolean) {
        viewModelScope.launch { repo.setAutoEqSwitch(enabled) }
    }

    // Visualizer config & Favorites
    fun selectVisualizerStyle(index: Int) {
        viewModelScope.launch {
            repo.updateVisualizerConfig { it.copy(styleIndex = index.coerceIn(0, 23)) }
        }
    }

    fun toggleFavoriteStyle(index: Int) {
        viewModelScope.launch {
            repo.updateVisualizerConfig { cfg ->
                val updatedFavs = cfg.favoriteStyleIndices.toMutableSet().apply {
                    if (contains(index)) remove(index) else add(index)
                }
                val nextOnly = if (updatedFavs.isEmpty()) false else cfg.favoritesOnlyMode
                val nextStyle = if (nextOnly && cfg.styleIndex !in updatedFavs) {
                    updatedFavs.first()
                } else {
                    cfg.styleIndex
                }
                cfg.copy(
                    favoriteStyleIndices = updatedFavs,
                    favoritesOnlyMode = nextOnly,
                    styleIndex = nextStyle
                )
            }
        }
    }

    fun setFavoritesOnlyMode(enabled: Boolean) {
        viewModelScope.launch {
            repo.updateVisualizerConfig { cfg ->
                if (enabled && cfg.favoriteStyleIndices.isEmpty()) {
                    // Add current style as initial favorite so Favorites Only works smoothly in 1 tap
                    cfg.copy(
                        favoriteStyleIndices = setOf(cfg.styleIndex),
                        favoritesOnlyMode = true
                    )
                } else {
                    val nextStyle = if (enabled && cfg.styleIndex !in cfg.favoriteStyleIndices) {
                        cfg.favoriteStyleIndices.first()
                    } else {
                        cfg.styleIndex
                    }
                    cfg.copy(
                        favoritesOnlyMode = enabled,
                        styleIndex = nextStyle
                    )
                }
            }
        }
    }

    fun cycleVisualizer(delta: Int) {
        viewModelScope.launch {
            repo.updateVisualizerConfig { cfg ->
                val available = cfg.displayableStyles()
                if (available.isEmpty()) return@updateVisualizerConfig cfg
                val curIdx = available.indexOfFirst { it.index == cfg.styleIndex }
                val baseIdx = if (curIdx >= 0) curIdx else 0
                val targetIdx = ((baseIdx + delta) % available.size + available.size) % available.size
                cfg.copy(styleIndex = available[targetIdx].index)
            }
        }
    }

    fun setVisualizerIntensity(intensity: Float) {
        viewModelScope.launch {
            repo.updateVisualizerConfig { it.copy(intensity = intensity.coerceIn(0.3f, 2.0f)) }
        }
    }

    fun updateVisualizerConfig(transform: (VisualizerConfig) -> VisualizerConfig) {
        viewModelScope.launch { repo.updateVisualizerConfig(transform) }
    }

    // Lyrics
    fun fetchLyrics(title: String, artist: String, durationSec: Int = 0) {
        container.loadLyricsFor(title, artist, durationSec)
    }

    fun adjustLyricsOffset(deltaMs: Long) {
        container.adjustLyricsOffset(deltaMs)
    }

    fun setAutoLyrics(enabled: Boolean) {
        viewModelScope.launch { repo.setAutoLyrics(enabled) }
    }

    private fun extractBitmapPalette(bmp: Bitmap?): Pair<Color?, Color?> {
        if (bmp == null) return null to null
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return null to null
        val c1 = Color(bmp.getPixel(w / 3, h / 3))
        val c2 = Color(bmp.getPixel((w * 2) / 3, (h * 2) / 3))
        return c1 to c2
    }
}
