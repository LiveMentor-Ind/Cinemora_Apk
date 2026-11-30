package com.example.cineai.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class VideoSourceType {
    FIREBASE,
    EXTERNAL,
    GOOGLE_DRIVE,
    FUTURE_PROVIDER
}

@Serializable
enum class FilmStatus {
    PENDING,
    APPROVED,
    REJECTED
}

@Serializable
data class Film(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val genre: String = "Sci-Fi",
    val language: String = "English",
    val durationSeconds: Int = 180,
    val thumbnailUrl: String = "",
    val bannerUrl: String = "",
    val videoUrl: String = "",
    val videoSourceType: VideoSourceType = VideoSourceType.GOOGLE_DRIVE,
    val creatorId: String = "",
    val creatorName: String = "",
    val creatorAvatarUrl: String = "",
    val productionType: String = "Indie Film",
    val isAiGenerated: Boolean = false,
    val aiToolsUsed: List<String> = emptyList(),
    val aiPromptNotes: String = "",
    val copyrightConfirmed: Boolean = true,
    val contentRating: String = "U/A 13+",
    val contentWarnings: List<String> = emptyList(),
    val isCopyrightOwnerConfirmed: Boolean = true,
    val hasMusicLicensingRights: Boolean = true,
    val isRestricted: Boolean = false,
    val restrictionReason: String? = null,
    val status: FilmStatus = FilmStatus.PENDING,
    val rejectionReason: String? = null,
    val viewsCount: Long = 0L,
    val likesCount: Long = 0L,
    val ratingAverage: Double = 0.0,
    val ratingsCount: Int = 0,
    val featured: Boolean = false,
    val isVerified: Boolean = false,
    val boostPriority: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val publishedAt: Long? = null
) {
    val verifiedBadge: String
        get() = when {
            boostPriority >= 3 -> "★ GRAND SPOTLIGHT"
            boostPriority == 2 -> "✓ SPOTLIGHT PREMIERE"
            boostPriority == 1 || isVerified -> "✓ VERIFIED INDIE"
            else -> ""
        }
    val formattedReleaseDate: String
        get() {
            val dateMs = publishedAt ?: createdAt
            val sdf = java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.getDefault())
            return sdf.format(java.util.Date(dateMs))
        }

    val formattedReleaseYear: String
        get() {
            val dateMs = publishedAt ?: createdAt
            val sdf = java.text.SimpleDateFormat("yyyy", java.util.Locale.getDefault())
            return sdf.format(java.util.Date(dateMs))
        }

    val formattedDuration: String
        get() {
            val hours = durationSeconds / 3600
            val minutes = (durationSeconds % 3600) / 60
            val seconds = durationSeconds % 60
            return when {
                hours > 0 && minutes > 0 -> "%dh %dm".format(hours, minutes)
                hours > 0 -> "%dh".format(hours)
                minutes > 0 && seconds > 0 -> "%dm %02ds".format(minutes, seconds)
                minutes > 0 -> "%d min".format(minutes)
                else -> "%ds".format(seconds)
            }
        }

    val formattedDurationDigital: String
        get() {
            val hours = durationSeconds / 3600
            val minutes = (durationSeconds % 3600) / 60
            val seconds = durationSeconds % 60
            return if (hours > 0) {
                "%d:%02d:%02d".format(hours, minutes, seconds)
            } else {
                "%d:%02d".format(minutes, seconds)
            }
        }

    val formattedViews: String
        get() = "${com.example.cineai.util.NumberFormatUtils.formatCompactCount(viewsCount)} views"

    val formattedLikes: String
        get() = com.example.cineai.util.NumberFormatUtils.formatCompactCount(likesCount)

    val productionBadge: String
        get() = when {
            isAiGenerated || productionType.contains("AI", ignoreCase = true) -> "✓ AI CINEMA"
            productionType.contains("Feature", ignoreCase = true) -> "✨ FEATURE FILM"
            productionType.contains("Short", ignoreCase = true) -> "🌟 SHORT FILM"
            productionType.contains("Animation", ignoreCase = true) -> "🎨 ANIMATION"
            productionType.contains("Doc", ignoreCase = true) -> "📽️ DOCUMENTARY"
            else -> "🎬 INDIE CINEMA"
        }


    val isPubliclyWatchable: Boolean
        get() = status == FilmStatus.APPROVED && !isRestricted

    fun isUserAgeEligible(userAge: Int): Boolean {
        val r = contentRating.trim().uppercase()
        if (userAge <= 0) {
            // Unconfirmed / guest: blocked for adult "A" rated titles
            return r != "A"
        }
        return when {
            r == "U" -> true
            r.contains("7") -> userAge >= 7
            r.contains("13") -> userAge >= 13
            r.contains("16") -> userAge >= 16
            r == "A" -> userAge >= 18
            else -> userAge >= 13
        }
    }

    val minAgeRequired: Int
        get() {
            val r = contentRating.trim().uppercase()
            return when {
                r == "U" -> 0
                r.contains("7") -> 7
                r.contains("13") -> 13
                r.contains("16") -> 16
                r == "A" -> 18
                else -> 13
            }
        }

    val classificationNotice: String
        get() = "Classified under CineMora Content & Age Guidelines ($contentRating)."

    val isApproved: Boolean
        get() = status == FilmStatus.APPROVED

    val formattedRating: String
        get() = if (ratingsCount > 0) "★ %.1f (%d)".format(ratingAverage, ratingsCount) else "★ New"

    val formattedRatingScore: String
        get() = if (ratingsCount > 0) "★ %.1f".format(ratingAverage) else "★ New"

    val resolvedThumbnailUrl: String
        get() = com.example.cineai.player.VideoResolver.resolveImageUrl(thumbnailUrl)

    val resolvedBannerUrl: String
        get() = com.example.cineai.player.VideoResolver.resolveImageUrl(if (bannerUrl.isNotBlank()) bannerUrl else thumbnailUrl)
}
