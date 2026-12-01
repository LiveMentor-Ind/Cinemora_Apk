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

    /**
     * Unified Age-Targeted Pre-Roll & Mid-Roll launcher supporting BOTH:
     * - Programmatic VAST XML Ad Networks (vastTagAllAges / vastTag18Plus)
     * - Direct Sponsor Video Pool (filtered by user age and admin ageAudienceMode)
     */
    fun showPreRollAdResolved(
        userAge: Int,
        isAdultFilm: Boolean,
        onAdReady: (ResolvedPlayableAd) -> Unit,
        onAdFinished: () -> Unit
    ) {
        val config = _adConfig.value
        if (!config.isAdsEnabled) {
            onAdFinished()
            return
        }
        watchAttemptCounter.incrementAndGet()
        CoroutineScope(Dispatchers.Main).launch {
            val resolved = resolveAdPlan(userAge = userAge, isAdultFilm = isAdultFilm, isMidRoll = false)
            if (resolved != null) {
                onAdReady(resolved)
            } else {
                onAdFinished()
            }
        }
    }

    suspend fun resolveAdPlan(
        userAge: Int,
        isAdultFilm: Boolean,
        isMidRoll: Boolean = false
    ): ResolvedPlayableAd? {
        val config = _adConfig.value
        if (!config.isAdsEnabled) return null

        val isAdultViewer = userAge >= 18
        val audienceMode = config.adAudienceMode.ifBlank { "AUTO_AGE" }
        val sourceMode = config.adSourceMode.ifBlank {
            if (config.enableDirectSponsor) "BOTH" else "VAST_ONLY"
        }

        val rawSponsors = config.sponsorAds.filter { it.enabled && it.videoUrl.isNotBlank() }
        val eligibleSponsors = rawSponsors.filter { ad ->
            val ag = ad.ageGroup.ifBlank { "ALL_AGES" }
            if (!isAdultViewer) {
                // Strict minor protection: under-18 accounts NEVER see ADULTS_ONLY ads
                ag == "ALL_AGES" || ag == "BOTH"
            } else {
                when (audienceMode) {
                    "ALL_AGES_ONLY" -> ag == "ALL_AGES" || ag == "BOTH"
                    "ADULTS_ONLY" -> ag == "ADULTS_ONLY" || ag == "BOTH"
                    else -> true // AUTO_AGE or BOTH for verified 18+ users
                }
            }
        }

        val vastAll = config.vastTagAllAges.trim()
        val vast18 = config.vastTag18Plus.trim()
        val chosenVastUrl = when {
            !isAdultViewer || audienceMode == "ALL_AGES_ONLY" -> vastAll
            audienceMode == "ADULTS_ONLY" -> vast18
            else -> listOf(vastAll, vast18).filter { it.isNotBlank() }.randomOrNull() ?: ""
        }

        val canDirect = sourceMode != "VAST_ONLY" && config.enableDirectSponsor && eligibleSponsors.isNotEmpty()
        val canVast = sourceMode != "DIRECT_ONLY" && chosenVastUrl.startsWith("https://")

        if (!canDirect && !canVast) return null

        val preferVast = canVast && (sourceMode == "VAST_ONLY" || !canDirect || Math.random() < 0.5)
        if (preferVast) {
            val vastAd = VastAdResolver.resolveVastTag(chosenVastUrl, isMidRoll = isMidRoll)
            if (vastAd != null) return vastAd
        }

        if (canDirect) {
            val selected = pickSponsorFromPool(eligibleSponsors) ?: return null
            return selected.toResolvedPlayableAd(isMidRoll = isMidRoll)
        }
        return null
    }

    private fun pickSponsorFromPool(pool: List<CineSponsorAd>): CineSponsorAd? {
        if (pool.isEmpty()) return null
        if (pool.size == 1) {
            lastPlayedAdId = pool.first().id
            return pool.first()
        }
        val eligible = pool.filter { it.id != lastPlayedAdId }
        val selected = (if (eligible.isNotEmpty()) eligible else pool).random()
        lastPlayedAdId = selected.id
        return selected
    }

    fun CineSponsorAd.toResolvedPlayableAd(isMidRoll: Boolean = false): ResolvedPlayableAd =
        ResolvedPlayableAd(
            id = id,
            title = title,
            mediaUrl = videoUrl,
            targetUrl = targetUrl,
            skipSeconds = skipSeconds.coerceIn(0, 30),
            isVast = false,
            isMidRoll = isMidRoll
        )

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
