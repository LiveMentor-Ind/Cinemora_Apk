package com.example.cineai

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.cineai.data.CineContainer
import com.example.cineai.theme.CineAITheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Ensure persistent offline-first database cache is active for zero data loss
    CineContainer.initFirestorePersistence()

    // Initialize smart notification channel & evaluate user re-engagement (2-3 day inactivity & weekend specials)
    com.example.cineai.util.CinemoraNotificationHelper.init(this)
    com.example.cineai.util.CinemoraNotificationHelper.checkInactivityAndNotify(this)
    com.example.cineai.util.CinemoraNotificationHelper.checkWeekendSpecialAndNotify(this)
    com.example.cineai.util.CinemoraNotificationHelper.scheduleInactivityAlarm(this)

    // Initialize Cinemora Pre-Roll Video Ad Engine (Direct Firestore sync)
    com.example.cineai.ads.CineAdManager.init(this)

    // Clear update notification if user is already running the updated version
    val updateAnnouncement = CineContainer.interactionRepository.appUpdateAnnouncement.value
    if (!com.example.cineai.util.VersionUtils.isUpdateNeeded(BuildConfig.VERSION_NAME, updateAnnouncement.versionName)) {
        com.example.cineai.util.CinemoraNotificationHelper.cancelAppUpdateNotification(this)
    }

    // Request notification permission on Android 13+ (API 33+)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101)
        }
    }

    // Configure 120Hz ultra-smooth display refresh rate
    configureHighRefreshRate()

    enableEdgeToEdge()
    setContent {
      CineAITheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
          com.example.cineai.ui.CineApp()
        }
      }
    }
  }

  override fun onStop() {
    super.onStop()
    com.example.cineai.util.CinemoraNotificationHelper.scheduleInactivityAlarm(this)
  }

  /**
   * Requests the display hardware to engage high refresh rate (e.g. 120Hz / 90Hz)
   * for ultra-smooth 120 FPS scrolling, navigation, and fluid animations.
   */
  private fun configureHighRefreshRate() {
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        val params = window.attributes
        params.preferredRefreshRate = 120f
        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          display
        } else {
          @Suppress("DEPRECATION")
          windowManager.defaultDisplay
        }
        val modes = display?.supportedModes
        val maxMode = modes?.maxByOrNull { it.refreshRate }
        if (maxMode != null && maxMode.refreshRate >= 60f) {
          params.preferredDisplayModeId = maxMode.modeId
        }
        window.attributes = params
      }
    } catch (_: Exception) {}
  }
}
