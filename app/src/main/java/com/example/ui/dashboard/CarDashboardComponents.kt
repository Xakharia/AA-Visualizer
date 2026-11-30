package com.example.ui.dashboard

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AudioInputSource
import com.example.model.EqProfile
import com.example.model.OutputDeviceType
import com.example.model.PlaybackMetadata
import com.example.model.VisualizerConfig
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

@Composable
internal fun CarAutoTopBar(
    clockText: String,
    config: VisualizerConfig,
    playback: PlaybackMetadata,
    activeSource: AudioInputSource,
    hasActiveProjection: Boolean,
    notificationAccessGranted: Boolean,
    activeSessions: List<PlaybackMetadata>,
    isFullscreen: Boolean,
    onToggleFavorite: (Int) -> Unit,
    onSetFavoritesOnly: (Boolean) -> Unit,
    onOpenInputDialog: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onLaunchCaptureAuth: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onSelectMediaApp: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCurrentFav = config.styleIndex in config.favoriteStyleIndices

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                    ) {
                        Text(
                            text = if (config.showClockOverlay) "$clockText • ${config.activeStyle.title}"
                            else config.activeStyle.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = { onToggleFavorite(config.styleIndex) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .testTag("auto_favorite_toggle")
                        ) {
                            Icon(
                                imageVector = if (isCurrentFav) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = "Favorite current visualizer",
                                tint = if (isCurrentFav) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                FilterChip(
                    selected = config.favoritesOnlyMode,
                    onClick = { onSetFavoritesOnly(!config.favoritesOnlyMode) },
                    label = { Text("Favs (${config.favoriteStyleIndices.size})", fontSize = 11.sp) },
                    modifier = Modifier.testTag("auto_favorites_only_chip")
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onOpenInputDialog,
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("change_input_button")
                ) {
                    Icon(Icons.Default.Input, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Input", fontSize = 12.sp)
                }
                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                        .testTag("car_fullscreen_toggle")
                ) {
                    Icon(
                        if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                        contentDescription = "Toggle car presets and navigation bar",
                        tint = Color.White
                    )
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (activeSource == AudioInputSource.PLAYBACK_CAPTURE && !hasActiveProjection) {
                item {
                    Button(
                        onClick = onLaunchCaptureAuth,
                        modifier = Modifier.height(36.dp).testTag("authorize_capture_button")
                    ) {
                        Text("Authorize Internal Audio", fontSize = 12.sp)
                    }
                }
            }
            if (!notificationAccessGranted) {
                item {
                    OutlinedButton(
                        onClick = onOpenNotificationAccess,
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text(" Enable Media Tags", fontSize = 12.sp)
                    }
                }
            }
            if (activeSessions.size > 1) {
                items(activeSessions, key = { it.packageName }) { session ->
                    FilterChip(
                        selected = session.packageName == playback.packageName,
                        onClick = { onSelectMediaApp(session.packageName) },
                        label = { Text("${session.appLabel}: ${session.title}", maxLines = 1) }
                    )
                }
            }
        }
    }
}

@Composable
internal fun CarAutoBottomDeck(
    isWide: Boolean,
    config: VisualizerConfig,
    playback: PlaybackMetadata,
    activeProfile: EqProfile,
    currentDevice: OutputDeviceType,
    activeSource: AudioInputSource,
    albumBitmap: Bitmap?,
    currentLyric: String?,
    onSetIntensity: (Float) -> Unit,
    onPrevTrack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onCycleEqProfile: () -> Unit,
    onNavigateVisualizerStyles: () -> Unit,
    onNavigateEqualizer: () -> Unit,
    onNavigateLyrics: () -> Unit,
    onNavigateSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (config.showLyricsOverlay && !currentLyric.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Text(
                    text = currentLyric,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.Black.copy(alpha = 0.56f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Intensity",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Slider(
                    value = config.intensity,
                    onValueChange = onSetIntensity,
                    valueRange = 0.3f..2.0f,
                    modifier = Modifier.weight(1f).testTag("auto_intensity_slider")
                )
                Text(
                    text = "${(config.intensity * 100).toInt()}%",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.Black.copy(alpha = 0.68f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AlbumThumb(albumBitmap, sizeDp = if (isWide) 60 else 64)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${playback.appLabel} • ${playback.status.label} • ${currentDevice.shortLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = playback.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subLine = listOf(playback.artist, playback.album)
                            .filter { it.isNotBlank() }
                            .joinToString(" — ")
                            .ifEmpty { activeSource.label }
                        Text(
                            text = subLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isWide) {
                        CarTransportRow(playback.isPlaying, onPrevTrack, onTogglePlayPause, onNextTrack)
                    }
                }

                if (playback.durationMs > 0L) {
                    val frac = (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(formatMs(playback.positionMs), fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = Color.White.copy(alpha = 0.75f))
                        LinearProgressIndicator(progress = { frac }, modifier = Modifier.weight(1f).height(4.dp).clip(CircleShape))
                        Text(formatMs(playback.durationMs), fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = Color.White.copy(alpha = 0.75f))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isWide) {
                        CarTransportRow(playback.isPlaying, onPrevTrack, onTogglePlayPause, onNextTrack)
                    } else {
                        OutlinedButton(onClick = onCycleEqProfile, modifier = Modifier.height(42.dp)) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" ${activeProfile.name}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = onNavigateVisualizerStyles, modifier = Modifier.minimumInteractiveComponentSize().testTag("auto_nav_visualizer")) {
                            Icon(Icons.Default.GraphicEq, contentDescription = "24 Visualizers & Favorites", tint = Color.White)
                        }
                        IconButton(onClick = onNavigateEqualizer, modifier = Modifier.minimumInteractiveComponentSize().testTag("auto_nav_equalizer")) {
                            Icon(Icons.Default.Equalizer, contentDescription = "Equalizer", tint = Color.White)
                        }
                        IconButton(onClick = onNavigateLyrics, modifier = Modifier.minimumInteractiveComponentSize().testTag("auto_nav_lyrics")) {
                            Icon(Icons.Default.Lyrics, contentDescription = "Synced Lyrics", tint = Color.White)
                        }
                        IconButton(onClick = onNavigateSettings, modifier = Modifier.minimumInteractiveComponentSize().testTag("auto_nav_settings")) {
                            Icon(Icons.Default.Tune, contentDescription = "Engine & Settings", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CarInputSourceDialog(
    activeSource: AudioInputSource,
    onSelect: (AudioInputSource) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Audio Input Source") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioInputSource.entries.forEach { src ->
                    val selected = src == activeSource
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(src) }
                            .testTag("dialog_input_${src.name}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(src.label, style = MaterialTheme.typography.titleSmall)
                            Text(src.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun AlbumThumb(bitmap: Bitmap?, sizeDp: Int) {
    Surface(
        modifier = Modifier.size(sizeDp.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "High-resolution album art",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun CarTransportRow(
    isPlaying: Boolean,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = onPrev,
            modifier = Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).testTag("prev_track_button")
        ) {
            Icon(Icons.Default.SkipPrevious, contentDescription = "Previous track", tint = Color.White)
        }
        IconButton(
            onClick = onPlayPause,
            modifier = Modifier.size(54.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).testTag("play_pause_button")
        ) {
            Icon(
                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(28.dp)
            )
        }
        IconButton(
            onClick = onNext,
            modifier = Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).testTag("next_track_button")
        ) {
            Icon(Icons.Default.SkipNext, contentDescription = "Next track", tint = Color.White)
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
