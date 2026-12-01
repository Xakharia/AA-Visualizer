package com.example.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.StatusBarNotification
import com.example.model.PlaybackMetadata
import com.example.model.PlaybackStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object MediaSessionBridge {
    private const val MAX_ARTWORK_DIMENSION_PX = 512

    private val _externalPlayback = MutableStateFlow<PlaybackMetadata?>(null)
    val externalPlayback: StateFlow<PlaybackMetadata?> = _externalPlayback.asStateFlow()

    private val _activeSessionsList = MutableStateFlow<List<PlaybackMetadata>>(emptyList())
    val activeSessionsList: StateFlow<List<PlaybackMetadata>> = _activeSessionsList.asStateFlow()

    private val _externalSessionId = MutableStateFlow(0)
    val externalSessionId: StateFlow<Int> = _externalSessionId.asStateFlow()

    private val _notificationAccessGranted = MutableStateFlow(false)
    val notificationAccessGranted: StateFlow<Boolean> = _notificationAccessGranted.asStateFlow()

    private var activeController: MediaController? = null
    private var allControllers: List<MediaController> = emptyList()
    private val notificationFallbacks = LinkedHashMap<String, PlaybackMetadata>()

    fun refreshAccessStatus(context: Context): Boolean {
        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        val comp = ComponentName(context, MediaNotificationListenerService::class.java).flattenToString()
        val granted = enabledListeners.contains(comp) || enabledListeners.contains(context.packageName)
        _notificationAccessGranted.value = granted
        return granted
    }

    fun updateFromControllers(
        context: Context,
        controllers: List<MediaController>,
        preferredPackage: String? = activeController?.packageName
    ) {
        allControllers = controllers.filter { it.packageName != context.packageName }
        val metadataList = allControllers.map { buildMetadataFromController(context, it) }

        val chosenController = allControllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: allControllers.firstOrNull { it.packageName == preferredPackage }
            ?: allControllers.firstOrNull()

        activeController = chosenController

        val combinedList = (metadataList + notificationFallbacks.values.filter { fb ->
            metadataList.none { it.packageName == fb.packageName }
        })
        _activeSessionsList.value = combinedList

        _externalPlayback.value = if (chosenController != null) {
            buildMetadataFromController(context, chosenController)
        } else {
            combinedList.firstOrNull { it.isPlaying } ?: combinedList.firstOrNull()
        }
    }

    fun selectMediaApp(context: Context, packageName: String) {
        val chosen = allControllers.firstOrNull { it.packageName == packageName }
        if (chosen != null) {
            activeController = chosen
            _externalPlayback.value = buildMetadataFromController(context, chosen)
        } else {
            notificationFallbacks[packageName]?.let { _externalPlayback.value = it }
        }
    }

    fun updateFromNotification(context: Context, sbn: StatusBarNotification) {
        if (sbn.packageName == context.packageName) return
        val notif = sbn.notification ?: return
        val extras = notif.extras ?: return

        val mediaToken: MediaSession.Token? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
        } else {
            @Suppress("DEPRECATION")
            extras.getParcelable(Notification.EXTRA_MEDIA_SESSION)
        }

        if (mediaToken != null) {
            runCatching {
                val controller = MediaController(context, mediaToken)
                val merged = (allControllers.filter { it.packageName != controller.packageName } + controller)
                updateFromControllers(context, merged, controller.packageName)
                return
            }
        }

        val isMediaStyle = notif.category == Notification.CATEGORY_TRANSPORT ||
            extras.containsKey(Notification.EXTRA_MEDIA_SESSION) ||
            extras.getString(Notification.EXTRA_TEMPLATE)?.contains("MediaStyle") == true
        if (!isMediaStyle) return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val artist = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val album = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        if (title.isEmpty() && artist.isEmpty()) return

        val largeBmp: Bitmap? = runCatching {
            val icon = notif.getLargeIcon()
            (icon?.loadDrawable(context) as? BitmapDrawable)?.bitmap
        }.getOrNull() ?: runCatching {
            @Suppress("DEPRECATION")
            extras.getParcelable<Bitmap>(Notification.EXTRA_LARGE_ICON)
        }.getOrNull()

        val artBytes = largeBmp?.let { encodeCarSafeBitmap(it) }
        val meta = PlaybackMetadata(
            packageName = sbn.packageName,
            appLabel = resolveAppLabel(context, sbn.packageName),
            title = title.ifEmpty { "Unknown Track" },
            artist = artist,
            album = album,
            isPlaying = true,
            status = PlaybackStatus.PLAYING,
            artworkBytes = artBytes,
            updatedAtMs = System.currentTimeMillis()
        )
        notificationFallbacks[sbn.packageName] = meta
        if (activeController == null) {
            _externalPlayback.value = meta
        }
        _activeSessionsList.value = (allControllers.map { buildMetadataFromController(context, it) } +
            notificationFallbacks.values.filter { fb -> allControllers.none { it.packageName == fb.packageName } })
    }

    fun removeNotification(context: Context, sbn: StatusBarNotification) {
        notificationFallbacks.remove(sbn.packageName)
        pollActiveSessions(context)
    }

    fun refreshLivePosition() {
        val controller = activeController ?: return
        val pb = controller.playbackState ?: return
        val current = _externalPlayback.value ?: return
        if (pb.state == PlaybackState.STATE_PLAYING) {
            _externalPlayback.value = current.copy(
                positionMs = computeLivePosition(pb),
                updatedAtMs = System.currentTimeMillis()
            )
        }
    }

    fun updateAudioSessionId(sessionId: Int) {
        _externalSessionId.value = sessionId.coerceAtLeast(0)
    }

    fun togglePlayPause() {
        val c = activeController ?: return
        val state = c.playbackState?.state
        if (state == PlaybackState.STATE_PLAYING) {
            c.transportControls.pause()
        } else {
            c.transportControls.play()
        }
    }

    fun skipNext() {
        activeController?.transportControls?.skipToNext()
    }

    fun skipPrev() {
        activeController?.transportControls?.skipToPrevious()
    }

    fun seekTo(positionMs: Long) {
        val current = _externalPlayback.value
        val dur = current?.durationMs ?: 0L
        val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        activeController?.transportControls?.seekTo(clamped)
        if (current != null) {
            _externalPlayback.value = current.copy(
                positionMs = clamped,
                updatedAtMs = System.currentTimeMillis()
            )
        }
    }

    fun pollActiveSessions(context: Context) {
        if (!refreshAccessStatus(context)) return
        runCatching {
            val mgr = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val comp = ComponentName(context, MediaNotificationListenerService::class.java)
            updateFromControllers(context, mgr.getActiveSessions(comp))
        }
    }

    private fun buildMetadataFromController(context: Context, controller: MediaController): PlaybackMetadata {
        val pkg = controller.packageName
        val appLabel = resolveAppLabel(context, pkg)
        val meta = controller.metadata
        val pb = controller.playbackState

        val status = mapPlaybackState(pb?.state)
        val isPlaying = status == PlaybackStatus.PLAYING
        val pos = computeLivePosition(pb)

        val artUriStr = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ART_URI)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)

        val highResBmp = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            ?: artUriStr?.let { loadHighResUriBitmap(context, it) }

        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: notificationFallbacks[pkg]?.title
            ?: "No Track Metadata"

        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: notificationFallbacks[pkg]?.artist
            ?: ""

        val album = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM)
            ?: notificationFallbacks[pkg]?.album
            ?: ""

        return PlaybackMetadata(
            packageName = pkg,
            appLabel = appLabel,
            title = title,
            artist = artist,
            album = album,
            durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L,
            positionMs = pos,
            isPlaying = isPlaying,
            status = status,
            audioSessionId = _externalSessionId.value,
            artworkUri = artUriStr,
            artworkBytes = highResBmp?.let { encodeCarSafeBitmap(it) } ?: notificationFallbacks[pkg]?.artworkBytes,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    internal fun mapPlaybackState(state: Int?): PlaybackStatus = when (state) {
        PlaybackState.STATE_PLAYING,
        PlaybackState.STATE_FAST_FORWARDING,
        PlaybackState.STATE_REWINDING -> PlaybackStatus.PLAYING
        PlaybackState.STATE_PAUSED,
        PlaybackState.STATE_BUFFERING -> PlaybackStatus.PAUSED
        PlaybackState.STATE_STOPPED,
        PlaybackState.STATE_NONE -> PlaybackStatus.STOPPED
        else -> PlaybackStatus.IDLE
    }

    private fun resolveAppLabel(context: Context, pkg: String): String {
        return runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrDefault(pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() })
    }

    private fun loadHighResUriBitmap(context: Context, uriStr: String): Bitmap? {
        return runCatching {
            val uri = Uri.parse(uriStr)
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
    }

    internal fun encodeCarSafeBitmap(bmp: Bitmap): ByteArray {
        val scaled = scaleDownIfNeeded(bmp, MAX_ARTWORK_DIMENSION_PX)
        return ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
            out.toByteArray()
        }
    }

    private fun scaleDownIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
        val longest = max(bmp.width, bmp.height)
        if (longest <= maxDim || bmp.width <= 0 || bmp.height <= 0) return bmp
        val ratio = maxDim.toFloat() / longest.toFloat()
        val w = (bmp.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (bmp.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bmp, w, h, true)
    }

    private fun computeLivePosition(pb: PlaybackState?): Long {
        if (pb == null) return 0L
        var pos = pb.position
        if (pb.state == PlaybackState.STATE_PLAYING) {
            val delta = SystemClock.elapsedRealtime() - pb.lastPositionUpdateTime
            pos += (delta * pb.playbackSpeed).toLong()
        }
        return pos.coerceAtLeast(0L)
    }
}
