package com.example.cineai.ui.screens.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cineai.R
import com.example.cineai.data.CineContainer
import com.example.cineai.data.model.NotificationItem
import com.example.cineai.data.model.NotificationType
import com.example.cineai.theme.*
import com.example.cineai.ui.components.EmptyStateView

@Composable
fun ActivityScreen(
    onFilmClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionRepo = CineContainer.interactionRepository
    val notifications by interactionRepo.notifications.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CineBackground)
            .statusBarsPadding()
    ) {
        // Activity Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(R.string.activity_title),
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Followers, submissions & cinema updates",
                    color = CineTextMuted,
                    fontSize = 12.sp
                )
            }

            if (notifications.any { !it.isRead }) {
                TextButton(onClick = { interactionRepo.markAllNotificationsAsRead() }) {
                    Text(
                        text = stringResource(R.string.activity_mark_all_read),
                        color = CinemaGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (notifications.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.NotificationsNone,
                title = "No Activity Yet",
                subtitle = stringResource(R.string.activity_empty)
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(notifications, key = { it.id }) { notif ->
                    NotificationCard(
                        item = notif,
                        onClick = {
                            interactionRepo.markNotificationAsRead(notif.id)
                            notif.targetFilmId?.let { onFilmClick(it) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun NotificationCard(
    item: NotificationItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (icon, iconColor) = when (item.type) {
        NotificationType.NEW_FOLLOWER -> Icons.Rounded.PersonAdd to CinemaGold
        NotificationType.FILM_APPROVED -> Icons.Rounded.Verified to CinemaGreen
        NotificationType.FILM_REJECTED -> Icons.Rounded.Cancel to CinemaRed
        NotificationType.NEW_COMMENT -> Icons.Rounded.ChatBubble to CinemaNeonCyan
        NotificationType.NEW_FILM_FROM_FOLLOWED -> Icons.Rounded.Movie to CinemaAmber
        NotificationType.ANNOUNCEMENT -> Icons.Rounded.Campaign to CinemaGold
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.isRead) CineSurfaceVariant else CineSurfaceHigh
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = iconColor.copy(alpha = 0.15f),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = if (item.isRead) CineTextSecondary else Color.White,
                    fontSize = 14.sp,
                    fontWeight = if (item.isRead) FontWeight.SemiBold else FontWeight.Bold
                )
                Text(
                    text = item.message,
                    color = CineTextMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            if (!item.isRead) {
                Surface(
                    shape = CircleShape,
                    color = CinemaGold,
                    modifier = Modifier.size(8.dp)
                ) {}
            }
        }
    }
}
