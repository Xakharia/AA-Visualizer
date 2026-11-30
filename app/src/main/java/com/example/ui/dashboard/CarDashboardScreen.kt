package com.example.ui.dashboard

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.AudioAnalysisFrame
import com.example.model.AudioInputSource
import com.example.model.CarScreenPreset
import com.example.model.EqProfile
import com.example.model.LyricsUiState
import com.example.model.OutputDeviceType
import com.example.model.PlaybackMetadata
import com.example.model.VisualizerConfig
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.visualizer.renderVisualizerFrame
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun CarDashboardScreen(
    frame: AudioAnalysisFrame,
    config: VisualizerConfig,
    playback: PlaybackMetadata,
    activeSessions: List<PlaybackMetadata>,
    activeProfile: EqProfile,
    currentDevice: OutputDeviceType,
    activeSource: AudioInputSource,
    hasActiveProjection: Boolean,
    notificationAccessGranted: Boolean,
    mediaVolumePercent: Int,
    lyricsState: LyricsUiState,
    albumBitmap: Bitmap?,
    albumColors: Pair<Color?, Color?>,
    isFullscreen: Boolean,
    onSetFullscreen: (Boolean) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPrevTrack: () -> Unit,
    onSelectMediaApp: (String) -> Unit,
    onCycleEqProfile: () -> Unit,
    onCycleVisualizer: (Int) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onSetFavoritesOnly: (Boolean) -> Unit,
    onSetIntensity: (Float) -> Unit,
    onAdjustVolume: (Int) -> Int,
    onSelectInputSource: (AudioInputSource) -> Unit,
    onPickLocalFile: (Uri) -> Unit,
    onMediaProjectionResult: (Int, Intent) -> Unit,
    onUpdateConfig: ((VisualizerConfig) -> VisualizerConfig) -> Unit,
    onNavigateEqualizer: () -> Unit,
    onNavigateVisualizerStyles: () -> Unit,
    onNavigateLyrics: () -> Unit,
    onNavigateSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var phase by remember { mutableFloatStateOf(0f) }
    val peaks = remember { FloatArray(64) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showHud by remember { mutableStateOf(true) }
    var showInputDialog by remember { mutableStateOf(false) }
    var volumeBannerPercent by remember { mutableStateOf<Int?>(null) }
    var styleBannerTitle by remember { mutableStateOf<String?>(null) }
    var pendingCaptureRequest by remember { mutableStateOf(false) }

    val projectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            val data = result.data
            if (result.resultCode == Activity.RESULT_OK && data != null) {
                onMediaProjectionResult(result.resultCode, data)
            }
        }
    )

    val recordAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted && pendingCaptureRequest) {
                pendingCaptureRequest = false
                val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                projectionLauncher.launch(mpm.createScreenCaptureIntent())
            } else {
                pendingCaptureRequest = false
            }
        }
    )

    val localAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(onPickLocalFile) }
    )

    fun launchInternalCaptureFlow() {
        onSelectInputSource(AudioInputSource.PLAYBACK_CAPTURE)
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projectionLauncher.launch(mpm.createScreenCaptureIntent())
        } else {
            pendingCaptureRequest = true
            recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(config.animationSpeed) {
        while (true) {
            withFrameNanos { phase += 0.016f * config.animationSpeed }
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000)
        }
    }
    LaunchedEffect(volumeBannerPercent) {
        if (volumeBannerPercent != null) {
            delay(1600)
            volumeBannerPercent = null
        }
    }
    LaunchedEffect(styleBannerTitle) {
        if (styleBannerTitle != null) {
            delay(1500)
            styleBannerTitle = null
        }
    }

    if (!isFullscreen) {
        BackHandler { onSetFullscreen(true) }
    }

    val clockText = remember(nowMs) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMs)) }
    val currentLyric = lyricsState.lyrics?.lines?.getOrNull(lyricsState.activeLineIndex)?.text

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(if (isFullscreen) Modifier else Modifier.padding(12.dp)),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!isFullscreen) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(CarScreenPreset.entries) { preset ->
                    FilterChip(
                        selected = config.carScreenPreset == preset,
                        onClick = { onUpdateConfig { it.copy(carScreenPreset = preset) } },
                        label = { Text(preset.label) },
                        modifier = Modifier.testTag("car_preset_${preset.name}")
                    )
                }
            }
        }

        val presetRatio = if (isFullscreen) null else config.carScreenPreset.aspectRatio
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val containerModifier = if (presetRatio != null) {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(presetRatio, matchHeightConstraintsFirst = presetRatio < 1f)
            } else {
                Modifier.fillMaxSize()
            }

            Surface(
                modifier = containerModifier,
                shape = RoundedCornerShape(if (isFullscreen) 0.dp else 24.dp),
                color = if (config.useOledBlackBg) Color.Black else Color(config.backgroundHex),
                border = if (isFullscreen) null else BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                var totalDx by remember { mutableFloatStateOf(0f) }
                var totalDy by remember { mutableFloatStateOf(0f) }
                var volStepAccum by remember { mutableFloatStateOf(0f) }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(config.styleIndex, config.favoritesOnlyMode) {
                            detectDragGestures(
                                onDragStart = {
                                    totalDx = 0f
                                    totalDy = 0f
                                    volStepAccum = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    totalDx += dragAmount.x
                                    totalDy += dragAmount.y
                                    if (abs(totalDy) > abs(totalDx) * 1.25f) {
                                        volStepAccum += dragAmount.y
                                        if (volStepAccum <= -56f) {
                                            volumeBannerPercent = onAdjustVolume(1)
                                            volStepAccum = 0f
                                        } else if (volStepAccum >= 56f) {
                                            volumeBannerPercent = onAdjustVolume(-1)
                                            volStepAccum = 0f
                                        }
                                    }
                                },
                                onDragEnd = {
                                    if (abs(totalDx) > abs(totalDy) && abs(totalDx) > 64f) {
                                        val delta = if (totalDx < 0f) 1 else -1
                                        onCycleVisualizer(delta)
                                        val list = config.displayableStyles()
                                        val cur = list.indexOfFirst { it.index == config.styleIndex }.coerceAtLeast(0)
                                        val nextStyle = list[((cur + delta) % list.size + list.size) % list.size]
                                        styleBannerTitle = nextStyle.title
                                    }
                                    totalDx = 0f
                                    totalDy = 0f
                                    volStepAccum = 0f
                                }
                            )
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { showHud = !showHud }
                ) {
                    val isWide = maxWidth > maxHeight

                    if (config.showAlbumArtBg && albumBitmap != null && !config.useOledBlackBg) {
                        Image(
                            bitmap = albumBitmap.asImageBitmap(),
                            contentDescription = "Album artwork backdrop",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().alpha(0.22f)
                        )
                    }

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        renderVisualizerFrame(frame, config, phase, peaks, albumColors.first, albumColors.second)
                    }

                    if (showHud) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isWide) 180.dp else 280.dp)
                                .align(Alignment.BottomCenter)
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f))))
                        )
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showHud,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (isFullscreen) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
                            .padding(14.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            CarAutoTopBar(
                                clockText = clockText,
                                config = config,
                                playback = playback,
                                activeSource = activeSource,
                                hasActiveProjection = hasActiveProjection,
                                notificationAccessGranted = notificationAccessGranted,
                                activeSessions = activeSessions,
                                isFullscreen = isFullscreen,
                                onToggleFavorite = onToggleFavorite,
                                onSetFavoritesOnly = onSetFavoritesOnly,
                                onOpenInputDialog = { showInputDialog = true },
                                onToggleFullscreen = { onSetFullscreen(!isFullscreen) },
                                onLaunchCaptureAuth = ::launchInternalCaptureFlow,
                                onOpenNotificationAccess = {
                                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                },
                                onSelectMediaApp = onSelectMediaApp,
                                modifier = Modifier.align(Alignment.TopCenter)
                            )

                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AnimatedVisibility(visible = volumeBannerPercent != null) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.Black.copy(alpha = 0.78f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Text(
                                                text = "Media Volume ${volumeBannerPercent ?: mediaVolumePercent}%",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                AnimatedVisibility(visible = styleBannerTitle != null) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.Black.copy(alpha = 0.78f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                                    ) {
                                        Text(
                                            text = styleBannerTitle.orEmpty(),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }

                            CarAutoBottomDeck(
                                isWide = isWide,
                                config = config,
                                playback = playback,
                                activeProfile = activeProfile,
                                currentDevice = currentDevice,
                                activeSource = activeSource,
                                albumBitmap = albumBitmap,
                                currentLyric = currentLyric,
                                onSetIntensity = onSetIntensity,
                                onPrevTrack = onPrevTrack,
                                onTogglePlayPause = onTogglePlayPause,
                                onNextTrack = onNextTrack,
                                onCycleEqProfile = onCycleEqProfile,
                                onNavigateVisualizerStyles = onNavigateVisualizerStyles,
                                onNavigateEqualizer = onNavigateEqualizer,
                                onNavigateLyrics = onNavigateLyrics,
                                onNavigateSettings = onNavigateSettings,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showInputDialog) {
        CarInputSourceDialog(
            activeSource = activeSource,
            onSelect = { src ->
                showInputDialog = false
                when (src) {
                    AudioInputSource.PLAYBACK_CAPTURE -> launchInternalCaptureFlow()
                    AudioInputSource.MICROPHONE,
                    AudioInputSource.EXTERNAL_SESSION -> {
                        onSelectInputSource(src)
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                            recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                    AudioInputSource.LOCAL_FILE -> {
                        onSelectInputSource(src)
                        localAudioPicker.launch(arrayOf("audio/*"))
                    }
                }
            },
            onDismiss = { showInputDialog = false }
        )
    }
}
