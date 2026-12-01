package com.example.ui.dashboard

import android.graphics.Bitmap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.model.OutputDeviceType
import com.example.model.PlaybackMetadata
import com.example.model.VisualizerConfig
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

@Composable
internal fun CarAutoTopBar(
    config: VisualizerConfig,
    isFullscreen: Boolean,
    onToggleFavorite: (Int) -> Unit,
    onSetFavoritesOnly: (Boolean) -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCurrentFav = config.styleIndex in config.favoriteStyleIndices

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = { onSetFavoritesOnly(!config.favoritesOnlyMode) },
                shape = CircleShape,
                color = if (config.favoritesOnlyMode) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                } else {
                    Color.Black.copy(alpha = 0.55f)
                },
                border = BorderStroke(
                    width = if (config.favoritesOnlyMode) 1.5.dp else 1.dp,
                    color = if (config.favoritesOnlyMode) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.White.copy(alpha = 0.2f)
                    }
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("auto_favorites_only_chip")
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "\uD83C\uDF1F",
                        fontSize = 20.sp
                    )
                }
            }

            IconButton(
                onClick = { onToggleFavorite(config.styleIndex) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                    .testTag("auto_favorite_toggle")
            ) {
                Icon(
                    imageVector = if (isCurrentFav) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Favorite current visualizer",
                    tint = if (isCurrentFav) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.85f)
                )
            }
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

@Composable
internal fun CarAutoBottomDeck(
    isWide: Boolean,
    config: VisualizerConfig,
    playback: PlaybackMetadata,
    currentDevice: OutputDeviceType,
    activeSource: AudioInputSource,
    albumBitmap: Bitmap?,
    currentLyric: String?,
    showIntensityBar: Boolean,
    onShowIntensity: () -> Unit,
    onSetIntensity: (Float) -> Unit,
    onPrevTrack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onNavigateVisualizerStyles: () -> Unit,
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

        androidx.compose.animation.AnimatedVisibility(
            visible = showIntensityBar,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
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
                    AlbumThumb(albumBitmap, sizeDp = if (isWide) 56 else 64)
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
                        Surface(
                            onClick = onShowIntensity,
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.1f),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("show_intensity_button")
                        ) {
                            Text(
                                text = "Intensity ${(config.intensity * 100).toInt()}%",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!isWide) {
                            Surface(
                                onClick = onShowIntensity,
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.1f),
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("show_intensity_button")
                            ) {
                                Text(
                                    text = "${(config.intensity * 100).toInt()}%",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        IconButton(onClick = onNavigateVisualizerStyles, modifier = Modifier.minimumInteractiveComponentSize().testTag("auto_nav_visualizer")) {
                            Icon(Icons.Default.GraphicEq, contentDescription = "24 Visualizers & Favorites", tint = Color.White)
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
