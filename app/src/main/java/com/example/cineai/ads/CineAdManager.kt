package com.example.cineai.ads

import android.app.Activity
import android.content.Context
import com.example.cineai.data.model.CineAdConfig
import com.example.cineai.data.model.CineSponsorAd
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json
import java.util.concurrent.atomic.AtomicInteger

object CineAdManager {

    private const val PREFS_NAME = "cinemora_ad_config_prefs_v2"

    private val json = Json { ignoreUnknownKeys = true }

    private val _adConfig = MutableStateFlow(loadConfigLocally())
    val adConfig: StateFlow<CineAdConfig> = _adConfig.asStateFlow()

    @Volatile
    private var lastPlayedAdId: String = ""

    private val watchAttemptCounter = AtomicInteger(0)

    fun init(context: Context) {
        listenToRemoteAdConfig()
    }

    /**
     * Executes the Cinemora 100% In-App Video Ad Engine before film playback:
     * - Only triggers when a user clicks "Watch Film"
     * - ZERO external browser redirects: 100% full-screen video inside the app
     * - ZERO static banner ads
     * - 100% synced with Firestore: plays ONLY the ads configured by Admin
     * - Supports 1 ad (plays continuously), multiple ads (rotational), or 0 ads (skips seamlessly)
     * - Supports unlimited Google Drive sharing links & direct MP4 streams
     */
    fun showPreRollAd(
        activity: Activity,
        filmTitle: String,
        onDirectSponsorRequired: (CineSponsorAd) -> Unit,
        onAdFinished: () -> Unit
    ) {
        val config = _adConfig.value

        if (!config.isAdsEnabled || !config.enableDirectSponsor) {
            onAdFinished()
            return
        }

        watchAttemptCounter.incrementAndGet()
        showNextSponsorAd(config, onDirectSponsorRequired, fallback = onAdFinished)
    }

    private fun showNextSponsorAd(
        config: CineAdConfig,
        onDirectSponsorRequired: (CineSponsorAd) -> Unit,
        fallback: () -> Unit
    ) {
        if (!config.enableDirectSponsor) {
            fallback()
            return
        }

        // Use ONLY the ads configured in Firestore
        val availableSponsors = config.sponsorAds.filter { it.enabled && it.videoUrl.isNotBlank() }
        if (availableSponsors.isEmpty()) {
            fallback()
            return
        }

        // If exactly 1 ad is configured, play that single ad directly
        if (availableSponsors.size == 1) {
            val singleAd = availableSponsors.first()
            lastPlayedAdId = singleAd.id
            onDirectSponsorRequired(singleAd)
            return
        }

        // If multiple ads exist, rotate dynamically without repeating the same ad twice in a row
        val eligible = availableSponsors.filter { it.id != lastPlayedAdId }
        val selectedAd = eligible.randomOrNull() ?: availableSponsors.random()
        lastPlayedAdId = selectedAd.id
        onDirectSponsorRequired(selectedAd)
    }

    fun updateAdConfig(newConfig: CineAdConfig) {
        _adConfig.value = newConfig
        saveConfigLocally(newConfig)

        // Sync directly to remote Firestore without merge so deletions and edits persist cleanly
        CoroutineScope(Dispatchers.IO).launch {
            try {
                FirebaseFirestore.getInstance()
                    .collection("platform_settings")
                    .document("ad_config")
                    .set(newConfig)
                    .await()
            } catch (_: Exception) {}
        }
    }

    private fun listenToRemoteAdConfig() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                FirebaseFirestore.getInstance()
                    .collection("platform_settings")
                    .document("ad_config")
                    .addSnapshotListener { snapshot, error ->
                        if (error == null && snapshot != null && snapshot.exists()) {
                            val remote = snapshot.toObject(CineAdConfig::class.java)
                            if (remote != null) {
                                // Direct sync with Firestore - zero dummy ads
                                _adConfig.value = remote
                                saveConfigLocally(remote)
                            }
                        }
                    }
            } catch (_: Exception) {}
        }
    }

    private fun saveConfigLocally(config: CineAdConfig) {
        try {
            val ctx = com.example.cineai.CineApplication.instance ?: return
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val jsonString = json.encodeToString(CineAdConfig.serializer(), config)
            prefs.edit().putString("config_json", jsonString).apply()
        } catch (_: Exception) {}
    }

    private fun loadConfigLocally(): CineAdConfig {
        try {
            val ctx = com.example.cineai.CineApplication.instance ?: return CineAdConfig()
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val jsonString = prefs.getString("config_json", null)
            if (!jsonString.isNullOrBlank()) {
                return json.decodeFromString(CineAdConfig.serializer(), jsonString)
            }
            return CineAdConfig()
        } catch (_: Exception) {
            return CineAdConfig()
        }
    }
}
