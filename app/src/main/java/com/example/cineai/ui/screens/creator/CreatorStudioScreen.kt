package com.example.cineai.ui.screens.creator

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.Image
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.cineai.R
import com.example.cineai.data.CineContainer
import com.example.cineai.data.model.*
import com.example.cineai.theme.*
import com.example.cineai.ui.components.EmptyStateView
import com.example.cineai.util.NumberFormatUtils
import com.example.cineai.util.PassImageGenerator
import kotlinx.coroutines.launch

@Composable
fun CreatorStudioScreen(
    onFilmClick: (Film) -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val authRepo = CineContainer.authRepository
    val filmRepo = CineContainer.filmRepository
    val interactionRepo = CineContainer.interactionRepository
    val context = LocalContext.current

    val currentUser by authRepo.currentUser.collectAsState()
    val allFilms by filmRepo.films.collectAsState()
    val myFilms = remember(allFilms, currentUser) {
        currentUser?.let { filmRepo.getCreatorFilms(it.uid) } ?: emptyList()
    }

    var showSubmissionForm by remember { mutableStateOf(false) }
    var submissionSuccessMessage by remember { mutableStateOf<String?>(null) }

    // Aggregate statistics
    val totalViews = remember(myFilms) { myFilms.sumOf { it.viewsCount } }
    val totalLikes = remember(myFilms) { myFilms.sumOf { it.likesCount } }
    val totalDurationMin = remember(myFilms) { myFilms.sumOf { it.durationSeconds } / 60 }
    val publishedCount = remember(myFilms) { myFilms.count { it.status == FilmStatus.APPROVED } }
    val followersCount = (currentUser?.followersCount ?: 0L).coerceAtLeast(currentUser?.referralCount ?: 0L)
    val creatorBadge = remember(followersCount, totalViews) { BadgeUtils.getCreatorBadge(followersCount, totalViews) }
    val milestoneInfo = remember(followersCount, totalViews) { BadgeUtils.getCreatorMilestone(followersCount, totalViews) }

    if (showSubmissionForm) {
        FilmSubmissionForm(
            creator = currentUser ?: return,
            onDismiss = { showSubmissionForm = false },
            onSubmit = { newFilm ->
                coroutineScope.launch {
                    filmRepo.submitFilm(newFilm)
                    showSubmissionForm = false
                    submissionSuccessMessage = "Film submitted for moderation review!"
                }
            }
        )
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CineBackground),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        // Studio Header
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CineSurface)
                    .statusBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(currentUser?.avatarUrl?.ifBlank { null } ?: R.drawable.ic_default_avatar)
                                .placeholder(R.drawable.ic_default_avatar)
                                .error(R.drawable.ic_default_avatar)
                                .crossfade(true)
                                .build(),
                            contentDescription = currentUser?.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = currentUser?.displayName ?: "Creator Studio",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Surface(
                                    color = CinemaGold.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = "CREATOR",
                                        color = CinemaGold,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                                Surface(
                                    color = creatorBadge.badgeColor.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = creatorBadge.icon,
                                            contentDescription = null,
                                            tint = creatorBadge.badgeColor,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = creatorBadge.title,
                                            color = creatorBadge.badgeColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Creator Studio • Audience & Film Insights",
                                color = CineTextMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Message Banner
                if (submissionSuccessMessage != null) {
                    Surface(
                        color = CinemaGold.copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = submissionSuccessMessage ?: "",
                                color = CinemaGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    submissionSuccessMessage = null
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = CinemaNeonCyan, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // CTA: Submit Film Button
                Button(
                    onClick = { showSubmissionForm = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinemaElectricBlue,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.creator_submit_film_btn),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Spotlight Promotion Card (Creator Growth & Revenue)
                Surface(
                    color = CinemaGold.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = CinemaGold.copy(alpha = 0.2f),
                            shape = CircleShape,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = CinemaGold,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Spotlight Your Film",
                                color = CinemaGold,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Feature in the top 3 Hero Carousel seen by every viewer.",
                                color = CineTextSecondary,
                                fontSize = 11.sp,
                                lineHeight = 14.sp
                            )
                        }
                        Button(
                            onClick = {
                                try {
                                    val formUrl = "https://forms.gle/hDuioCewsq9TAiWs6"
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(formUrl)).apply {
                                        addCategory(Intent.CATEGORY_BROWSABLE)
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                    context.startActivity(intent)
                                } catch (_: Exception) {}
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CinemaGold,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Request",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Official Cinemora Intro Video Banner (Mandatory for creators)
                Surface(
                    color = CinemaAmber.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CinemaAmber.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SlowMotionVideo,
                                contentDescription = null,
                                tint = CinemaGold,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = "Mandatory Creator Intro Video",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Must be added at 00:00 before uploading film",
                                    color = CineTextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Button(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://drive.google.com/uc?export=download&id=1vrGaVIbb7wstXt5hzVyiXEQ9DR5qU-ph"))
                                context.startActivity(intent)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CinemaGold,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Download", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Notification Snackbar
        if (submissionSuccessMessage != null) {
            item {
                Surface(
                    color = CinemaGreen.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = submissionSuccessMessage ?: "",
                            color = CinemaGreen,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        IconButton(onClick = { submissionSuccessMessage = null }) {
                            Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close", tint = CinemaGreen)
                        }
                    }
                }
            }
        }


        // Studio Analytics Dashboard Grid
        item {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Studio Performance",
                    color = CineTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatCard(
                        title = stringResource(R.string.creator_stat_total_views),
                        value = NumberFormatUtils.formatCompactCount(totalViews),
                        color = CinemaNeonCyan,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = stringResource(R.string.creator_stat_followers),
                        value = currentUser?.formattedFollowers ?: "0",
                        color = CinemaGold,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatCard(
                        title = stringResource(R.string.creator_stat_likes),
                        value = NumberFormatUtils.formatCompactCount(totalLikes),
                        color = CinemaHotPink,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = stringResource(R.string.creator_stat_films),
                        value = "$publishedCount",
                        color = CinemaGreen,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Audience Growth & Badge Milestone Card
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CineSurfaceVariant),
                    border = BorderStroke(1.dp, CineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = creatorBadge.badgeColor.copy(alpha = 0.15f),
                                shape = CircleShape,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = creatorBadge.icon,
                                        contentDescription = null,
                                        tint = creatorBadge.badgeColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Creator Status: ${creatorBadge.title}",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = creatorBadge.description,
                                    color = CineTextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        if (milestoneInfo.nextBadge != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Next Tier: ${milestoneInfo.nextBadge.title}",
                                        color = CinemaGold,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${(milestoneInfo.progressFraction * 100).toInt()}%",
                                        color = CinemaGold,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { milestoneInfo.progressFraction },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                    color = CinemaGold,
                                    trackColor = CineSurfaceHigh
                                )
                                Text(
                                    text = "${milestoneInfo.followersRemaining} more followers or ${milestoneInfo.viewsRemaining} views to unlock ${milestoneInfo.nextBadge.title}",
                                    color = CineTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CineSurfaceHigh, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.ConfirmationNumber, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Your official Filmmaker Pass is active and ready to share from your Profile.",
                                color = CineTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // Submissions Queue Header
        item {
            Text(
                text = stringResource(R.string.creator_submissions_title),
                color = CineTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        // Submissions List
        if (myFilms.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.VideoLibrary,
                    title = "No Submissions Yet",
                    subtitle = "Submit your first film to start building your audience.",
                    actionButtonText = stringResource(R.string.creator_submit_film_btn),
                    onActionClick = { showSubmissionForm = true }
                )
            }
        } else {
            items(myFilms, key = { it.id }) { film ->
                SubmissionStatusCard(
                    film = film,
                    onClick = { onFilmClick(film) }
                )
            }
        }

        // Director's Box Office Growth Playbook
        item {
            DirectorGrowthPlaybookCard()
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CineSurfaceVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text = title, color = CineTextSecondary, fontSize = 12.sp)
            Text(text = value, color = color, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}


@Composable
fun SubmissionStatusCard(
    film: Film,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CineSurfaceVariant),
        border = BorderStroke(1.dp, if (film.isVerified) CinemaGold.copy(alpha = 0.5f) else CineBorder),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = film.title,
                        color = CineTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (film.isVerified) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Verified Indie",
                            tint = CinemaGold,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Status Pill
                val (statusColor, statusText) = when (film.status) {
                    FilmStatus.PENDING -> CinemaAmber to stringResource(R.string.creator_status_pending)
                    FilmStatus.APPROVED -> CinemaGreen to stringResource(R.string.creator_status_approved)
                    FilmStatus.REJECTED -> CinemaRed to stringResource(R.string.creator_status_rejected)
                }

                Surface(
                    color = statusColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = statusText,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "${film.genre} • ${film.formattedDuration} • ${film.viewsCount} views",
                color = CineTextMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Rejection reason if rejected
            if (film.status == FilmStatus.REJECTED && !film.rejectionReason.isNullOrBlank()) {
                Surface(
                    color = CinemaRed.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = CinemaRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Reason: ${film.rejectionReason}",
                            color = CinemaRed,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FilmSubmissionForm(
    creator: UserProfile,
    onDismiss: () -> Unit,
    onSubmit: (Film) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var productionType by remember { mutableStateOf("Indie Film") }
    var isAiGenerated by remember { mutableStateOf(false) }
    var selectedGenre by remember { mutableStateOf("Sci-Fi") }
    var contentRating by remember { mutableStateOf("U/A 13+") }
    val contentRatings = listOf("U", "U/A 7+", "U/A 13+", "U/A 16+", "A")
    val availableContentWarnings = listOf("Violence", "Horror", "Strong Language", "Mature Themes")
    var selectedWarnings by remember { mutableStateOf(setOf<String>()) }
    var copyrightOwnerConfirmed by remember { mutableStateOf(false) }
    var musicLicenseConfirmed by remember { mutableStateOf(false) }
    var platformLicenseConfirmed by remember { mutableStateOf(false) }
    var language by remember { mutableStateOf("English") }
    var customLanguage by remember { mutableStateOf("") }
    var durationHoursStr by remember { mutableStateOf("") }
    var durationMinutesStr by remember { mutableStateOf("") }
    var durationSecondsStr by remember { mutableStateOf("") }
    var thumbnailUrl by remember { mutableStateOf("") }
    var bannerUrl by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf("") }

    // Mandatory declarations
    var dec1 by remember { mutableStateOf(false) }
    var dec2 by remember { mutableStateOf(false) }
    var dec3 by remember { mutableStateOf(false) }
    var introConfirmed by remember { mutableStateOf(false) }

    val formSheetContext = LocalContext.current

    var validationError by remember { mutableStateOf<String?>(null) }
    var show24hConfirmationModal by remember { mutableStateOf(false) }
    var preparedFilm by remember { mutableStateOf<Film?>(null) }

    val productionCategories = listOf(
        "Indie Film", "Feature Film", "Short Film",
        "AI Cinema", "Animation", "Documentary"
    )

    val worldGenres = listOf(
        "Sci-Fi", "Action", "Drama", "Comedy", "Thriller", "Horror",
        "Fantasy", "Animation", "Cyberpunk", "Romance", "Mystery",
        "Documentary", "Adventure", "Crime", "Anime", "Experimental",
        "Dystopian", "Neo-Noir", "Historical", "Musical", "Psychological",
        "Indian Cinema", "Short Film"
    )

    val popularLanguages = listOf(
        "English", "Hindi", "Spanish", "Japanese", "Korean", "French",
        "German", "Mandarin", "Telugu", "Tamil", "Malayalam", "Kannada",
        "Bengali", "Arabic", "Portuguese", "Italian", "Russian"
    )

    val calculatedTotalSeconds = remember(durationHoursStr, durationMinutesStr, durationSecondsStr) {
        val hrs = durationHoursStr.toIntOrNull() ?: 0
        val mins = durationMinutesStr.toIntOrNull() ?: 0
        val secs = durationSecondsStr.toIntOrNull() ?: 0
        (hrs * 3600) + (mins * 60) + secs
    }

    val isDriveValid = remember(videoUrl) {
        com.example.cineai.player.VideoResolver.isGoogleDriveUrl(videoUrl)
    }

    val isDriveThumbnail = remember(thumbnailUrl) {
        com.example.cineai.player.VideoResolver.isGoogleDriveUrl(thumbnailUrl)
    }

    val isDriveBanner = remember(bannerUrl) {
        com.example.cineai.player.VideoResolver.isGoogleDriveUrl(bannerUrl)
    }

    // 24-Hour Review Confirmation Dialog
    if (show24hConfirmationModal) {
        AlertDialog(
            onDismissRequest = {
                show24hConfirmationModal = false
                preparedFilm?.let { onSubmit(it) }
            },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = CinemaGold,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "Film Submitted for Review",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Your film has been successfully queued for moderation.",
                        color = CinemaGold,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Our curation team will review and verify your film within 24 hours. Once approved, it will immediately be live on Cinemora feeds for viewers across the globe.",
                        color = CineTextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        show24hConfirmationModal = false
                        preparedFilm?.let { onSubmit(it) }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinemaGold,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Understood", fontWeight = FontWeight.Bold)
                }
            },
            containerColor = CineSurfaceVariant,
            shape = RoundedCornerShape(16.dp)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CineBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 90.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Form Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onDismiss) {
                Icon(imageVector = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
                text = stringResource(R.string.form_submit_title),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(48.dp))
        }

        if (validationError != null) {
            Surface(
                color = CinemaRed.copy(alpha = 0.2f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = validationError ?: "",
                    color = CinemaRed,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Title (Max 60 characters for clean grid alignment across all devices)
        OutlinedTextField(
            value = title,
            onValueChange = {
                if (it.length <= 60) title = it
            },
            label = { Text("Film Title *") },
            placeholder = { Text("Enter film title (max 60 characters)") },
            supportingText = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = "${title.length}/60",
                        color = if (title.length >= 55) CinemaAmber else CineTextMuted,
                        fontSize = 11.sp
                    )
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CinemaGold,
                unfocusedBorderColor = CineBorder,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            )
        )

        // Description / Synopsis (500-Character Cinematic Storyline Limit)
        OutlinedTextField(
            value = description,
            onValueChange = {
                if (it.length <= 500) description = it
            },
            label = { Text("Film Synopsis / Storyline *") },
            placeholder = { Text("Describe the premise, theme, and cinematic narrative (max 500 characters)") },
            supportingText = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = "${description.length}/500",
                        color = if (description.length >= 480) CinemaAmber else CineTextMuted,
                        fontSize = 11.sp
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().height(120.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CinemaGold,
                unfocusedBorderColor = CineBorder,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            )
        )

        // Production Category Selection (Universal Cinema)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = "Production Category *", color = CineTextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(productionCategories) { cat ->
                    FilterChip(
                        selected = (productionType == cat),
                        onClick = {
                            productionType = cat
                            if (cat == "AI Cinema") isAiGenerated = true
                        },
                        label = { Text(cat, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CineSurfaceVariant,
                            labelColor = CineTextSecondary,
                            selectedContainerColor = CinemaGold,
                            selectedLabelColor = Color.Black
                        )
                    )
                }
            }
        }

        // AI Cinema Mode Toggle Card
        Card(
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = CineSurfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI-Assisted or AI-Generated Production",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Enable if your production uses generative AI models, avatars, or AI visuals.",
                        color = CineTextMuted,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
                Switch(
                    checked = isAiGenerated,
                    onCheckedChange = { isAiGenerated = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = CinemaGold,
                        uncheckedThumbColor = CineTextMuted,
                        uncheckedTrackColor = CineSurfaceHigh
                    )
                )
            }
        }

        // World Cinema Genre Selection (Single Primary Genre)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "Film Genre *", color = CineTextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = selectedGenre,
                    color = CinemaGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(worldGenres) { g ->
                    val isSelected = (selectedGenre == g)
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedGenre = g
                        },
                        label = { Text(g, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CineSurfaceVariant,
                            labelColor = CineTextSecondary,
                            selectedContainerColor = CinemaGold,
                            selectedLabelColor = Color.Black
                        )
                    )
                }
            }
        }

        // Content / Age Rating Selection
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = "Content / Age Rating *", color = CineTextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(text = "(CineMora Guidelines)", color = CineTextMuted, fontSize = 10.sp)
            }
            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(contentRatings) { cr ->
                    FilterChip(
                        selected = (contentRating == cr),
                        onClick = {
                            contentRating = cr
                            if (cr != "A") {
                                selectedWarnings = emptySet()
                            }
                        },
                        label = { Text(cr, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CineSurfaceVariant,
                            labelColor = CineTextSecondary,
                            selectedContainerColor = CinemaGold,
                            selectedLabelColor = Color.Black
                        )
                    )
                }
            }

            // Content Warnings Multi-Select ONLY shown for 'A' (Adult 18+) classified films
            if (contentRating == "A") {
                Text(
                    text = "Content Warnings for 'A' Content (Violence, Horror, Strong Language, Mature Themes)",
                    color = CinemaAmber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 4.dp)
                )
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(availableContentWarnings) { cw ->
                        val isSelected = selectedWarnings.contains(cw)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedWarnings = if (isSelected) selectedWarnings - cw else selectedWarnings + cw
                            },
                            label = { Text(cw, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CineSurfaceVariant,
                                labelColor = CineTextSecondary,
                                selectedContainerColor = CinemaAmber,
                                selectedLabelColor = Color.Black
                            )
                        )
                    }
                }
            }
        }

        // Language Selection
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = "Audio / Spoken Language *", color = CineTextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(popularLanguages) { lang ->
                    FilterChip(
                        selected = (language == lang),
                        onClick = {
                            language = lang
                            customLanguage = ""
                        },
                        label = { Text(lang, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CineSurfaceVariant,
                            labelColor = CineTextSecondary,
                            selectedContainerColor = CinemaGold,
                            selectedLabelColor = Color.Black
                        )
                    )
                }
            }
            OutlinedTextField(
                value = customLanguage,
                onValueChange = {
                    customLanguage = it
                    if (it.isNotBlank()) language = it.trim()
                },
                label = { Text("Or Type Custom Language") },
                placeholder = { Text("e.g. Marathi, Punjabi, Turkish") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CinemaGold,
                    unfocusedBorderColor = CineBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )
        }

        // Exact Duration Inputs (Hours, Minutes & Seconds)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = "Exact Duration (Hours, Minutes, Seconds) *", color = CineTextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = durationHoursStr,
                    onValueChange = { durationHoursStr = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text("Hours") },
                    placeholder = { Text("0") },
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CinemaGold,
                        unfocusedBorderColor = CineBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )

                OutlinedTextField(
                    value = durationMinutesStr,
                    onValueChange = { durationMinutesStr = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("Minutes") },
                    placeholder = { Text("e.g. 15") },
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CinemaGold,
                        unfocusedBorderColor = CineBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )

                OutlinedTextField(
                    value = durationSecondsStr,
                    onValueChange = { durationSecondsStr = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text("Seconds") },
                    placeholder = { Text("e.g. 30") },
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CinemaGold,
                        unfocusedBorderColor = CineBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
            }

            if (calculatedTotalSeconds > 0) {
                val hrs = calculatedTotalSeconds / 3600
                val mins = (calculatedTotalSeconds % 3600) / 60
                val secs = calculatedTotalSeconds % 60
                val displayStr = if (hrs > 0) "${hrs}h ${mins}m ${secs}s" else "${mins}m ${secs}s"
                Text(
                    text = "✓ Runtime: $displayStr ($calculatedTotalSeconds seconds total)",
                    color = CinemaGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Vertical Poster Thumbnail (Portrait 2:3 - Discover & Lists)
        OutlinedTextField(
            value = thumbnailUrl,
            onValueChange = { thumbnailUrl = it },
            label = { Text("Vertical Poster Thumbnail * (Portrait 2:3 - Google Drive)") },
            placeholder = { Text("https://drive.google.com/file/d/...") },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = if (thumbnailUrl.isNotBlank() && !isDriveThumbnail) CinemaRed else CinemaGold,
                unfocusedBorderColor = if (thumbnailUrl.isNotBlank() && !isDriveThumbnail) CinemaRed else CineBorder,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            )
        )

        // Real-Time Google Drive Thumbnail Feedback Card
        if (thumbnailUrl.isNotBlank()) {
            if (isDriveThumbnail) {
                Surface(
                    color = CinemaGreen.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = CinemaGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Valid Google Drive Thumbnail Verified",
                                color = CinemaGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Will stream seamlessly as cinematic poster. Ensure sharing is set to 'Anyone with the link can view'.",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            } else {
                Surface(
                    color = CinemaRed.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = CinemaRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Only Google Drive Links Are Supported",
                                color = CinemaRed,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Please paste an image link from Google Drive (e.g. drive.google.com/file/d/... or sharing link).",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }
        }

        // Landscape Banner Thumbnail (16:9 - Hero Spotlight) - COMPULSORY *
        OutlinedTextField(
            value = bannerUrl,
            onValueChange = { bannerUrl = it },
            label = { Text("Landscape Banner Link * (16:9 - Google Drive)") },
            placeholder = { Text("https://drive.google.com/file/d/...") },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = if (bannerUrl.isNotBlank() && !isDriveBanner) CinemaRed else CinemaGold,
                unfocusedBorderColor = if (bannerUrl.isNotBlank() && !isDriveBanner) CinemaRed else CineBorder,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            )
        )

        // Real-Time Google Drive Landscape Banner Feedback Card
        if (bannerUrl.isNotBlank()) {
            if (isDriveBanner) {
                Surface(
                    color = CinemaGreen.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = CinemaGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Valid Google Drive Landscape Banner Verified",
                                color = CinemaGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Will stream as spotlight banner across hero cinema rows. Ensure link sharing is active.",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            } else {
                Surface(
                    color = CinemaRed.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = CinemaRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Only Google Drive Links Are Supported",
                                color = CinemaRed,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Please paste an image link from Google Drive for the landscape banner.",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }
        }

        // Mandatory Official Cinemora Intro Video Card
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = CineSurfaceVariant),
            border = BorderStroke(1.5.dp, CinemaAmber),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MovieFilter,
                            contentDescription = null,
                            tint = CinemaGold,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.intro_video_card_title),
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        color = CinemaRed.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.intro_video_card_badge),
                            color = CinemaRed,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.intro_video_card_desc),
                    color = CineTextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )

                // 1-Click Direct Download Button (Direct to device)
                Button(
                    onClick = {
                        val downloadUrl = "https://drive.google.com/uc?export=download&id=1vrGaVIbb7wstXt5hzVyiXEQ9DR5qU-ph"
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl))
                        formSheetContext.startActivity(intent)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinemaGold,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.intro_video_download_btn),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Strict Google Drive Video URL
        OutlinedTextField(
            value = videoUrl,
            onValueChange = { input -> videoUrl = input },
            label = { Text("Google Drive Video Link * (Only Drive Links Supported)") },
            placeholder = { Text("https://drive.google.com/file/d/...") },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = if (videoUrl.isNotBlank() && !isDriveValid) CinemaRed else CinemaGold,
                unfocusedBorderColor = if (videoUrl.isNotBlank() && !isDriveValid) CinemaRed else CineBorder,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            )
        )

        // Real-Time Google Drive Link Validation Card
        if (videoUrl.isNotBlank()) {
            if (isDriveValid) {
                Surface(
                    color = CinemaGreen.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = CinemaGreen, modifier = Modifier.size(18.dp))
                        Column {
                            Text(
                                text = "Valid Google Drive Link Verified",
                                color = CinemaGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Will stream seamlessly on Cinemora Cinema Engine. Please ensure Google Drive sharing is set to 'Anyone with the link can view'.",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            } else {
                Surface(
                    color = CinemaRed.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = CinemaRed, modifier = Modifier.size(18.dp))
                        Column {
                            Text(
                                text = "Only Google Drive Links Are Supported",
                                color = CinemaRed,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Please paste a link from Google Drive (e.g. drive.google.com/file/d/... or sharing link).",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }
        }

        // Mandatory Confirmations (Legal & Transparency)
        Text(
            text = "Mandatory Creator Declarations:",
            color = CinemaGold,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 8.dp)
        )

        val isAiFilm = isAiGenerated || productionType == "AI Cinema"

        DeclarationCheckbox(
            text = stringResource(R.string.intro_video_declaration),
            checked = introConfirmed,
            onCheckedChange = { introConfirmed = it }
        )
        DeclarationCheckbox(
            text = stringResource(R.string.declaration_1),
            checked = dec1,
            onCheckedChange = { dec1 = it }
        )
        DeclarationCheckbox(
            text = stringResource(R.string.declaration_2),
            checked = dec2,
            onCheckedChange = { dec2 = it }
        )
        DeclarationCheckbox(
            text = "Filmmaker Warranty (*): I confirm that I am the author/owner or authorized rights holder of this film with full permission to submit and stream it on CineMora.",
            checked = copyrightOwnerConfirmed,
            onCheckedChange = { copyrightOwnerConfirmed = it }
        )
        DeclarationCheckbox(
            text = "Music & Media Permissions (*): I confirm that all background scores, soundtracks, voiceovers, and visual assets are originally created, properly licensed, in the public domain, or used with explicit rights.",
            checked = musicLicenseConfirmed,
            onCheckedChange = { musicLicenseConfirmed = it }
        )
        DeclarationCheckbox(
            text = "Platform License Grant (*): I grant CineMora a non-exclusive, worldwide, royalty-free license to stream and showcase this film while retaining 100% intellectual property ownership.",
            checked = platformLicenseConfirmed,
            onCheckedChange = { platformLicenseConfirmed = it }
        )
        if (isAiFilm) {
            DeclarationCheckbox(
                text = stringResource(R.string.declaration_3),
                checked = dec3,
                onCheckedChange = { dec3 = it }
            )
        }

        // Real-time error display above Submit button
        if (validationError != null) {
            Surface(
                color = CinemaRed.copy(alpha = 0.2f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, CinemaRed),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = CinemaRed,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = validationError ?: "",
                        color = CinemaRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Submit Action Button
        Button(
            onClick = {
                if (title.isBlank()) {
                    validationError = "Film Title is compulsory (*). Please provide a title."
                    return@Button
                }
                if (title.trim().length > 60) {
                    validationError = "Film title must not exceed 60 characters for optimal display across all devices."
                    return@Button
                }
                if (description.isBlank()) {
                    validationError = "Film Synopsis / Storyline is compulsory (*). Please provide a description."
                    return@Button
                }
                if (description.trim().length > 500) {
                    validationError = "Film synopsis must not exceed 500 characters."
                    return@Button
                }
                if (calculatedTotalSeconds <= 0) {
                    validationError = "Exact Runtime Duration is compulsory (*). Please specify hours, minutes, or seconds."
                    return@Button
                }
                if (thumbnailUrl.isBlank()) {
                    validationError = "Vertical Poster Thumbnail Link is compulsory (*). Please provide a Google Drive image link."
                    return@Button
                }
                if (!isDriveThumbnail) {
                    validationError = "Only Google Drive links are supported for the vertical poster thumbnail (*). Please paste a valid Google Drive link."
                    return@Button
                }
                if (bannerUrl.isBlank()) {
                    validationError = "Landscape Banner Link is compulsory (*). Please provide a 16:9 Google Drive banner link."
                    return@Button
                }
                if (!isDriveBanner) {
                    validationError = "Only Google Drive links are supported for the landscape banner (*). Please paste a valid Google Drive link."
                    return@Button
                }
                if (videoUrl.isBlank()) {
                    validationError = "Google Drive Video Link is compulsory (*). Please provide your film video link."
                    return@Button
                }
                if (!isDriveValid) {
                    validationError = "Only Google Drive video links are supported (*). Please paste a valid Google Drive link."
                    return@Button
                }
                if (!introConfirmed) {
                    validationError = "Mandatory (*): You must attach the official Cinemora Intro video at the beginning of your film and check the confirmation."
                    return@Button
                }
                if (!dec1 || !dec2) {
                    validationError = "Mandatory (*): You must accept all copyright & guidelines declarations before submitting."
                    return@Button
                }
                if (!copyrightOwnerConfirmed || !musicLicenseConfirmed || !platformLicenseConfirmed) {
                    validationError = "Mandatory (*): You must accept all three Filmmaker Copyright & Licensing declarations."
                    return@Button
                }
                if (isAiFilm && !dec3) {
                    validationError = "Mandatory (*): Please accept the AI Cinema transparency declaration for AI-assisted productions."
                    return@Button
                }
                if (selectedGenre.isBlank()) {
                    validationError = "Film Genre is compulsory (*). Please select a genre."
                    return@Button
                }
                validationError = null
                val finalLanguage = if (customLanguage.isNotBlank()) customLanguage.trim() else language
                val newFilm = Film(
                    title = title.trim(),
                    description = description.trim(),
                    genre = selectedGenre.ifBlank { "Sci-Fi" },
                    language = finalLanguage,
                    productionType = productionType,
                    durationSeconds = calculatedTotalSeconds,
                    thumbnailUrl = com.example.cineai.player.VideoResolver.resolveImageUrl(thumbnailUrl.trim()),
                    bannerUrl = com.example.cineai.player.VideoResolver.resolveImageUrl(bannerUrl.trim()),
                    videoUrl = videoUrl.trim(),
                    videoSourceType = VideoSourceType.GOOGLE_DRIVE,
                    creatorId = creator.uid,
                    creatorName = creator.displayName,
                    creatorAvatarUrl = creator.avatarUrl,
                    isAiGenerated = isAiGenerated,
                    aiToolsUsed = emptyList(),
                    aiPromptNotes = "",
                    copyrightConfirmed = true,
                    contentRating = contentRating,
                    contentWarnings = selectedWarnings.toList(),
                    isCopyrightOwnerConfirmed = copyrightOwnerConfirmed,
                    hasMusicLicensingRights = musicLicenseConfirmed,
                    status = FilmStatus.PENDING
                )
                preparedFilm = newFilm
                show24hConfirmationModal = true
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = CinemaGold,
                contentColor = Color.Black
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        ) {
            Text(
                text = stringResource(R.string.form_submit_action),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun DeclarationCheckbox(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = CinemaGold,
                checkmarkColor = Color.Black,
                uncheckedColor = CineBorder
            )
        )
        Text(
            text = text,
            color = CineTextPrimary,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 6.dp)
        )
    }
}


@Composable
fun DirectorGrowthPlaybookCard() {
    Surface(
        color = CineSurfaceVariant,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = CinemaNeonCyan.copy(alpha = 0.15f),
                    shape = CircleShape,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = CinemaNeonCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "Director's Box Office Playbook",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Festival tactics to maximize views & followers",
                        color = CinemaNeonCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Text(
                text = "Great filmmaking deserves an active audience. Apply these four proven indie distribution rules to accelerate your Cinemora ranking:",
                color = CineTextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )

            // Playbook Item 1
            PlaybookTacticItem(
                number = "01",
                title = "The 10-Second Hook Rule",
                description = "82% of digital cineastes decide within 10 seconds. Jump straight into conflict, suspense, or powerful visual imagery before showing slow title cards."
            )

            // Playbook Item 2
            PlaybookTacticItem(
                number = "02",
                title = "16:9 Contrast Thumbnail Artwork",
                description = "Posters with high-contrast emotional human faces and legible bold titles receive 3.2x higher click-throughs on Cinemora's main feeds."
            )

            // Playbook Item 3
            PlaybookTacticItem(
                number = "03",
                title = "Share Your Digital Filmmaker Pass",
                description = "Generate your exclusive VIP pass from your Profile screen and share it on Instagram, WhatsApp, and Reddit to convert your social circle into viewers."
            )

            // Playbook Item 4
            PlaybookTacticItem(
                number = "04",
                title = "Reply to Every Review & Cineaste",
                description = "Cinemora's recommendation engine measures discussion velocity. Answering cineaste comments pushes your title directly into Trending Now."
            )
        }
    }
}

@Composable
fun PlaybookTacticItem(
    number: String,
    title: String,
    description: String
) {
    Surface(
        color = CineSurfaceHigh,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = number,
                color = CinemaNeonCyan,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = description,
                    color = CineTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }
    }
}


