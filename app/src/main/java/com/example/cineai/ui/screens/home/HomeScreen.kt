package com.example.cineai.ui.screens.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cineai.R
import com.example.cineai.data.CineContainer
import com.example.cineai.data.model.Film
import com.example.cineai.theme.*
import com.example.cineai.ui.components.CinematicFilmCard
import com.example.cineai.ui.components.HeroFilmCard
import com.example.cineai.ui.components.SectionHeader

@Composable
fun HomeScreen(
    onFilmClick: (Film) -> Unit,
    onWatchClick: (Film) -> Unit,
    onExploreGenre: (String) -> Unit,
    onSearchClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val filmRepository = CineContainer.filmRepository
    val interactionRepository = CineContainer.interactionRepository
    val authRepository = CineContainer.authRepository
    val currentUser by authRepository.currentUser.collectAsState()
    val films by filmRepository.films.collectAsState()
    val appUpdate by interactionRepository.appUpdateAnnouncement.collectAsState()

    val currentAppVersion = com.example.cineai.BuildConfig.VERSION_NAME
    var isUpdateBannerDismissed by rememberSaveable { mutableStateOf(false) }
    val showUpdateBanner = remember(appUpdate, currentAppVersion, isUpdateBannerDismissed) {
        !isUpdateBannerDismissed && appUpdate.isUpdateActive &&
            com.example.cineai.util.VersionUtils.isUpdateNeeded(currentAppVersion, appUpdate.versionName)
    }

    val userAge = currentUser?.age ?: 0

    val featuredFilm = remember(films, userAge) { filmRepository.getFeaturedFilm(userAge) }
    val spotlightFilms = remember(films, userAge) { filmRepository.getSpotlightFilms(userAge) }
    val newReleases = remember(films, userAge) {
        filmRepository.getNewReleases(userAge)
    }
    val trendingFilms = remember(films, userAge) {
        val list = filmRepository.getTrendingFilms(userAge)
        if (list.isNotEmpty()) list else filmRepository.getNewReleases(userAge)
    }
    // Only display Best Rated if films actually have verified high ratings (>= 4.0 with ratings count >= 1)
    val topRatedFilms = remember(films, userAge) {
        filmRepository.getTopRatedFilms(userAge)
            .filter { it.ratingsCount >= 1 && it.ratingAverage >= 4.0 }
    }
    val actionFilms = remember(films, userAge) {
        filmRepository.getFilmsByGenre("Action", userAge).ifEmpty {
            filmRepository.getEligibleApprovedFilms(userAge).filter { 
                it.genre.contains("Action", ignoreCase = true) || 
                it.genre.contains("Adventure", ignoreCase = true) || 
                it.genre.contains("Thriller", ignoreCase = true)
            }
        }
    }
    val indianFilms = remember(films, userAge) {
        filmRepository.getFilmsByGenre("Indian Cinema", userAge).ifEmpty {
            filmRepository.getEligibleApprovedFilms(userAge).filter { 
                it.language.equals("Hindi", ignoreCase = true) || 
                it.language.equals("Tamil", ignoreCase = true) || 
                it.language.equals("Telugu", ignoreCase = true) || 
                it.language.equals("Malayalam", ignoreCase = true) || 
                it.language.equals("Kannada", ignoreCase = true)
            }
        }
    }
    val sciFiFilms = remember(films, userAge) { filmRepository.getFilmsByGenre("Sci-Fi", userAge) }
    val horrorFilms = remember(films, userAge) { filmRepository.getFilmsByGenre("Horror", userAge) }
    val comedyFilms = remember(films, userAge) { filmRepository.getFilmsByGenre("Comedy", userAge) }
    val dramaFilms = remember(films, userAge) { filmRepository.getFilmsByGenre("Drama", userAge) }
    val fantasyFilms = remember(films, userAge) { filmRepository.getFilmsByGenre("Fantasy", userAge) }
    val allCuratedFilms = remember(films, userAge) { filmRepository.getNewReleases(userAge) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CineBackground),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        // Cinemora Brand Header
        item(key = "header_brand") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Image(
                    painter = painterResource(R.drawable.cinemora_horizontal_logo),
                    contentDescription = "Cinemora",
                    modifier = Modifier.height(48.dp),
                    contentScale = ContentScale.Fit
                )

                IconButton(
                    onClick = onSearchClick,
                    modifier = Modifier
                        .size(40.dp)
                        .background(CineSurfaceHigh, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search Films",
                        tint = CinemaGold,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Real-Time App Version Update Broadcast Banner (Visible only if target version is newer than installed app)
        if (showUpdateBanner) {
            item(key = "banner_app_update") {
                Surface(
                    color = CinemaGold.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                Surface(
                                    color = CinemaGold,
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = appUpdate.versionName,
                                        color = Color.Black,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = appUpdate.title,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(
                                onClick = { isUpdateBannerDismissed = true },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss",
                                    tint = CineTextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Text(
                            text = appUpdate.message,
                            color = CineTextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )

                        if (appUpdate.downloadUrl.isNotBlank()) {
                            val context = LocalContext.current
                            Button(
                                onClick = {
                                    isUpdateBannerDismissed = true
                                    try {
                                        val rawUrl = appUpdate.downloadUrl.trim()
                                        val targetUrl = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) rawUrl else "https://$rawUrl"
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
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
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Download Update",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Hero Section: Dynamic 3-Film Spotlight Pager / Carousel
        if (spotlightFilms.isNotEmpty()) {
            item(key = "hero_spotlight_pager") {
                val pagerState = androidx.compose.foundation.pager.rememberPagerState(pageCount = { spotlightFilms.size })
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                ) {
                    androidx.compose.foundation.pager.HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val film = spotlightFilms[page]
                        HeroFilmCard(
                            film = film,
                            onWatchClick = onWatchClick,
                            onFilmClick = onFilmClick
                        )
                    }

                    // Pager Indicator Dots (when multiple spotlight films are active)
                    if (spotlightFilms.size > 1) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 20.dp, bottom = 24.dp)
                                .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(spotlightFilms.size) { iteration ->
                                val isSelected = pagerState.currentPage == iteration
                                Box(
                                    modifier = Modifier
                                        .size(if (isSelected) 16.dp else 6.dp, 6.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) CinemaGold else Color.White.copy(alpha = 0.4f))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Empty Cinema State (Shown when no films are approved yet)
        if (featuredFilm == null && trendingFilms.isEmpty() && newReleases.isEmpty()) {
            item(key = "empty_state") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 64.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Surface(
                            color = CineSurfaceVariant,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.size(80.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Movie,
                                    contentDescription = null,
                                    tint = CinemaGold,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }
                        Text(
                            text = "Welcome to Cinemora",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "The cinema curtain is opening soon.\nBe the first creator to submit an original film in Creator Studio!",
                            color = CineTextSecondary,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp
                        )
                    }
                }
            }
        }

        // 1. Trending Now
        if (trendingFilms.isNotEmpty()) {
            item(key = "sec_trending") {
                SectionHeader(
                    title = stringResource(R.string.cat_trending),
                    onSeeAllClick = { onExploreGenre("All") }
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    items(trendingFilms.take(20), key = { it.id }) { film ->
                        CinematicFilmCard(
                            film = film,
                            onClick = { onFilmClick(film) }
                        )
                    }
                }
            }
        }

        // 2. New Releases
        if (newReleases.isNotEmpty()) {
            item(key = "sec_new_releases") {
                SectionHeader(
                    title = stringResource(R.string.cat_new_releases),
                    onSeeAllClick = { onExploreGenre("All") }
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    items(newReleases.take(20), key = { it.id }) { film ->
                        CinematicFilmCard(
                            film = film,
                            onClick = { onFilmClick(film) }
                        )
                    }
                }
            }
        }

        // Action & Adventure
        if (actionFilms.isNotEmpty()) {
            item(key = "sec_action") {
                SectionHeader(
                    title = "⚡ Action & Adventure",
                    onSeeAllClick = { onExploreGenre("Action") }
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    items(actionFilms.take(20), key = { it.id }) { film ->
                        CinematicFilmCard(
                            film = film,
                            onClick = { onFilmClick(film) }
                        )
                    }
                }
            }
        }

        // 3. Best Rated Movies (Top Community Acclaimed)
        if (topRatedFilms.isNotEmpty()) {
            item(key = "sec_top_rated") {
                SectionHeader(
                    title = "⭐ Best Rated Movies",
                    onSeeAllClick = { onExploreGenre("All") }
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    items(topRatedFilms.take(20), key = { it.id }) { film ->
                        CinematicFilmCard(
                            film = film,
                            onClick = { onFilmClick(film) }
                        )
                    }
                }
            }
        }

        // 3. Indian Cinema
        if (indianFilms.isNotEmpty()) {
            item(key = "sec_indian") {
                SectionHeader(
                    title = stringResource(R.string.cat_indian_ai),
                    onSeeAllClick = { onExploreGenre("Indian Cinema") }
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    items(indianFilms.take(20), key = { it.id }) { film ->
                        CinematicFilmCard(
                            film = film,
                            onClick = { onFilmClick(film) }
                        )
                    }
                }
            }
        }

        // 4. Sci-Fi
        if (sciFiFilms.isNotEmpty()) {
            item(key = "sec_scifi") {
                SectionHeader(
                    title = stringResource(R.string.cat_scifi),
                    onSeeAllClick = { onExploreGenre("Sci-Fi") }
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    items(sciFiFilms.take(20), key = { it.id }) { film ->
                        CinematicFilmCard(
                            film = film,
                            onClick = { onFilmClick(film) }
                        )
                    }
                }
            }
        }

        // 5. Horror
        if (horrorFilms.isNotEmpty()) {
            item(key = "sec_horror") {
                SectionHeader(
                    title = stringResource(R.string.cat_horror),
                    onSeeAllClick = { onExploreGenre("Horror") }
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    items(horrorFilms.take(20), key = { it.id }) { film ->
                        CinematicFilmCard(
                            film = film,
                            onClick = { onFilmClick(film) }
                        )
                    }
                }
            }
        }

        // 6. Comedy
        if (comedyFilms.isNotEmpty()) {
            item(key = "sec_comedy") {
                SectionHeader(
                    title = stringResource(R.string.cat_comedy),
                    onSeeAllClick = { onExploreGenre("Comedy") }
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    items(comedyFilms.take(20), key = { it.id }) { film ->
                        CinematicFilmCard(
                            film = film,
                            onClick = { onFilmClick(film) }
                        )
                    }
                }
            }
        }

        // 7. Drama
        if (dramaFilms.isNotEmpty()) {
            item(key = "sec_drama") {
                SectionHeader(
                    title = stringResource(R.string.cat_drama),
                    onSeeAllClick = { onExploreGenre("Drama") }
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    items(dramaFilms.take(20), key = { it.id }) { film ->
                        CinematicFilmCard(
                            film = film,
                            onClick = { onFilmClick(film) }
                        )
                    }
                }
            }
        }

        // 8. Fantasy
        if (fantasyFilms.isNotEmpty()) {
            item(key = "sec_fantasy") {
                SectionHeader(
                    title = stringResource(R.string.cat_fantasy),
                    onSeeAllClick = { onExploreGenre("Fantasy") }
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    items(fantasyFilms.take(20), key = { it.id }) { film ->
                        CinematicFilmCard(
                            film = film,
                            onClick = { onFilmClick(film) }
                        )
                    }
                }
            }
        }

        // 9. All Curated Cinema (Ensures complete cinema catalog is visible)
        if (allCuratedFilms.isNotEmpty() && sciFiFilms.isEmpty() && horrorFilms.isEmpty() && comedyFilms.isEmpty() && dramaFilms.isEmpty() && fantasyFilms.isEmpty()) {
            item(key = "sec_all_curated") {
                SectionHeader(
                    title = "✨ All Curated Cinema",
                    onSeeAllClick = { onExploreGenre("All") }
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    items(allCuratedFilms.take(30), key = { it.id }) { film ->
                        CinematicFilmCard(
                            film = film,
                            onClick = { onFilmClick(film) }
                        )
                    }
                }
            }
        }
    }
}
