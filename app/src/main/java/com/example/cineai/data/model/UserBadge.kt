package com.example.cineai.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.cineai.theme.*

data class UserBadgeInfo(
    val title: String,
    val icon: ImageVector,
    val badgeColor: Color,
    val description: String
)

data class BadgeMilestoneInfo(
    val currentBadge: UserBadgeInfo,
    val nextBadge: UserBadgeInfo?,
    val followersTarget: Long,
    val viewsTarget: Long,
    val followersRemaining: Long,
    val viewsRemaining: Long,
    val progressFraction: Float
)

object BadgeUtils {
    fun getCreatorBadge(followersCount: Long, totalViews: Long): UserBadgeInfo {
        return when {
            followersCount >= 1000 || totalViews >= 10000 -> UserBadgeInfo(
                title = "Master Filmmaker",
                icon = Icons.Rounded.WorkspacePremium,
                badgeColor = CinemaGold,
                description = "1,000+ followers or 10K+ total views on Cinemora"
            )
            followersCount >= 250 || totalViews >= 2500 -> UserBadgeInfo(
                title = "Premier Director",
                icon = Icons.Rounded.Stars,
                badgeColor = CinemaAmber,
                description = "250+ followers or 2.5K+ views across productions"
            )
            followersCount >= 50 || totalViews >= 500 -> UserBadgeInfo(
                title = "Spotlight Creator",
                icon = Icons.Rounded.AutoAwesome,
                badgeColor = CinemaNeonCyan,
                description = "50+ followers or 500+ film views"
            )
            followersCount >= 10 || totalViews >= 100 -> UserBadgeInfo(
                title = "Rising Talent",
                icon = Icons.Rounded.TrendingUp,
                badgeColor = Color(0xFF10B981), // Emerald
                description = "10+ followers or 100+ views"
            )
            else -> UserBadgeInfo(
                title = "Indie Filmmaker",
                icon = Icons.Rounded.MovieFilter,
                badgeColor = CinemaGold.copy(alpha = 0.85f),
                description = "Original cinema creator"
            )
        }
    }

    fun getViewerBadge(followersCount: Long, followingCount: Long, likedFilmsCount: Int): UserBadgeInfo {
        return when {
            likedFilmsCount >= 25 || followersCount >= 50 -> UserBadgeInfo(
                title = "Cinema Connoisseur",
                icon = Icons.Rounded.WorkspacePremium,
                badgeColor = CinemaHotPink,
                description = "Passionate independent cinema supporter"
            )
            likedFilmsCount >= 5 || followingCount >= 5 -> UserBadgeInfo(
                title = "Film Buff",
                icon = Icons.Rounded.LocalMovies,
                badgeColor = CinemaNeonCyan,
                description = "Active explorer of original films"
            )
            else -> UserBadgeInfo(
                title = "Film Explorer",
                icon = Icons.Rounded.Explore,
                badgeColor = CineTextSecondary,
                description = "Discovering independent cinema on Cinemora"
            )
        }
    }

    fun getCreatorMilestone(followersCount: Long, totalViews: Long): BadgeMilestoneInfo {
        val current = getCreatorBadge(followersCount, totalViews)
        return when {
            followersCount >= 1000 || totalViews >= 10000 -> {
                BadgeMilestoneInfo(
                    currentBadge = current,
                    nextBadge = null,
                    followersTarget = 1000L,
                    viewsTarget = 10000L,
                    followersRemaining = 0L,
                    viewsRemaining = 0L,
                    progressFraction = 1f
                )
            }
            followersCount >= 250 || totalViews >= 2500 -> {
                val next = getCreatorBadge(1000, 10000)
                val followersRem = (1000L - followersCount).coerceAtLeast(0L)
                val viewsRem = (10000L - totalViews).coerceAtLeast(0L)
                val progress = (followersCount / 1000f).coerceAtLeast(totalViews / 10000f).coerceIn(0f, 1f)
                BadgeMilestoneInfo(current, next, 1000L, 10000L, followersRem, viewsRem, progress)
            }
            followersCount >= 50 || totalViews >= 500 -> {
                val next = getCreatorBadge(250, 2500)
                val followersRem = (250L - followersCount).coerceAtLeast(0L)
                val viewsRem = (2500L - totalViews).coerceAtLeast(0L)
                val progress = (followersCount / 250f).coerceAtLeast(totalViews / 2500f).coerceIn(0f, 1f)
                BadgeMilestoneInfo(current, next, 250L, 2500L, followersRem, viewsRem, progress)
            }
            followersCount >= 10 || totalViews >= 100 -> {
                val next = getCreatorBadge(50, 500)
                val followersRem = (50L - followersCount).coerceAtLeast(0L)
                val viewsRem = (500L - totalViews).coerceAtLeast(0L)
                val progress = (followersCount / 50f).coerceAtLeast(totalViews / 500f).coerceIn(0f, 1f)
                BadgeMilestoneInfo(current, next, 50L, 500L, followersRem, viewsRem, progress)
            }
            else -> {
                val next = getCreatorBadge(10, 100)
                val followersRem = (10L - followersCount).coerceAtLeast(0L)
                val viewsRem = (100L - totalViews).coerceAtLeast(0L)
                val progress = (followersCount / 10f).coerceAtLeast(totalViews / 100f).coerceIn(0f, 1f)
                BadgeMilestoneInfo(current, next, 10L, 100L, followersRem, viewsRem, progress)
            }
        }
    }
}
