package com.example.cineai.data.repository

import android.content.Context
import com.example.cineai.CineApplication
import com.example.cineai.data.model.Film
import com.example.cineai.data.model.UserProfile
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

class QualifiedViewManager(
    private val firestore: FirebaseFirestore? = null,
    private val filmRepository: FilmRepository,
    private val interactionRepository: InteractionRepository
) {
    // 24-Hour Cooldown Window per Account per Film (86,400,000 ms)
    // Key format: "${userId}_${filmId}"
    private val lastViewedTimestamps = ConcurrentHashMap<String, Long>()
    private val TWENTY_FOUR_HOURS_MS = 24L * 60L * 60L * 1000L

    /**
     * Cross-phone sync: fetch when this account last watched this film from Firestore
     * Ensures watching on Phone 1 will prevent counting views on Phone 2 for the same account.
     */
    suspend fun syncCooldownFromRemote(userId: String, filmId: String) {
        if (userId.isBlank() || firestore == null) return
        try {
            val doc = firestore.collection("user_views").document("${userId}_$filmId").get().await()
            val remoteTimestamp = doc.getLong("lastViewedAt") ?: 0L
            if (remoteTimestamp > 0L) {
                val key = "${userId}_$filmId"
                lastViewedTimestamps[key] = remoteTimestamp
                val prefs = try {
                    CineApplication.instance?.getSharedPreferences("cinemora_view_cooldowns", Context.MODE_PRIVATE)
                } catch (_: Exception) { null }
                prefs?.edit()?.putLong(key, remoteTimestamp)?.apply()
            }
        } catch (_: Exception) {}
    }

    /**
     * Evaluates a playback session:
     * - Immediate Play: View is counted when playback starts.
     * - 24-Hour Cooldown per Account: The same account cannot increment views within 24 hours on any phone.
     * - After 24 hours: The same account can increment the view count again (+1).
     */
    fun recordViewingEvent(
        film: Film,
        user: UserProfile?,
        elapsedWatchSeconds: Int = 1,
        totalDurationSeconds: Int = 0
    ): Boolean {
        val userId = user?.uid?.takeIf { it.isNotBlank() }
            ?: try { com.example.cineai.data.CineContainer.authRepository.currentUser.value?.uid?.takeIf { it.isNotBlank() } } catch (_: Exception) { null }
        if (userId.isNullOrBlank()) return false
        val viewKey = "${userId}_${film.id}"
        val now = System.currentTimeMillis()

        // Check in-memory cache or persistent preferences for last view timestamp
        val prefs = try {
            CineApplication.instance?.getSharedPreferences("cinemora_view_cooldowns", Context.MODE_PRIVATE)
        } catch (_: Exception) {
            null
        }
        val lastViewed = lastViewedTimestamps[viewKey] ?: (prefs?.getLong(viewKey, 0L) ?: 0L)

        // Check if 24 hours have passed since this account last watched this film
        if (lastViewed > 0L && (now - lastViewed < TWENTY_FOUR_HOURS_MS)) {
            // Under 24h cooldown for this account: ignore repeat clicks/watches
            return false
        }

        // Passed 24h cooldown (or first view): record view immediately
        lastViewedTimestamps[viewKey] = now
        try {
            prefs?.edit()?.putLong(viewKey, now)?.apply()
        } catch (_: Exception) {}

        filmRepository.incrementViewCount(film.id)
        interactionRepository.recordLocalView(film.id)

        // Sync view event and cross-device account cooldown to Firestore
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (firestore != null) {
                    val viewDocRef = firestore.collection("user_views").document(viewKey)
                    val snap = viewDocRef.get().await()
                    val remoteLast = snap.getLong("lastViewedAt") ?: 0L

                    // If watched on another phone with this same account less than 24h ago, revert count
                    if (remoteLast > 0L && (now - remoteLast < TWENTY_FOUR_HOURS_MS) && remoteLast != now) {
                        lastViewedTimestamps[viewKey] = remoteLast
                        try { prefs?.edit()?.putLong(viewKey, remoteLast)?.apply() } catch (_: Exception) {}
                        filmRepository.decrementViewCount(film.id)
                        return@launch
                    }

                    // Save this account view timestamp for cross-phone 24h deduplication
                    viewDocRef.set(
                        mapOf(
                            "lastViewedAt" to now,
                            "userId" to userId,
                            "filmId" to film.id
                        ),
                        SetOptions.merge()
                    ).await()

                    if (film.creatorId.isNotBlank()) {
                        firestore.collection("users").document(film.creatorId)
                            .set(
                                mapOf(
                                    "monthlyQualifiedViews" to FieldValue.increment(1L),
                                    "activeQualifiedViews" to FieldValue.increment(1L)
                                ),
                                SetOptions.merge()
                            ).await()
                    }
                }
            } catch (_: Exception) {}
        }

        return true
    }

    /**
     * Checks if a user has watched the film within the active 24-hour cooldown window.
     */
    fun hasUserViewedFilm(userId: String, filmId: String): Boolean {
        if (userId.isBlank()) return false
        val viewKey = "${userId}_$filmId"
        val now = System.currentTimeMillis()
        val prefs = try {
            CineApplication.instance?.getSharedPreferences("cinemora_view_cooldowns", Context.MODE_PRIVATE)
        } catch (_: Exception) {
            null
        }
        val lastViewed = lastViewedTimestamps[viewKey] ?: (prefs?.getLong(viewKey, 0L) ?: 0L)
        return lastViewed > 0L && (now - lastViewed < TWENTY_FOUR_HOURS_MS)
    }
}
