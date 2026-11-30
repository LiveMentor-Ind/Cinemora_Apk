package com.example.cineai.util

import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe client-side anti-abuse guard.
 * Prevents rapid automated bot requests, click bursts, and spam on social actions.
 */
object AntiAbuseGuard {
    @Volatile
    var isEnabled: Boolean = true

    private val likeTimestamps = ConcurrentHashMap<String, Long>()
    private val ratingTimestamps = ConcurrentHashMap<String, Long>()
    private val commentTimestamps = ConcurrentHashMap<String, Long>()
    private val reportTimestamps = ConcurrentHashMap<String, Long>()

    private const val LIKE_DEBOUNCE_MS = 250L
    private const val RATING_DEBOUNCE_MS = 1000L
    private const val COMMENT_COOLDOWN_MS = 2500L
    private const val REPORT_COOLDOWN_MS = 5000L

    fun reset() {
        likeTimestamps.clear()
        ratingTimestamps.clear()
        commentTimestamps.clear()
        reportTimestamps.clear()
    }

    fun canToggleLike(userId: String, filmId: String): Boolean {
        if (!isEnabled) return true
        val key = "${userId}_$filmId"
        val now = System.currentTimeMillis()
        val lastTime = likeTimestamps[key] ?: 0L
        return if (now - lastTime >= LIKE_DEBOUNCE_MS) {
            likeTimestamps[key] = now
            true
        } else {
            false
        }
    }

    fun canSubmitRating(userId: String, filmId: String): Boolean {
        if (!isEnabled) return true
        val key = "${userId}_$filmId"
        val now = System.currentTimeMillis()
        val lastTime = ratingTimestamps[key] ?: 0L
        return if (now - lastTime >= RATING_DEBOUNCE_MS) {
            ratingTimestamps[key] = now
            true
        } else {
            false
        }
    }

    fun canAddComment(userId: String): Boolean {
        if (!isEnabled) return true
        val now = System.currentTimeMillis()
        val lastTime = commentTimestamps[userId] ?: 0L
        return if (now - lastTime >= COMMENT_COOLDOWN_MS) {
            commentTimestamps[userId] = now
            true
        } else {
            false
        }
    }

    fun canSubmitReport(userId: String): Boolean {
        if (!isEnabled) return true
        val now = System.currentTimeMillis()
        val lastTime = reportTimestamps[userId] ?: 0L
        return if (now - lastTime >= REPORT_COOLDOWN_MS) {
            reportTimestamps[userId] = now
            true
        } else {
            false
        }
    }

    /**
     * Enforces the 24-hour waiting rule for newly created accounts to post comments or rate films.
     */
    fun canPostAfter24Hours(userCreatedAt: Long, isAdmin: Boolean = false): Boolean {
        if (!isEnabled || isAdmin) return true
        val elapsed = System.currentTimeMillis() - userCreatedAt
        return elapsed >= (24 * 60 * 60 * 1000L)
    }
}
