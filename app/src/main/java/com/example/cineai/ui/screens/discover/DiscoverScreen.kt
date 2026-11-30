package com.example.cineai.ui.screens.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cineai.R
import com.example.cineai.data.CineContainer
import com.example.cineai.data.model.Film
import com.example.cineai.theme.*
import com.example.cineai.ui.components.CinematicFilmCard
import com.example.cineai.ui.components.EmptyStateView

@Composable
fun DiscoverScreen(
    initialGenre: String = "All",
    onFilmClick: (Film) -> Unit,
    modifier: Modifier = Modifier
) {
    val filmRepo = CineContainer.filmRepository
    val films by filmRepo.films.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf(initialGenre) }
    var selectedSortBy by remember { mutableStateOf("Trending") }
    var selectedDuration by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(searchQuery) {
        kotlinx.coroutines.delay(180)
        debouncedQuery = searchQuery
    }

    val genres = listOf(
        "All", "Sci-Fi", "Action", "Drama", "Comedy", "Thriller", "Horror",
        "Fantasy", "Animation", "Cyberpunk", "Romance", "Mystery",
        "Documentary", "Adventure", "Crime", "Anime", "Experimental",
        "Dystopian", "Neo-Noir", "Historical", "Musical", "Psychological",
        "Indian Cinema", "Short Film"
    )
    val sortOptions = listOf("Trending", "Newest", "Top Rated", "Most Watched", "Most Liked")
    val durationOptions = listOf("< 5 min", "5–15 min", "15+ min")

    val currentUser by CineContainer.authRepository.currentUser.collectAsState()
    val userAge = currentUser?.age ?: 0

    val searchResults = remember(films, debouncedQuery, selectedGenre, selectedSortBy, selectedDuration, userAge) {
        filmRepo.searchFilms(
            query = debouncedQuery,
            genre = selectedGenre,
            durationFilter = selectedDuration,
            sortBy = selectedSortBy,
            userAge = userAge
        )
    }

    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    var visibleLimit by remember(searchResults) { mutableIntStateOf(30) }

    LaunchedEffect(gridState, searchResults.size) {
        snapshotFlow {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= visibleLimit - 8
        }.collect { shouldLoadMore ->
            if (shouldLoadMore && visibleLimit < searchResults.size) {
                visibleLimit = (visibleLimit + 30).coerceAtMost(searchResults.size)
            }
        }
    }

    val displayedFilms = remember(searchResults, visibleLimit) {
        searchResults.take(visibleLimit)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CineBackground)
            .statusBarsPadding()
    ) {
        // Search Input Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    text = stringResource(R.string.search_hint),
                    color = CineTextMuted,
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = CinemaGold
                )
            },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Rounded.Clear,
                            contentDescription = "Clear",
                            tint = CineTextMuted
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CineSurfaceVariant,
                unfocusedContainerColor = CineSurfaceVariant,
                focusedBorderColor = CinemaGold,
                unfocusedBorderColor = CineBorder,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )

        // Genre Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            items(genres) { genre ->
                val isSelected = (genre == selectedGenre)
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedGenre = genre },
                    label = { Text(genre, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CineSurfaceVariant,
                        labelColor = CineTextSecondary,
                        selectedContainerColor = CinemaGold,
                        selectedLabelColor = Color.Black
                    ),
                    shape = RoundedCornerShape(20.dp)
                )
            }
        }

        // Secondary Filters: Sort & Duration
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Sort:",
                color = CineTextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            sortOptions.forEach { sort ->
                val isSelected = (sort == selectedSortBy)
                Text(
                    text = sort,
                    color = if (isSelected) CinemaGold else CineTextMuted,
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier
                        .clickable { selectedSortBy = sort }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }

        // Search Results Count
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${searchResults.size} films found",
                color = CineTextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )

            if (selectedGenre != "All" || searchQuery.isNotBlank() || selectedDuration != null) {
                Text(
                    text = stringResource(R.string.filter_clear),
                    color = CinemaAmber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        searchQuery = ""
                        selectedGenre = "All"
                        selectedDuration = null
                        selectedSortBy = "Trending"
                    }
                )
            }
        }

        // Results Grid
        if (searchResults.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.SearchOff,
                title = "No Films Found",
                subtitle = stringResource(R.string.search_no_results),
                actionButtonText = "Reset Filters",
                onActionClick = {
                    searchQuery = ""
                    selectedGenre = "All"
                    selectedDuration = null
                },
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(displayedFilms, key = { it.id }, contentType = { "film_card" }) { film ->
                    CinematicFilmCard(
                        film = film,
                        onClick = { onFilmClick(film) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
