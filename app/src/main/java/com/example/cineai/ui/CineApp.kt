package com.example.cineai.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import com.example.cineai.data.model.UserRole
import com.example.cineai.theme.*
import com.example.cineai.ui.screens.activity.ActivityScreen
import com.example.cineai.ui.screens.admin.AdminDashboardScreen
import com.example.cineai.ui.screens.auth.AuthScreen
import com.example.cineai.ui.screens.creator.CreatorStudioScreen
import com.example.cineai.ui.screens.discover.DiscoverScreen
import com.example.cineai.ui.screens.film.FilmDetailsScreen
import com.example.cineai.ui.screens.home.HomeScreen
import com.example.cineai.ui.screens.onboarding.OnboardingScreen
import com.example.cineai.ui.screens.player.CinemaPlayerScreen
import com.example.cineai.ui.screens.profile.ProfileScreen
import com.example.cineai.ui.screens.profile.UpdateAgeDialog
import com.example.cineai.ui.screens.splash.SplashScreen
import kotlinx.coroutines.launch

enum class BottomTab {
    HOME,
    DISCOVER,
    CREATE,
    PROFILE
}

sealed interface CineDestination {
    data object Splash : CineDestination
    data object Onboarding : CineDestination
    data object Auth : CineDestination
    data class Main(val tab: BottomTab = BottomTab.HOME) : CineDestination
    data class FilmDetails(val filmId: String, val autoPlayImmediately: Boolean = false) : CineDestination
    data class CinemaPlayer(val filmId: String, val returnDestination: CineDestination) : CineDestination
}

