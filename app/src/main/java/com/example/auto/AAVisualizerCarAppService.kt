package com.example.auto

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.AAVisualizerApp
import com.example.model.ProfileCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Compliant Android Auto Car App Library Service (androidx.car.app).
 * Uses Car API Level 1-safe template builders, respects driving list-size limits,
 * and throttles invalidations to metadata/EQ/lyric line changes only.
 */
class AAVisualizerCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator {
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }

    override fun onCreateSession(sessionInfo: SessionInfo): Session = AAVisualizerSession()

    @Deprecated("Deprecated in Car App Library 1.2+")
    override fun onCreateSession(): Session = AAVisualizerSession()
}

class AAVisualizerSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        return CarDashboardScreen(carContext)
    }
}

class CarDashboardScreen(carContext: CarContext) : Screen(carContext) {
    private val app = carContext.applicationContext as AAVisualizerApp
    private val container = app.container
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private data class DashboardSnapshot(
        val title: String,
        val artist: String,
        val appLabel: String,
        val statusLabel: String,
        val profileId: Long,
        val profileName: String,
        val eqOn: Boolean,
        val lyric: String?
    )

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                scope.launch {
                    combine(
                        container.currentPlayback,
                        container.activeProfile,
                        container.eqEnabled,
                        container.lyricsState
                    ) { meta, profile, eqOn, lyrics ->
                        DashboardSnapshot(
                            title = meta.title,
                            artist = meta.artist,
                            appLabel = meta.appLabel,
                            statusLabel = meta.status.label,
                            profileId = profile.id,
                            profileName = profile.name,
                            eqOn = eqOn,
                            lyric = lyrics.lyrics?.lines?.getOrNull(lyrics.activeLineIndex)?.text
                        )
                    }
                        .distinctUntilChanged()
                        .collect { invalidate() }
                }
            }

            override fun onDestroy(owner: LifecycleOwner) {
                scope.cancel()
            }
        })
    }

    override fun onGetTemplate(): Template {
        val meta = container.currentPlayback.value
        val profile = container.activeProfile.value
        val eqOn = container.eqEnabled.value
        val lyrics = container.lyricsState.value
        val currentLyric = lyrics.lyrics?.lines?.getOrNull(lyrics.activeLineIndex)?.text

        val subtitle = buildString {
            if (meta.artist.isNotBlank()) append(meta.artist)
            if (meta.album.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append(meta.album)
            }
        }.ifEmpty { "${meta.appLabel} • ${meta.status.label}" }

        val paneBuilder = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setTitle(meta.title)
                    .addText("$subtitle (${meta.status.label})")
                    .build()
            )
            .addRow(
                Row.Builder()
                    .setTitle("EQ: ${profile.name} (${if (eqOn) "Active" else "Bypassed"})")
                    .addText("Bass ${profile.bassBoost / 10}% • Smart Bass ${if (profile.smartBassEnabled) "ON" else "OFF"}")
                    .build()
            )

        if (!currentLyric.isNullOrBlank()) {
            paneBuilder.addRow(
                Row.Builder()
                    .setTitle("Synced Lyric")
                    .addText(currentLyric)
                    .build()
            )
        }

        paneBuilder
            .addAction(
                Action.Builder()
                    .setTitle("Switch EQ Profile")
                    .setBackgroundColor(CarColor.PRIMARY)
                    .setOnClickListener {
                        screenManager.push(CarEqProfilesScreen(carContext))
                    }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle(if (eqOn) "Bypass EQ" else "Enable EQ")
                    .setOnClickListener {
                        scope.launch {
                            container.repository.setEqEnabled(!eqOn)
                            invalidate()
                        }
                    }
                    .build()
            )

        return PaneTemplate.Builder(paneBuilder.build())
            .setTitle("AA Visualizer")
            .setHeaderAction(Action.APP_ICON)
            .build()
    }
}

class CarEqProfilesScreen(carContext: CarContext) : Screen(carContext) {
    private val app = carContext.applicationContext as AAVisualizerApp
    private val container = app.container
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var selectedCategory: ProfileCategory = ProfileCategory.MUSIC
    private var pageIndex: Int = 0

    override fun onGetTemplate(): Template {
        val profiles = container.profiles.value.filter { it.category == selectedCategory }
        val activeId = container.activeProfileId.value

        val maxListItems = runCatching {
            carContext.getCarService(ConstraintManager::class.java)
                .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
        }.getOrDefault(6).coerceIn(4, 12)

        val pageSize = (maxListItems - 1).coerceAtLeast(3)
        val totalPages = ((profiles.size + pageSize - 1) / pageSize).coerceAtLeast(1)
        pageIndex = pageIndex.coerceIn(0, totalPages - 1)
        val pageItems = profiles.drop(pageIndex * pageSize).take(pageSize)

        val listBuilder = ItemList.Builder()
        pageItems.forEach { profile ->
            val marker = if (profile.id == activeId) " (Active)" else ""
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("${profile.name}$marker")
                    .addText("Gain ${profile.masterGainDb} dB • Bass ${profile.bassBoost / 10}%")
                    .setOnClickListener {
                        scope.launch {
                            container.repository.setActiveProfileId(profile.id)
                            screenManager.pop()
                        }
                    }
                    .build()
            )
        }
        if (totalPages > 1) {
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Next Page (${pageIndex + 1}/$totalPages)")
                    .addText("Show more ${selectedCategory.label} profiles")
                    .setOnClickListener {
                        pageIndex = (pageIndex + 1) % totalPages
                        invalidate()
                    }
                    .build()
            )
        }

        val actionStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle(selectedCategory.label)
                    .setOnClickListener {
                        val cats = ProfileCategory.entries
                        selectedCategory = cats[(cats.indexOf(selectedCategory) + 1) % cats.size]
                        pageIndex = 0
                        invalidate()
                    }
                    .build()
            )
            .build()

        return ListTemplate.Builder()
            .setSingleList(listBuilder.build())
            .setTitle("EQ • ${selectedCategory.label}")
            .setHeaderAction(Action.BACK)
            .setActionStrip(actionStrip)
            .build()
    }
}
