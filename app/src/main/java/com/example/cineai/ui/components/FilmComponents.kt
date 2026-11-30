package com.example.cineai.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.cineai.R
import com.example.cineai.data.model.Film
import com.example.cineai.theme.*

@Composable
fun HeroFilmCard(
    film: Film,
    onWatchClick: (Film) -> Unit,
    onFilmClick: (Film) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(420.dp)
            .clickable { onFilmClick(film) }
    ) {
        val context = LocalContext.current
        val heroImageRequest = remember(film.resolvedBannerUrl) {
            ImageRequest.Builder(context)
                .data(film.resolvedBannerUrl)
                .size(1080, 720)
                .precision(Precision.INEXACT)
                .crossfade(200)
                .build()
        }
        // High-res backdrop (Landscape Banner with fallback to poster)
        AsyncImage(
            model = heroImageRequest,
            contentDescription = film.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Cinematic Vignette Gradient Overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            CineBackground.copy(alpha = 0.5f),
                            CineBackground.copy(alpha = 0.95f),
                            CineBackground
                        ),
                        startY = 100f
                    )
                )
        )

        // Hero Info Overlay
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Clean Spotlight Badge
            Surface(
                color = if (film.boostPriority >= 3) CinemaElectricBlue else CinemaNeonCyan,
                shape = RoundedCornerShape(6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (film.boostPriority >= 3) Color.White else Color.Black,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (film.boostPriority >= 3) "DIRECTOR SPOTLIGHT PREMIERE" else "FESTIVAL SPOTLIGHT",
                        color = if (film.boostPriority >= 3) Color.White else Color.Black,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                }
            }

            // Title
            Text(
                text = film.title,
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Minimalist Meta Line (Genre • Duration • Release Year)
            Text(
                text = "${film.genre}  •  ${film.formattedDuration}  •  ${film.formattedReleaseYear}",
                color = CinemaNeonCyan,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )

            // Action Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { onWatchClick(film) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinemaElectricBlue,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.btn_watch_film),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                OutlinedButton(
                    onClick = { onFilmClick(film) },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = CineTextPrimary
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Details", fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun CinematicFilmCard(
    film: Film,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.width(160.dp)
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CineSurfaceVariant)
    ) {
        Column {
            // Poster Box - Clean, vertical (2:3 aspect ratio), artwork unobstructed
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
            ) {
                val context = LocalContext.current
                val cardImageRequest = remember(film.resolvedThumbnailUrl) {
                    ImageRequest.Builder(context)
                        .data(film.resolvedThumbnailUrl)
                        .size(360, 540)
                        .precision(Precision.INEXACT)
                        .crossfade(150)
                        .build()
                }
                AsyncImage(
                    model = cardImageRequest,
                    contentDescription = film.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Verified Indie / Spotlight Overlay Badge
                if (film.isVerified || film.boostPriority > 0) {
                    Surface(
                        color = if (film.boostPriority >= 3) CinemaElectricBlue else CineSurface.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(bottomStart = 8.dp),
                        border = if (film.boostPriority >= 3) null else BorderStroke(0.5.dp, CinemaNeonCyan.copy(alpha = 0.6f)),
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Verified Indie",
                                tint = if (film.boostPriority >= 3) Color.White else CinemaNeonCyan,
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = if (film.boostPriority >= 3) "SPOTLIGHT" else "VERIFIED",
                                color = if (film.boostPriority >= 3) Color.White else CinemaNeonCyan,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            // Info Content underneath the clean poster
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = film.title,
                        color = CineTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (film.isVerified) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Verified",
                            tint = CinemaNeonCyan,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }

                Text(
                    text = "${film.genre} • ${film.formattedDuration} • ${film.formattedReleaseYear}",
                    color = CineTextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    onSeeAllClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = CineTextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )

        if (onSeeAllClick != null) {
            TextButton(
                onClick = onSeeAllClick,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text(
                    text = stringResource(R.string.btn_explore),
                    color = CinemaGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun EmptyStateView(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionButtonText: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CineTextMuted,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = title,
                color = CineTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = CineTextMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
            if (actionButtonText != null && onActionClick != null) {
                Button(
                    onClick = onActionClick,
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaGold, contentColor = Color.Black),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Text(actionButtonText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}
