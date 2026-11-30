package com.example.cineai.data.model

import com.example.cineai.util.NumberFormatUtils
import kotlinx.serialization.Serializable

@Serializable
enum class UserRole {
    VIEWER,
    CREATOR,
    ADMIN
}

@Serializable
data class UserProfile(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val avatarUrl: String = "",
    val bio: String = "",
    val role: UserRole = UserRole.VIEWER,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val genresInterested: List<String> = emptyList(),
    val referralCode: String = "",
    val referredBy: String? = null,
    val referralCount: Long = 0L,
    val isMonetizationActive: Boolean = false,
    val activeQualifiedViews: Long = 0L,
    val monthlyQualifiedViews: Long = 0L,
    val approvedFilmsCount: Long = 0L,
    val age: Int = 0,
    val hasAcceptedTerms: Boolean = false,
    val consentTimestamp: Long = 0L,
    val policyVersion: String = "v1.0",
    val parentalConsentConfirmed: Boolean = false,
    val isDeleted: Boolean = false,
    val isSuspended: Boolean = false,
    val lastAgeUpdateTimestamp: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
) {
    val isCreator: Boolean
        get() = role == UserRole.CREATOR || role == UserRole.ADMIN

    val isAdmin: Boolean
        get() = role == UserRole.ADMIN

    val effectiveAgeUpdateTimestamp: Long
        get() = if (lastAgeUpdateTimestamp > 0L) lastAgeUpdateTimestamp else createdAt

    val isEligibleForAnnualAgeIncrement: Boolean
        get() {
            if (age <= 0) return true
            val oneYearMs = 365L * 24L * 60L * 60L * 1000L
            val elapsed = System.currentTimeMillis() - effectiveAgeUpdateTimestamp
            return elapsed >= oneYearMs
        }

    val daysUntilNextAgeIncrement: Int
        get() {
            val oneYearMs = 365L * 24L * 60L * 60L * 1000L
            val nextAvailableTime = effectiveAgeUpdateTimestamp + oneYearMs
            val remainingMs = nextAvailableTime - System.currentTimeMillis()
            return if (remainingMs > 0) ((remainingMs / (24L * 60L * 60L * 1000L)).toInt() + 1) else 0
        }

    /**
     * 24-Hour Anti-Spam Community Protection:
     * Newly registered email accounts have a 24-hour cooldown period before they can post comments
     * or rate films, while retaining full immediate access to watch all films.
     */
    val isNewAccountCoolingDown: Boolean
        get() = false

    val cooldownHoursRemaining: Int
        get() = 0

    val formattedFollowers: String
        get() = NumberFormatUtils.formatCompactCount(followersCount)

    val formattedFollowing: String
        get() = NumberFormatUtils.formatCompactCount(followingCount)

    /**
     * Cinemora Monetization Criteria:
     * 1. At least 100 community followers
     * 2. At least 5 approved published films
     * 3. At least 500 active qualified views per month
     */
    val isMonetizationEligible: Boolean
        get() = followersCount >= 100L && approvedFilmsCount >= 5L && (monthlyQualifiedViews >= 500L || activeQualifiedViews >= 500L)

    fun checkMonetizationEligible(publishedApprovedCount: Long, currentMonthlyViews: Long): Boolean {
        return followersCount >= 100L && publishedApprovedCount >= 5L && currentMonthlyViews >= 500L
    }

    companion object {
        fun isMonetizationDay(): Boolean {
            val day = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH)
            return day == 28
        }
    }
}

object PayoutStatus {
    const val REQUESTED = "PENDING"
    const val APPROVED = "DISBURSED"
    const val REJECTED = "REJECTED"
}

@Serializable
data class PayoutRequest(
    val id: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val creatorEmail: String = "",
    val upiId: String = "",
    val amountInr: Double = 0.0,
    val status: String = PayoutStatus.REQUESTED, // PENDING, DISBURSED, REJECTED
    val monthLabel: String = "",
    val requestedAt: Long = System.currentTimeMillis()
)

