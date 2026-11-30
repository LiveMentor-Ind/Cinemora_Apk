package com.example.cineai.ui.screens.film

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import com.example.cineai.R
import com.example.cineai.data.CineContainer
import com.example.cineai.data.model.Film
import com.example.cineai.data.model.ReportTargetType
import com.example.cineai.theme.*
import com.example.cineai.ui.components.ReportDialog
import com.example.cineai.util.FilmTicketGenerator
import kotlinx.coroutines.launch

@Composable
fun FilmDetailsScreen(
    filmId: String,
    autoPlayImmediately: Boolean = false,
    onBackClick: () -> Unit,
    onCreatorClick: (String) -> Unit = {},
    onWatchCinema: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val filmRepo = CineContainer.filmRepository
    val interactionRepo = CineContainer.interactionRepository
    val authRepo = CineContainer.authRepository
    val qualifiedViewManager = CineContainer.qualifiedViewManager

    val currentUser by authRepo.currentUser.collectAsState()
    val films by filmRepo.films.collectAsState()
    val film = remember(films, filmId) { filmRepo.getFilmById(filmId) }

    var showReportDialog by remember { mutableStateOf(false) }
    var showAgeGateDialog by remember { mutableStateOf(false) }
    var showClassificationInfoDialog by remember { mutableStateOf(false) }
    var commentText by remember { mutableStateOf("") }

    val filmLikesCounts by interactionRepo.filmLikesCounts.collectAsState()
    val allFilmRatings by interactionRepo.allFilmRatings.collectAsState()
    val filmViewsCounts by interactionRepo.filmViewsCounts.collectAsState()

    val liveLikesCount = remember(film, filmLikesCounts) {
        film?.let { interactionRepo.getFilmLikeCount(it.id, it.likesCount) } ?: 0L
    }
    val liveViewsCount = remember(film, filmViewsCounts) {
        film?.let { interactionRepo.getFilmViewsCount(it.id, it.viewsCount) } ?: 0L
    }
    val liveRatingScore = remember(film, allFilmRatings) {
        film?.let { interactionRepo.getFilmRatingScore(it.id, it.ratingAverage) } ?: 0.0
    }
    val liveRatingsCount = remember(film, allFilmRatings) {
        film?.let { interactionRepo.getFilmRatingsCount(it.id, it.ratingsCount) } ?: 0
    }

    val handleWatchFilm: () -> Unit = {
        film?.let { f ->
            if (currentUser != null && (currentUser?.age ?: 0) > 0 && !f.isUserAgeEligible(currentUser?.age ?: 0)) {
                showAgeGateDialog = true
            } else if (f.minAgeRequired >= 18 && (currentUser == null || (currentUser?.age ?: 0) == 0)) {
                showAgeGateDialog = true
            } else {
                qualifiedViewManager.recordViewingEvent(
                    film = f,
                    user = currentUser,
                    elapsedWatchSeconds = 1,
                    totalDurationSeconds = f.durationSeconds
                )
                onWatchCinema(filmId)
            }
        }
    }

    LaunchedEffect(autoPlayImmediately, filmId) {
        if (autoPlayImmediately) {
            handleWatchFilm()
        }
    }

    val userRatings by interactionRepo.userRatings.collectAsState()
    val userRating = remember(userRatings, filmId) { userRatings[filmId] }

    LaunchedEffect(filmId, currentUser?.uid) {
        interactionRepo.loadCommentsForFilm(filmId)
        currentUser?.uid?.let { uid ->
            qualifiedViewManager.syncCooldownFromRemote(uid, filmId)
        }
    }

    val comments by interactionRepo.comments.collectAsState()
    val filmComments = remember(comments, filmId) { interactionRepo.getCommentsForFilm(filmId) }
    val isLiked = remember(filmId, interactionRepo.likedFilmIds.collectAsState().value) {
        interactionRepo.isFilmLiked(filmId)
    }
    val isFollowing = remember(film?.creatorId, interactionRepo.followedCreatorIds.collectAsState().value) {
        film?.creatorId?.let { interactionRepo.isFollowingCreator(it) } ?: false
    }

    val watchHistory by interactionRepo.watchHistoryFilmIds.collectAsState()

    if (film == null) {
        Box(
            modifier = Modifier.fillMaxSize().background(CineBackground),
            contentAlignment = Alignment.Center
        ) {
            Text("Film not found.", color = CineTextMuted)
        }
        return
    }

    // Report Dialog
    if (showReportDialog) {
        ReportDialog(
            targetType = ReportTargetType.FILM,
            targetId = film.id,
            targetTitle = film.title,
            reporterId = currentUser?.uid ?: "anonymous",
            onDismiss = { showReportDialog = false },
            onSubmitReport = { report ->
                coroutineScope.launch {
                    interactionRepo.submitReport(report)
                }
            }
        )
    }



    // Age Gate Restriction Dialog
    if (showAgeGateDialog) {
        AlertDialog(
            onDismissRequest = { showAgeGateDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = CinemaAmber
                    )
                    Text(
                        text = "Age Restricted Content",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "This title is classified as ${film.contentRating} (Recommended age: ${film.minAgeRequired}+).",
                        color = CinemaGold,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (film.contentWarnings.isNotEmpty()) {
                        Text(
                            text = "Content Warnings: ${film.contentWarnings.joinToString(", ")}",
                            color = CineTextPrimary,
                            fontSize = 13.sp
                        )
                    }
                    Text(
                        text = "To access this film, the logged-in user must meet the minimum age requirement. Please verify your age under profile settings.",
                        color = CineTextSecondary,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Note: CineMora content classifications (U, U/A, A) follow CineMora Content & Age Guidelines.",
                        color = CineTextMuted,
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showAgeGateDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaGold, contentColor = Color.Black)
                ) {
                    Text("Understood", fontWeight = FontWeight.Bold)
                }
            },
            containerColor = CineSurfaceHigh
        )
    }

    // Classification Info Dialog
    if (showClassificationInfoDialog) {
        AlertDialog(
            onDismissRequest = { showClassificationInfoDialog = false },
            title = {
                Text(
                    text = "Rating: ${film.contentRating}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "CineMora Content & Age Guidelines:",
                        color = CinemaGold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "• U: Suitable for all audiences.\n" +
                               "• U/A 7+: Suitable for ages 7 and above.\n" +
                               "• U/A 13+: Suitable for teens aged 13 and above.\n" +
                               "• U/A 16+: Suitable for viewers aged 16 and above.\n" +
                               "• A: Restricted to adults (18+ only).",
                        color = CineTextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                    Text(
                        text = "These ratings help viewers discover age-appropriate cinema.",
                        color = CineTextMuted,
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showClassificationInfoDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaGold, contentColor = Color.Black)
                ) {
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            },
            containerColor = CineSurfaceHigh
        )
    }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CineBackground)
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                Text(
                    text = film.title,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                )
                IconButton(onClick = { showReportDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = stringResource(R.string.btn_report),
                        tint = CineTextMuted
                    )
                }
            }
        },
        containerColor = CineBackground
    ) { paddingValues ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
            // 16:9 Cinematic Backdrop Banner with Tap-to-Watch (Netflix & Prime Video Style)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(Color.Black)
                        .clickable { handleWatchFilm() }
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(film.resolvedBannerUrl.ifBlank { film.resolvedThumbnailUrl })
                            .crossfade(true)
                            .build(),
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
                                        Color.Black.copy(alpha = 0.25f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.85f)
                                    )
                                )
                            )
                    )

                    // Centered Play Button Overlay
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .border(1.5.dp, CinemaElectricBlue, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.btn_watch_film),
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }

            // Film Header & Metadata
            item {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Title with Verified / Spotlight Badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = film.title,
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (film.isVerified || film.boostPriority > 0) {
                            Surface(
                                color = if (film.boostPriority >= 3) CinemaElectricBlue else CinemaNeonCyan.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, if (film.boostPriority >= 3) CinemaElectricBlue else CinemaNeonCyan)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = "Verified",
                                        tint = if (film.boostPriority >= 3) Color.White else CinemaNeonCyan,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = if (film.boostPriority >= 3) "SPOTLIGHT PREMIERE" else "VERIFIED INDIE",
                                        color = if (film.boostPriority >= 3) Color.White else CinemaNeonCyan,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }

                    // Primary Meta Row: Language, Duration, Community Rating, Release Date
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Surface(
                            color = CinemaGold.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Translate, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(13.dp))
                                Text(text = film.language, color = CinemaGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Surface(
                            color = CineSurfaceHigh,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = CineTextSecondary, modifier = Modifier.size(13.dp))
                                Text(text = film.formattedDuration, color = CineTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        // Community Star Rating Badge
                        Surface(
                            color = CinemaAmber.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(13.dp))
                                val ratingBadgeText = if (liveRatingsCount > 0) "★ %.1f (%d)".format(liveRatingScore, liveRatingsCount) else "★ New"
                                Text(text = ratingBadgeText, color = CinemaAmber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Release Date Badge
                        Surface(
                            color = CineSurfaceHigh,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = CineTextSecondary, modifier = Modifier.size(13.dp))
                                Text(text = film.formattedReleaseDate, color = CineTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }

                    // Secondary Meta Row: Genre, Content Rating & Total Views
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Surface(
                            color = CinemaNeonCyan.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = film.genre,
                                color = CinemaNeonCyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Surface(
                            color = CineSurfaceHigh,
                            shape = RoundedCornerShape(6.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, CineBorder),
                            modifier = Modifier.clickable { showClassificationInfoDialog = true }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = film.contentRating,
                                    color = CineTextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = "Rating Info",
                                    tint = CineTextMuted,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        Text(
                            text = "•  ${com.example.cineai.util.NumberFormatUtils.formatCompactCount(liveViewsCount)} views",
                            color = CineTextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }



                    // Universal Production & Mode Verification Badge
                    Surface(
                        color = if (film.isAiGenerated) CinemaGold.copy(alpha = 0.12f) else CinemaNeonCyan.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp),
                        border = CardDefaults.outlinedCardBorder().copy(
                            brush = Brush.horizontalGradient(
                                if (film.isAiGenerated) listOf(CinemaGold, CinemaAmber) else listOf(CinemaNeonCyan, CinemaGold)
                            )
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (film.isAiGenerated) Icons.Rounded.AutoAwesome else Icons.Rounded.MovieFilter,
                                contentDescription = null,
                                tint = if (film.isAiGenerated) CinemaGold else CinemaNeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = film.productionBadge,
                                    color = if (film.isAiGenerated) CinemaGold else CinemaNeonCyan,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (film.isAiGenerated) {
                                        "Reviewed & verified under Cinemora AI Cinema curation guidelines."
                                    } else {
                                        "Official ${film.productionType} release verified by the Cinemora curation team."
                                    },
                                    color = CineTextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    // Primary One-Tap Watch Action Button
                    Button(
                        onClick = { handleWatchFilm() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CinemaGold,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.btn_watch_film),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                        }

                    // Synopsis
                    Text(
                        text = film.description,
                        color = CineTextPrimary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )

                    // Creator Card & Follow Action
                    Surface(
                        color = CineSurfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.clickable { onCreatorClick(film.creatorId) }
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(if (film.creatorAvatarUrl.isNotBlank()) film.creatorAvatarUrl else R.drawable.ic_default_avatar)
                                        .placeholder(R.drawable.ic_default_avatar)
                                        .error(R.drawable.ic_default_avatar)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = film.creatorName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                )
                                Column {
                                    Text(
                                        text = film.creatorName,
                                        color = CineTextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "CREATOR",
                                            color = CinemaGold,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "•",
                                            color = CineTextMuted,
                                            fontSize = 10.sp
                                        )
                                        Text(
                                            text = "Filmmaker",
                                            color = CinemaNeonCyan,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    currentUser?.let { user ->
                                        interactionRepo.toggleFollow(film.creatorId, user)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isFollowing) CineSurfaceHigh else CinemaGold,
                                    contentColor = if (isFollowing) CineTextSecondary else Color.Black
                                ),
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (isFollowing) stringResource(R.string.btn_following) else stringResource(R.string.btn_follow),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Social Action Row: Like, Share, Report
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        // Like
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                currentUser?.let { user ->
                                    interactionRepo.toggleLike(film.id, user.uid)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = null,
                                tint = if (isLiked) CinemaHotPink else CineTextSecondary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = com.example.cineai.util.NumberFormatUtils.formatCompactCount(liveLikesCount),
                                color = if (isLiked) CinemaHotPink else CineTextSecondary,
                                fontSize = 12.sp
                            )
                        }

                        // Share Film Premiere Ticket Image
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                coroutineScope.launch {
                                    FilmTicketGenerator.generateAndShareTicket(context, film)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ConfirmationNumber,
                                contentDescription = "Share Film Ticket",
                                tint = CinemaGold,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = "Share Ticket", color = CinemaGold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        // Report Content
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { showReportDialog = true }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OutlinedFlag,
                                contentDescription = null,
                                tint = CineTextSecondary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = stringResource(R.string.btn_report), color = CineTextSecondary, fontSize = 12.sp)
                        }
                    }

                    // 5-Star Movie Rating Card (Worldwide community & personal rating)
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = CineSurfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = CinemaAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Rate this Movie",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (userRating != null) {
                                    Surface(
                                        color = CinemaGold.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = "Your Rating: ★ $userRating",
                                            color = CinemaGold,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Tap stars to rate",
                                        color = CineTextMuted,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceAround,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                (1..5).forEach { star ->
                                    val isSelected = (userRating != null && star <= userRating)
                                    IconButton(
                                        onClick = {
                                            currentUser?.let { user ->
                                                coroutineScope.launch {
                                                    val res = interactionRepo.submitRating(film.id, user.uid, star, user)
                                                    if (res.isFailure) {
                                                        android.widget.Toast.makeText(
                                                            context,
                                                            res.exceptionOrNull()?.message ?: "Rating not allowed",
                                                            android.widget.Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (isSelected) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                            contentDescription = "Rate $star stars",
                                            tint = if (isSelected) CinemaAmber else CineTextMuted,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }
                            }

                            if (liveRatingsCount > 0) {
                                Text(
                                    text = "Worldwide Community: ★ %.1f (%d rating%s worldwide)".format(
                                        liveRatingScore,
                                        liveRatingsCount,
                                        if (liveRatingsCount == 1) "" else "s"
                                    ),
                                    color = CinemaAmber,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Platform Verification & Rights Card
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = CineSurfaceHigh),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = CinemaGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Platform Verification & Rights",
                                    color = CineTextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Text(
                                text = "Language: ${film.language} • Exact Runtime: ${film.formattedDuration} • Global Access",
                                color = CinemaGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )

                            Text(
                                text = "✓ Creator confirmed copyright authorization & platform compliance",
                                color = CinemaGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Public Comments Header
            item {
                HorizontalDivider(color = CineBorder, modifier = Modifier.padding(vertical = 8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = CinemaNeonCyan, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (filmComments.size > 25) "Latest Comments (25 of ${filmComments.size})" else "Public Comments (${filmComments.size})",
                            color = CineTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Add Comment Input Box (Open to all viewers worldwide)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { commentText = it },
                        placeholder = { Text("Add a public comment...", fontSize = 12.sp, color = CineTextMuted) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CinemaGold,
                            unfocusedBorderColor = CineBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            if (commentText.isNotBlank()) {
                                currentUser?.let { user ->
                                    coroutineScope.launch {
                                        val res = interactionRepo.addComment(film.id, commentText, user)
                                        if (res.isSuccess) {
                                            commentText = ""
                                        } else {
                                            android.widget.Toast.makeText(
                                                context,
                                                res.exceptionOrNull()?.message ?: "Failed to post comment",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaGold, contentColor = Color.Black),
                        shape = RoundedCornerShape(20.dp),
                        enabled = commentText.isNotBlank() && currentUser != null
                    ) {
                        Text(stringResource(R.string.comments_post), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            // Comments List (Display only the latest comments for efficiency and clean UI)
            val latestComments = filmComments.take(25)
            if (latestComments.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.comments_empty),
                        color = CineTextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                items(latestComments, key = { it.id }) { comment ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(comment.userAvatarUrl.ifBlank { null } ?: R.drawable.ic_default_avatar)
                                .placeholder(R.drawable.ic_default_avatar)
                                .error(R.drawable.ic_default_avatar)
                                .crossfade(true)
                                .build(),
                            contentDescription = comment.userName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = comment.userName,
                                    color = CineTextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (comment.userId == film.creatorId) {
                                    Surface(color = CinemaGold.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                                        Text("Creator", color = CinemaGold, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                    }
                                }
                            }
                            Text(
                                text = comment.content,
                                color = CineTextSecondary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }

                        // Delete if own comment
                        if (currentUser != null && (currentUser?.uid == comment.userId || currentUser?.isAdmin == true)) {
                            IconButton(
                                onClick = {
                                    coroutineScope.launch {
                                        interactionRepo.deleteComment(comment.id)
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete",
                                    tint = CineTextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

