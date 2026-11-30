package com.example.cineai.player

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cineai.data.model.Film
import com.example.cineai.theme.*
import com.example.cineai.util.CinemoraNotificationHelper

private val SapphirePrimary = Color(0xFF0066FF)
private val SapphireCyan = Color(0xFF38BDF8)
private val DarkCardBg = Color(0xFF0C0F17)
private val DarkBorder = Color(0xFF1E293B)

@Composable
fun DrivePremiereQuotaDialog(
    film: Film,
    onExploreOtherFilms: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isReminderScheduled by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.94f))
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = DarkCardBg),
            border = BorderStroke(
                width = 1.5.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        SapphireCyan.copy(alpha = 0.8f),
                        SapphirePrimary.copy(alpha = 0.5f),
                        DarkBorder
                    )
                )
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 24.dp),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Top Tag Badge
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(SapphirePrimary.copy(alpha = 0.15f))
                        .border(1.dp, SapphireCyan.copy(alpha = 0.4f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = SapphireCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "PREMIERE CAPACITY REACHED",
                            color = SapphireCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }
                }

                // Cinematic Glowing Icon
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    SapphirePrimary.copy(alpha = 0.35f),
                                    Color.Transparent
                                )
                            )
                        )
                        .border(1.5.dp, SapphirePrimary.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }

                // Headline
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Screening Resumes in 24 Hours",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = film.title.ifBlank { "Exclusive Premiere" },
                        color = SapphireCyan,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }

                // High-End Persuasive Cinema Body
                Surface(
                    color = Color(0xFF131824),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, DarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = SapphireCyan,
                                modifier = Modifier
                                    .size(20.dp)
                                    .padding(top = 2.dp)
                            )
                            Text(
                                text = "This film is currently experiencing unprecedented cinema traffic across our network. Due to massive audience demand, Google Drive streaming bandwidth has reached its daily limit for this release.",
                                color = CineTextSecondary,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                        }

                        Divider(color = DarkBorder.copy(alpha = 0.6f), thickness = 0.5.dp)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = SapphireCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Your screening pass is reserved. High-speed playback will reopen in 24 hours. In the meantime, explore our other trending indie masterpieces!",
                                color = CineTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Action Buttons
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Primary: Browse other films
                    Button(
                        onClick = onExploreOtherFilms,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SapphirePrimary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Explore Other Trending Films",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    // Secondary: Remind me tomorrow
                    OutlinedButton(
                        onClick = {
                            if (!isReminderScheduled) {
                                isReminderScheduled = true
                                CinemoraNotificationHelper.scheduleScreeningReminder(context, film.title)
                            }
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isReminderScheduled) SapphireCyan else SapphirePrimary.copy(alpha = 0.6f)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isReminderScheduled) SapphirePrimary.copy(alpha = 0.1f) else Color.Transparent,
                            contentColor = if (isReminderScheduled) SapphireCyan else Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isReminderScheduled) Icons.Rounded.Check else Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (isReminderScheduled) SapphireCyan else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isReminderScheduled) "✓ Reminder Scheduled for Tomorrow" else "Remind Me in 24 Hours",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
