package com.example.cineai.ui.screens.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.cineai.R
import com.example.cineai.data.CineContainer
import com.example.cineai.data.model.BadgeUtils
import com.example.cineai.data.model.Film
import com.example.cineai.data.model.UserBadgeInfo
import com.example.cineai.data.model.UserProfile
import com.example.cineai.data.model.UserRole
import com.example.cineai.theme.*
import com.example.cineai.ui.components.CinematicFilmCard
import com.example.cineai.ui.components.EmptyStateView
import com.example.cineai.util.NumberFormatUtils
import com.example.cineai.util.PassImageGenerator
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    onFilmClick: (Film) -> Unit,
    onOpenCreatorStudio: () -> Unit,
    onOpenAdminDashboard: () -> Unit = {},
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val authRepo = CineContainer.authRepository
    val filmRepo = CineContainer.filmRepository
    val interactionRepo = CineContainer.interactionRepository
    val context = LocalContext.current

    val currentUser by authRepo.currentUser.collectAsState()
    val allFilms by filmRepo.films.collectAsState()
    val likedFilmIds by interactionRepo.likedFilmIds.collectAsState()
    val watchHistoryIds by interactionRepo.watchHistoryFilmIds.collectAsState()

    val likedFilms = remember(allFilms, likedFilmIds) {
        allFilms.filter { it.id in likedFilmIds }
    }
    val watchHistoryFilms = remember(allFilms, watchHistoryIds) {
        watchHistoryIds.mapNotNull { id -> allFilms.firstOrNull { it.id == id } }
    }
    val myFilms = remember(allFilms, currentUser) {
        currentUser?.let { filmRepo.getCreatorFilms(it.uid) } ?: emptyList()
    }
    val totalViews = remember(myFilms) { myFilms.sumOf { it.viewsCount } }
    val totalLikes = remember(myFilms) { myFilms.sumOf { it.likesCount } }

    val userBadge = remember(currentUser, totalViews, likedFilms.size) {
        val user = currentUser
        if (user?.isCreator == true) {
            BadgeUtils.getCreatorBadge(user.followersCount, totalViews)
        } else {
            BadgeUtils.getViewerBadge(
                followersCount = user?.followersCount ?: 0L,
                followingCount = user?.followingCount ?: 0L,
                likedFilmsCount = likedFilms.size
            )
        }
    }

    val shareCinemaPass: () -> Unit = {
        coroutineScope.launch {
            val user = currentUser ?: return@launch
            if (!user.isCreator) return@launch

            // Always calculate latest dynamic creator stats locally on share
            val creatorFilms = filmRepo.getCreatorFilms(user.uid)
            val freshViews = creatorFilms.sumOf { it.viewsCount }
            val freshLikes = creatorFilms.sumOf { it.likesCount }
            val freshBadge = BadgeUtils.getCreatorBadge(user.followersCount, freshViews)
            val latestSpotlight = creatorFilms.maxByOrNull { it.createdAt }

            PassImageGenerator.generateAndSharePass(
                context = context,
                displayName = user.displayName.ifBlank { "Cinemora Creator" },
                avatarUrl = user.avatarUrl,
                badgeTitle = freshBadge.title,
                badgeColorHex = freshBadge.badgeColor.toArgb(),
                followersCount = user.formattedFollowers,
                viewsCount = NumberFormatUtils.formatCompactCount(freshViews),
                likesCount = NumberFormatUtils.formatCompactCount(freshLikes),
                spotlightFilm = latestSpotlight
            )
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showUpdateAgeDialog by remember { mutableStateOf(false) }
    var showUpgradeSuccess by remember { mutableStateOf(false) }

    val tabs = remember(currentUser?.isCreator, myFilms.size) {
        listOf(
            "Liked",
            "History",
            if (currentUser?.isCreator == true) "My Films (${myFilms.size})" else "Creator"
        )
    }

    if (showUpdateAgeDialog) {
        UpdateAgeDialog(
            user = currentUser,
            onDismiss = { showUpdateAgeDialog = false },
            onSaveAge = { newAge ->
                coroutineScope.launch {
                    authRepo.updateUserAge(newAge)
                    showUpdateAgeDialog = false
                    Toast.makeText(context, "Age updated successfully to $newAge", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    if (showSettingsDialog) {
        SettingsDialog(
            user = currentUser,
            onDismiss = { showSettingsDialog = false },
            onSignOut = {
                showSettingsDialog = false
                authRepo.signOut()
                onSignOut()
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CineBackground)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        // Profile Header
        item(key = "profile_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CineSurface)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.profile_title),
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (currentUser?.isAdmin == true) {
                        IconButton(onClick = onOpenAdminDashboard) {
                            Icon(imageVector = Icons.Rounded.AdminPanelSettings, contentDescription = "Admin", tint = CinemaGold)
                        }
                    }
                    if (currentUser?.isCreator == true) {
                        IconButton(onClick = shareCinemaPass) {
                            Icon(imageVector = Icons.Rounded.Share, contentDescription = "Share Filmmaker Pass", tint = CinemaGold)
                        }
                    }
                    IconButton(onClick = { showSettingsDialog = true }) {
                        Icon(imageVector = Icons.Rounded.Settings, contentDescription = "Settings", tint = CineTextSecondary)
                    }
                }
            }

            // User Info
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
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
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = currentUser?.displayName ?: "Cinemora Member",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Badges row directly beneath the display name
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = when (currentUser?.role) {
                                UserRole.ADMIN -> CinemaAmber.copy(alpha = 0.2f)
                                UserRole.CREATOR -> CinemaGold.copy(alpha = 0.2f)
                                else -> CineSurfaceHigh
                            },
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = currentUser?.role?.name ?: "VIEWER",
                                color = when (currentUser?.role) {
                                    UserRole.ADMIN -> CinemaAmber
                                    UserRole.CREATOR -> CinemaGold
                                    else -> CineTextSecondary
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        if (currentUser?.isCreator == true) {
                            Surface(
                                color = userBadge.badgeColor.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = userBadge.icon,
                                        contentDescription = null,
                                        tint = userBadge.badgeColor,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = userBadge.title,
                                        color = userBadge.badgeColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Age classification badge (clickable to update age)
                        val userAge = currentUser?.age ?: 0
                        Surface(
                            color = CineSurfaceHigh,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(0.5.dp, if (userAge > 0) CineBorder else CinemaGold),
                            modifier = Modifier.clickable { showUpdateAgeDialog = true }
                        ) {
                            Text(
                                text = if (userAge > 0) "Age: $userAge" else "Age: Set Age",
                                color = if (userAge > 0) CineTextSecondary else CinemaGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = currentUser?.email ?: "",
                        color = CineTextMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = currentUser?.bio?.ifBlank { "Create, Connect, Be Seen on Cinemora." } ?: "Create, Connect, Be Seen on Cinemora.",
                        color = CineTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Illustrated Profile Stats Showcase (Creators Only)
            if (currentUser?.isCreator == true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProfileStatCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Visibility,
                        iconTint = CinemaNeonCyan,
                        value = NumberFormatUtils.formatCompactCount(totalViews),
                        label = "Total Views"
                    )
                    ProfileStatCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Favorite,
                        iconTint = CinemaHotPink,
                        value = NumberFormatUtils.formatCompactCount(totalLikes),
                        label = "Total Likes"
                    )
                    ProfileStatCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.People,
                        iconTint = CinemaGold,
                        value = currentUser?.formattedFollowers ?: "0",
                        label = "Followers"
                    )
                }
            }

            // Share Filmmaker Pass Action with Growth Incentive (Creators Only)
            if (currentUser?.isCreator == true) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OutlinedButton(
                        onClick = shareCinemaPass,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CinemaGold),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Share Filmmaker Pass",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "⚡ Share your Filmmaker Pass to get more followers, boost your views, and unlock your next Director tier!",
                        color = CineTextMuted,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 14.sp,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                    )
                }
            }

            // If viewer, show "Become a Creator" action
            if (currentUser?.role == UserRole.VIEWER) {
                Button(
                    onClick = {
                        coroutineScope.launch {
                            authRepo.upgradeToCreator()
                            showUpgradeSuccess = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinemaGold,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.VideoCall, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.profile_btn_creator_upgrade), fontWeight = FontWeight.Bold)
                }
            } else if (currentUser?.isCreator == true) {
                OutlinedButton(
                    onClick = onOpenCreatorStudio,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CinemaGold),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.Dashboard, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Creator Studio", fontWeight = FontWeight.Bold)
                }
            }

            if (currentUser?.isAdmin == true) {
                OutlinedButton(
                    onClick = onOpenAdminDashboard,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CinemaAmber),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.AdminPanelSettings, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Admin Moderation Dashboard", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

        // Tab Navigation
        item(key = "profile_tabs") {
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = CineSurfaceVariant,
                contentColor = CinemaGold
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = (selectedTab == index),
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = title,
                                fontSize = 12.sp,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedTab == index) CinemaGold else CineTextSecondary
                            )
                        }
                    )
                }
            }
        }

        // Tab Content Items
        when (selectedTab) {
            0 -> {
                // Liked Films
                if (likedFilms.isEmpty()) {
                    item(key = "empty_liked") {
                        EmptyStateView(
                            icon = Icons.Rounded.FavoriteBorder,
                            title = "No Liked Films",
                            subtitle = stringResource(R.string.empty_liked),
                            modifier = Modifier.padding(top = 40.dp)
                        )
                    }
                } else {
                    val chunkedFilms = likedFilms.chunked(2)
                    items(chunkedFilms, key = { chunk -> "liked_" + chunk.joinToString { it.id } }) { rowFilms ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            for (film in rowFilms) {
                                Box(modifier = Modifier.weight(1f)) {
                                    CinematicFilmCard(
                                        film = film,
                                        onClick = { onFilmClick(film) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            if (rowFilms.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            1 -> {
                // Watch History
                if (watchHistoryFilms.isEmpty()) {
                    item(key = "empty_history") {
                        EmptyStateView(
                            icon = Icons.Rounded.History,
                            title = "No Watch History Yet",
                            subtitle = "Films you watch in the cinema will appear here across all your devices.",
                            modifier = Modifier.padding(top = 40.dp)
                        )
                    }
                } else {
                    items(watchHistoryFilms, key = { "hist_" + it.id }) { film ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = CineSurfaceVariant),
                                modifier = Modifier.fillMaxWidth().clickable { onFilmClick(film) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(film.resolvedThumbnailUrl)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = film.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(70.dp, 50.dp).clip(RoundedCornerShape(6.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = film.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                        Text(text = "${film.creatorName} • ${film.formattedDuration}", color = CineTextMuted, fontSize = 11.sp)
                                        Text(text = "Recently Watched", color = CinemaNeonCyan, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                if (currentUser?.isCreator != true) {
                    item(key = "become_creator") {
                        EmptyStateView(
                            icon = Icons.Rounded.VideoCall,
                            title = "Become a Cinemora Creator",
                            subtitle = "Join our community of filmmakers and storytellers. Publish original films, grow an audience, and showcase your work.",
                            actionButtonText = "Join as Creator",
                            onActionClick = {
                                coroutineScope.launch {
                                    authRepo.upgradeToCreator()
                                    showUpgradeSuccess = true
                                }
                            },
                            modifier = Modifier.padding(top = 40.dp)
                        )
                    }
                } else if (myFilms.isEmpty()) {
                    item(key = "empty_my_films") {
                        EmptyStateView(
                            icon = Icons.Rounded.MovieFilter,
                            title = "No Films Published",
                            subtitle = "Submit your first film in Creator Studio to showcase your work.",
                            actionButtonText = "Open Creator Studio",
                            onActionClick = onOpenCreatorStudio,
                            modifier = Modifier.padding(top = 40.dp)
                        )
                    }
                } else {
                    val chunkedFilms = myFilms.chunked(2)
                    items(chunkedFilms, key = { chunk -> "myfilms_" + chunk.joinToString { it.id } }) { rowFilms ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            for (film in rowFilms) {
                                Box(modifier = Modifier.weight(1f)) {
                                    CinematicFilmCard(
                                        film = film,
                                        onClick = { onFilmClick(film) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            if (rowFilms.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsDialog(
    user: UserProfile?,
    onDismiss: () -> Unit,
    onSignOut: () -> Unit
) {
    var showLegalDoc by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showDeleteAccountConfirm by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val authRepo = CineContainer.authRepository
    val context = LocalContext.current

    if (showLegalDoc != null) {
        com.example.cineai.util.LegalDocumentViewerDialog(
            title = showLegalDoc!!.first,
            content = showLegalDoc!!.second,
            onDismiss = { showLegalDoc = null }
        )
    }

    if (showDeleteAccountConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountConfirm = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.DeleteForever, contentDescription = null, tint = CinemaRed)
                    Text("Delete Account Permanently?", color = CinemaRed, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "This action is irreversible and permanent.",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "• Your login credentials and authentication record will be permanently deleted from Firebase Auth.\n" +
                               "• Your user profile and personal data will be permanently erased.\n" +
                               "• Any published films will be disassociated from your personal identity.\n" +
                               "• You will be immediately signed out on this device.",
                        color = CineTextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountConfirm = false
                        coroutineScope.launch {
                            val result = authRepo.deleteAccount()
                            if (result.isSuccess) {
                                Toast.makeText(context, "Account permanently deleted.", Toast.LENGTH_LONG).show()
                                onSignOut()
                            } else {
                                Toast.makeText(context, "Account deletion failed: ${result.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed, contentColor = Color.White)
                ) {
                    Text("Yes, Delete My Account", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountConfirm = false }) {
                    Text("Cancel", color = CineTextMuted)
                }
            },
            containerColor = CineSurfaceHigh
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_title), color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsItem(
                    icon = Icons.Rounded.Description,
                    title = "Terms & Conditions (v1.0)",
                    onClick = {
                        showLegalDoc = "Terms & Conditions" to com.example.cineai.util.LegalDocuments.TERMS_AND_CONDITIONS
                    }
                )

                SettingsItem(
                    icon = Icons.Rounded.Security,
                    title = "Privacy Policy",
                    onClick = {
                        showLegalDoc = "Privacy Policy" to com.example.cineai.util.LegalDocuments.PRIVACY_POLICY
                    }
                )

                SettingsItem(
                    icon = Icons.Rounded.Policy,
                    title = "Community Guidelines",
                    onClick = {
                        showLegalDoc = "Community Guidelines" to com.example.cineai.util.LegalDocuments.COMMUNITY_GUIDELINES
                    }
                )

                SettingsItem(
                    icon = Icons.Rounded.Copyright,
                    title = "Copyright & DMCA Policy",
                    onClick = {
                        showLegalDoc = "Copyright & DMCA Policy" to com.example.cineai.util.LegalDocuments.COPYRIGHT_POLICY
                    }
                )

                SettingsItem(
                    icon = Icons.Rounded.MovieFilter,
                    title = "Content & Age Rating Guidelines",
                    onClick = {
                        showLegalDoc = "Content & Age Guidelines" to com.example.cineai.util.LegalDocuments.CONTENT_RATING_POLICY
                    }
                )

                SettingsItem(
                    icon = Icons.Rounded.Email,
                    title = "Help & Contact (cinemora2027@gmail.com)",
                    onClick = {
                        showLegalDoc = "Help & Support" to "Need assistance, have questions, or want to share feedback?\n\nEmail us directly at: cinemora2027@gmail.com\n\nOur team is dedicated to supporting indie filmmakers and viewers worldwide."
                    }
                )

                HorizontalDivider(color = CineBorder, modifier = Modifier.padding(vertical = 4.dp))

                SettingsItem(
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    title = stringResource(R.string.settings_sign_out),
                    titleColor = CineTextSecondary,
                    onClick = onSignOut
                )

                SettingsItem(
                    icon = Icons.Rounded.DeleteForever,
                    title = "Delete Account",
                    titleColor = CinemaRed,
                    onClick = { showDeleteAccountConfirm = true }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = CinemaGold)
            }
        },
        containerColor = CineSurfaceVariant
    )
}

@Composable
fun UpdateAgeDialog(
    user: UserProfile?,
    allowDismiss: Boolean = true,
    onDismiss: () -> Unit,
    onSaveAge: (Int) -> Unit
) {
    val currentAge = user?.age ?: 0
    val isEligible = user?.isEligibleForAnnualAgeIncrement ?: true
    val daysRemaining = user?.daysUntilNextAgeIncrement ?: 0

    if (currentAge > 0 && !isEligible) {
        // Annual Lock: 1 full year has not yet completed
        AlertDialog(
            onDismissRequest = { if (allowDismiss) onDismiss() },
            title = { Text("Account Age Verified", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Your verified account age is $currentAge years.",
                        color = CinemaGold,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Under Cinemora community and safety guidelines, your verified age cannot be changed arbitrarily. Your age increments by exactly +1 year once every completed year (365 days).\n\nYour next +1 year progression will be unlocked in $daysRemaining days.",
                        color = CineTextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaGold, contentColor = Color.Black)
                ) {
                    Text("Understood", fontWeight = FontWeight.Bold)
                }
            },
            containerColor = CineSurfaceHigh
        )
    } else if (currentAge > 0 && isEligible) {
        // 1 year has completed: Allowed to increment age by exactly +1 year
        AlertDialog(
            onDismissRequest = { if (allowDismiss) onDismiss() },
            title = { Text("Annual Age Progression", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "1 Year Completed on Cinemora 🎉",
                        color = CinemaGold,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "A full year has passed since your last age verification. You can now advance your account age by +1 year from $currentAge to ${currentAge + 1} years.",
                        color = CineTextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onSaveAge(currentAge + 1) },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaGreen, contentColor = Color.Black)
                ) {
                    Text("Update to ${currentAge + 1} Years", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = if (allowDismiss) {
                {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = CineTextMuted)
                    }
                }
            } else null,
            containerColor = CineSurfaceHigh
        )
    } else {
        // Initial setup for new accounts that haven't verified age yet
        var ageInput by remember { mutableStateOf("") }
        var errorText by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { if (allowDismiss) onDismiss() },
            title = { Text("Initial Age Verification", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Please enter your age. Cinemora is designed for viewers aged 13 and above. Once set, your age is permanently locked and only increments by +1 year annually.",
                        color = CineTextSecondary,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = ageInput,
                        onValueChange = {
                            ageInput = it.filter { ch -> ch.isDigit() }.take(3)
                            errorText = null
                        },
                        label = { Text("Your Age (Years) *") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = CinemaGold,
                            unfocusedBorderColor = CineBorder
                        ),
                        isError = errorText != null,
                        supportingText = errorText?.let { { Text(it, color = CinemaRed) } },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = ageInput.toIntOrNull()
                        if (parsed == null || parsed < 13 || parsed > 120) {
                            errorText = "You must be at least 13 years old to use Cinemora"
                        } else {
                            onSaveAge(parsed)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaGold, contentColor = Color.Black)
                ) {
                    Text("Confirm Age", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = if (allowDismiss) {
                {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = CineTextMuted)
                    }
                }
            } else null,
            containerColor = CineSurfaceHigh
        )
    }
}

@Composable
fun SettingsItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    titleColor: Color = CineTextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = titleColor, modifier = Modifier.size(20.dp))
        Text(text = title, color = titleColor, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ProfileStatCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    iconTint: Color,
    value: String,
    label: String
) {
    Surface(
        modifier = modifier,
        color = CineSurfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CineBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                color = CineTextSecondary,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}


