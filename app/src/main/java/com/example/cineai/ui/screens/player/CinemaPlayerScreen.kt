package com.example.cineai.ui.screens.player

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.cineai.data.CineContainer
import com.example.cineai.player.CineVideoPlayer
import com.example.cineai.theme.CineBackground
import com.example.cineai.theme.CineTextMuted

/**
 * Dedicated Fullscreen Landscape Cinema Theater Screen.
 * Automatically rotates the display to landscape, enters immersive theater mode,
 * and terminates all playback and audio immediately upon exiting.
 */
@Composable
fun CinemaPlayerScreen(
    filmId: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val filmRepo = CineContainer.filmRepository
    val interactionRepo = CineContainer.interactionRepository
    val authRepo = CineContainer.authRepository
    val qualifiedViewManager = CineContainer.qualifiedViewManager

    val films by filmRepo.films.collectAsState()
    val film = remember(films, filmId) { filmRepo.getFilmById(filmId) }
    val currentUser by authRepo.currentUser.collectAsState()
    val adConfig by com.example.cineai.ads.CineAdManager.adConfig.collectAsState()
    var activeMidRollAd by remember(filmId) { mutableStateOf<com.example.cineai.ads.ResolvedPlayableAd?>(null) }

    // Mid-Roll watch-time ad break scheduler
    LaunchedEffect(filmId, film != null, adConfig.enableMidRoll, adConfig.midRollIntervalMinutes, adConfig.isAdsEnabled) {
        val targetFilm = film ?: return@LaunchedEffect
        if (!adConfig.isAdsEnabled || !adConfig.enableMidRoll) return@LaunchedEffect
        val intervalSeconds = (adConfig.midRollIntervalMinutes.coerceIn(5, 120)) * 60
        var activeWatchSec = 0
        var nextBreakSec = intervalSeconds
        val isAdultFilm = targetFilm.contentRating.contains("18", ignoreCase = true) ||
            targetFilm.contentRating == "A"

        while (true) {
            kotlinx.coroutines.delay(1000L)
            if (activeMidRollAd == null) {
                activeWatchSec++
                if (activeWatchSec >= nextBreakSec) {
                    nextBreakSec += intervalSeconds
                    val userAge = (currentUser ?: authRepo.currentUser.value)?.age ?: 0
                    val ad = com.example.cineai.ads.CineAdManager.resolveAdPlan(
                        userAge = userAge,
                        isAdultFilm = isAdultFilm,
                        isMidRoll = true
                    )
                    if (ad != null) {
                        activeMidRollAd = ad
                    }
                }
            }
        }
    }

    // Trigger view recording and watch history immediately when cinema player opens
    LaunchedEffect(filmId, film != null, currentUser?.uid) {
        film?.let { f ->
            val effectiveUser = currentUser ?: authRepo.currentUser.value
            effectiveUser?.uid?.let { uid ->
                interactionRepo.recordWatchHistory(uid, filmId)
                qualifiedViewManager.syncCooldownFromRemote(uid, filmId)
            }
            qualifiedViewManager.recordViewingEvent(
                film = f,
                user = effectiveUser,
                elapsedWatchSeconds = 1,
                totalDurationSeconds = f.durationSeconds
            )
        }
    }

    // Enforce Landscape Orientation, Immersive Fullscreen, and Anti-Piracy FLAG_SECURE
    DisposableEffect(activity) {
        val originalOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        val window = activity?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        insetsController?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())

        // DRM / Anti-Piracy & Keep Screen Awake for 1hr+ Uninterrupted Cinema
        try {
            window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } catch (_: Exception) {}

        onDispose {
            // Restore normal screen capture, screen sleep, and portrait orientation
            try {
                window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } catch (_: Exception) {}
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val handleExitToPortrait = {
        try {
            val window = activity?.window
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            window?.let { WindowCompat.getInsetsController(it, it.decorView) }?.show(WindowInsetsCompat.Type.systemBars())
        } catch (_: Exception) {}
        onBackClick()
    }

    // Hardware / Gesture Back Action
    BackHandler {
        handleExitToPortrait()
    }

    if (film == null) {
        Box(
            modifier = Modifier.fillMaxSize().background(CineBackground),
            contentAlignment = Alignment.Center
        ) {
            Text("Film not found.", color = CineTextMuted)
        }
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        CineVideoPlayer(
            film = film,
            autoPlay = true,
            externalPaused = activeMidRollAd != null,
            isFullscreen = true,
            onCloseFullscreen = handleExitToPortrait,
            onToggleFullscreen = handleExitToPortrait,
            onQualifiedView = { id ->
                val effectiveUser = currentUser ?: authRepo.currentUser.value
                effectiveUser?.uid?.let { interactionRepo.recordWatchHistory(it, id) }
                qualifiedViewManager.recordViewingEvent(
                    film = film,
                    user = effectiveUser,
                    elapsedWatchSeconds = 1,
                    totalDurationSeconds = film.durationSeconds
                )
            },
            modifier = Modifier.fillMaxSize()
        )

        activeMidRollAd?.let { midAd ->
            com.example.cineai.ads.DirectSponsorAdDialog(
                resolvedAd = midAd,
                onAdFinished = {
                    activeMidRollAd = null
                }
            )
        }
    }
}