@Composable
fun CineApp(
    modifier: Modifier = Modifier
) {
    val authRepo = CineContainer.authRepository
    val filmRepo = CineContainer.filmRepository
    val currentUser by authRepo.currentUser.collectAsState()

    var isSplashComplete by remember { mutableStateOf(false) }

    // Display exclusively the Splash intro upon app launch until intro animation completes
    if (!isSplashComplete) {
        SplashScreen(
            onSplashComplete = {
                isSplashComplete = true
            }
        )
        return
    }

    var currentDestination by remember {
        mutableStateOf<CineDestination>(
            if (authRepo.isLoggedIn()) CineDestination.Main(BottomTab.HOME) else CineDestination.Auth
        )
    }
    var currentTab by remember { mutableStateOf(BottomTab.HOME) }
    var discoverInitialGenre by remember { mutableStateOf("All") }
    val coroutineScope = rememberCoroutineScope()

    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as? android.app.Activity
    var activeResolvedAd by remember { mutableStateOf<com.example.cineai.ads.ResolvedPlayableAd?>(null) }
    var pendingWatchFilmId by remember { mutableStateOf<String?>(null) }

    val playMovieDirectly: (String) -> Unit = { targetFilmId ->
        currentDestination = CineDestination.CinemaPlayer(targetFilmId, returnDestination = currentDestination)
    }

    val requestWatchFilmWithAd: (String) -> Unit = { targetFilmId ->
        if (activity != null) {
            val film = filmRepo.getFilmById(targetFilmId)
            val isAdultFilm = film?.contentRating?.contains("18", ignoreCase = true) == true ||
                film?.contentRating == "A"
            val userAge = currentUser?.age ?: 0
            com.example.cineai.ads.CineAdManager.showPreRollAdResolved(
                userAge = userAge,
                isAdultFilm = isAdultFilm,
                onAdReady = { ad ->
                    pendingWatchFilmId = targetFilmId
                    activeResolvedAd = ad
                },
                onAdFinished = {
                    playMovieDirectly(targetFilmId)
                }
            )
        } else {
            playMovieDirectly(targetFilmId)
        }
    }

    // Synchronize user interaction data on user change
    LaunchedEffect(currentUser) {
        CineContainer.interactionRepository.syncUserData(currentUser?.uid)
        if (currentUser != null && currentDestination is CineDestination.Auth) {
            currentDestination = CineDestination.Main(currentTab)
        } else if (currentUser == null && !authRepo.isLoggedIn()) {
            currentDestination = CineDestination.Auth
        }
    }

    // Navigation Back Handler:
    // Only enabled when an authenticated user is on a sub-screen (FilmDetails, CinemaPlayer, etc.)
    // Explicitly DISABLED on AuthScreen and Main tabs,
    // so pressing system back on Auth simply exits the app and NEVER leaks into Main/Home.
    val isBackEnabled = (currentUser != null || authRepo.isLoggedIn()) &&
            currentDestination !is CineDestination.Main &&
            currentDestination !is CineDestination.Auth

    BackHandler(enabled = isBackEnabled) {
        when (val dest = currentDestination) {
            is CineDestination.CinemaPlayer -> currentDestination = dest.returnDestination
            is CineDestination.FilmDetails -> currentDestination = CineDestination.Main(currentTab)
            else -> currentDestination = CineDestination.Main(currentTab)
        }
    }

    // Strict session enforcement: If no active user session, unconditionally force Auth destination
    val effectiveDestination = if (!authRepo.isLoggedIn()) {
        CineDestination.Auth
    } else {
        currentDestination
    }

    // Direct Sponsor & VAST Pre-Roll Overlay Dialog
    activeResolvedAd?.let { resolved ->
        com.example.cineai.ads.DirectSponsorAdDialog(
            resolvedAd = resolved,
            onAdFinished = {
                val filmToPlay = pendingWatchFilmId
                activeResolvedAd = null
                pendingWatchFilmId = null
                if (filmToPlay != null) {
                    playMovieDirectly(filmToPlay)
                }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            // Show bottom navigation only for authenticated non-admin users on Main destination
            if (effectiveDestination is CineDestination.Main && (currentUser != null || authRepo.isLoggedIn()) && currentUser?.isAdmin != true) {
                NavigationBar(
                    containerColor = CineSurface,
                    contentColor = CinemaGold,
                    tonalElevation = 8.dp
                ) {
                    // 1. Home
                    NavigationBarItem(
                        selected = (currentTab == BottomTab.HOME),
                        onClick = { currentTab = BottomTab.HOME },
                        icon = { Icon(Icons.Rounded.Home, contentDescription = stringResource(R.string.nav_home)) },
                        label = { Text(stringResource(R.string.nav_home), fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.Black,
                            selectedTextColor = CinemaGold,
                            indicatorColor = CinemaGold,
                            unselectedIconColor = CineTextMuted,
                            unselectedTextColor = CineTextMuted
                        )
                    )

                    // 2. Discover
                    NavigationBarItem(
                        selected = (currentTab == BottomTab.DISCOVER),
                        onClick = { currentTab = BottomTab.DISCOVER },
                        icon = { Icon(Icons.Rounded.Explore, contentDescription = stringResource(R.string.nav_discover)) },
                        label = { Text(stringResource(R.string.nav_discover), fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.Black,
                            selectedTextColor = CinemaGold,
                            indicatorColor = CinemaGold,
                            unselectedIconColor = CineTextMuted,
                            unselectedTextColor = CineTextMuted
                        )
                    )

                    // 3. Create (Creator Studio) - Only available to Creators
                    if (currentUser?.isCreator == true) {
                        NavigationBarItem(
                            selected = (currentTab == BottomTab.CREATE),
                            onClick = { currentTab = BottomTab.CREATE },
                            icon = { Icon(Icons.Rounded.AddCircleOutline, contentDescription = stringResource(R.string.nav_create)) },
                            label = { Text(stringResource(R.string.nav_create), fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.Black,
                                selectedTextColor = CinemaGold,
                                indicatorColor = CinemaGold,
                                unselectedIconColor = CineTextMuted,
                                unselectedTextColor = CineTextMuted
                            )
                        )
                    }

                    // 4. Profile
                    NavigationBarItem(
                        selected = (currentTab == BottomTab.PROFILE),
                        onClick = { currentTab = BottomTab.PROFILE },
                        icon = { Icon(Icons.Rounded.Person, contentDescription = stringResource(R.string.nav_profile)) },
                        label = { Text(stringResource(R.string.nav_profile), fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.Black,
                            selectedTextColor = CinemaGold,
                            indicatorColor = CinemaGold,
                            unselectedIconColor = CineTextMuted,
                            unselectedTextColor = CineTextMuted
                        )
                    )
                }
            }
        },
        containerColor = CineBackground,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (val dest = effectiveDestination) {
                is CineDestination.Splash, is CineDestination.Onboarding -> {
                    currentDestination = if (authRepo.isLoggedIn()) CineDestination.Main(BottomTab.HOME) else CineDestination.Auth
                }
                is CineDestination.Auth -> {
                    AuthScreen(
                        onLoginSuccess = { currentDestination = CineDestination.Main(BottomTab.HOME) }
                    )
                }
                is CineDestination.CinemaPlayer -> {
                    CinemaPlayerScreen(
                        filmId = dest.filmId,
                        onBackClick = {
                            currentDestination = dest.returnDestination
                        }
                    )
                }
                is CineDestination.FilmDetails -> {
                    FilmDetailsScreen(
                        filmId = dest.filmId,
                        autoPlayImmediately = dest.autoPlayImmediately,
                        onBackClick = { currentDestination = CineDestination.Main(currentTab) },
                        onWatchCinema = { filmId ->
                            requestWatchFilmWithAd(filmId)
                        },
                        onCreatorClick = {
                            currentTab = BottomTab.PROFILE
                            currentDestination = CineDestination.Main(BottomTab.PROFILE)
                        }
                    )
                }
                is CineDestination.Main -> {
                    if (currentUser?.isAdmin == true) {
                        AdminDashboardScreen(
                            onFilmClick = { film ->
                                currentDestination = CineDestination.CinemaPlayer(film.id, returnDestination = currentDestination)
                            },
                            onSignOut = {
                                authRepo.signOut()
                                currentDestination = CineDestination.Auth
                            }
                        )
                    } else {
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = {
                                fadeIn(animationSpec = androidx.compose.animation.core.tween(150)) togetherWith
                                        fadeOut(animationSpec = androidx.compose.animation.core.tween(150))
                            },
                            label = "main_tab_transition"
                        ) { tab ->
                            when (tab) {
                                BottomTab.HOME -> {
                                    HomeScreen(
                                        onFilmClick = { film ->
                                            currentDestination = CineDestination.FilmDetails(film.id, autoPlayImmediately = false)
                                        },
                                        onWatchClick = { film ->
                                            requestWatchFilmWithAd(film.id)
                                        },
                                        onSearchClick = {
                                            currentTab = BottomTab.DISCOVER
                                        },
                                        onExploreGenre = { genre ->
                                            discoverInitialGenre = genre
                                            currentTab = BottomTab.DISCOVER
                                        }
                                    )
                                }
                                BottomTab.DISCOVER -> {
                                    DiscoverScreen(
                                        initialGenre = discoverInitialGenre,
                                        onFilmClick = { film ->
                                            currentDestination = CineDestination.FilmDetails(film.id)
                                        }
                                    )
                                }
                                BottomTab.CREATE -> {
                                    if (currentUser?.isCreator == true) {
                                        CreatorStudioScreen(
                                            onFilmClick = { film ->
                                                currentDestination = CineDestination.FilmDetails(film.id)
                                            }
                                        )
                                    } else {
                                        currentTab = BottomTab.PROFILE
                                    }
                                }
                                BottomTab.PROFILE -> {
                                    ProfileScreen(
                                        onFilmClick = { film ->
                                            currentDestination = CineDestination.FilmDetails(film.id)
                                        },
                                        onOpenCreatorStudio = { currentTab = BottomTab.CREATE },
                                        onSignOut = { currentDestination = CineDestination.Auth }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Mandatory age verification check for registered users on launch
    val loggedInUser = currentUser
    if (loggedInUser != null && loggedInUser.age < 13 && effectiveDestination is CineDestination.Main) {
        UpdateAgeDialog(
            user = loggedInUser,
            allowDismiss = false,
            onDismiss = { /* Non-dismissible: Must verify age >= 13 to proceed */ },
            onSaveAge = { newAge ->
                coroutineScope.launch {
                    authRepo.updateUserAge(newAge)
                }
            }
        )
    }
}
