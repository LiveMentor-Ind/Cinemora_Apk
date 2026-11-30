package com.example.cineai.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Comment(
    val id: String = "",
    val filmId: String = "",
    val userId: String = "",
    val userName: String = "",
    val userAvatarUrl: String = "",
    val content: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val isFlagged: Boolean = false
)

@Serializable
data class Like(
    val userId: String = "",
    val filmId: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class Follow(
    val followerId: String = "",
    val creatorId: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class FilmRating(
    val id: String = "",
    val filmId: String = "",
    val userId: String = "",
    val rating: Int = 5,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
enum class ReportTargetType {
    FILM,
    COMMENT,
    CREATOR
}

@Serializable
enum class ReportStatus {
    PENDING,
    RESOLVED,
    DISMISSED
}

@Serializable
data class Report(
    val id: String = "",
    val targetType: ReportTargetType = ReportTargetType.FILM,
    val targetId: String = "",
    val targetTitle: String = "",
    val reporterId: String = "",
    val reporterEmail: String = "",
    val reason: String = "",
    val details: String = "",
    val status: ReportStatus = ReportStatus.PENDING,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
enum class NotificationType {
    NEW_FOLLOWER,
    FILM_APPROVED,
    FILM_REJECTED,
    NEW_COMMENT,
    NEW_FILM_FROM_FOLLOWED,
    ANNOUNCEMENT
}

@Serializable
data class NotificationItem(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val type: NotificationType = NotificationType.ANNOUNCEMENT,
    val targetFilmId: String? = null,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class CreatorEarnings(
    val creatorId: String = "",
    val period: String = "September 2026",
    val eligibleViews: Long = 0L,
    val totalPlatformViews: Long = 100_000L,
    val revenuePoolInr: Double = 5_000_000.0,
    val estimatedAmountInr: Double = 0.0,
    val isMonetizationActive: Boolean = false,
    val revenuePoolUsd: Double = 50_000.0,
    val estimatedAmountUsd: Double = 0.0
)

@Serializable
data class PlatformSettings(
    val viewThresholdSeconds: Int = 15,
    val viewThresholdPercentage: Int = 25,
    val revenuePoolTotalInr: Double = 5_000_000.0,
    val creatorMinFollowersForMonetization: Int = 100,
    val revenuePoolTotalUsd: Double = 50_000.0
)

@Serializable
enum class ComplaintStatus {
    PENDING,
    UNDER_REVIEW,
    RESOLVED_RESTRICTED,
    DISMISSED
}

@Serializable
data class CopyrightComplaint(
    val id: String = "",
    val filmId: String = "",
    val filmTitle: String = "",
    val creatorId: String = "",
    val complainantName: String = "",
    val complainantEmail: String = "",
    val infringedWorkTitle: String = "",
    val originalWorkUrl: String = "",
    val complaintDetails: String = "",
    val goodFaithDeclaration: Boolean = true,
    val status: ComplaintStatus = ComplaintStatus.PENDING,
    val adminNotes: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
