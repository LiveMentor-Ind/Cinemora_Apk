package com.example.cineai.ui.screens.admin

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.cineai.R
import com.example.cineai.ads.CineAdManager
import com.example.cineai.ads.DirectSponsorAdDialog
import com.example.cineai.data.CineContainer
import com.example.cineai.data.model.*
import com.example.cineai.theme.*
import com.example.cineai.ui.components.EmptyStateView
import com.example.cineai.util.CinemoraNotificationHelper
import com.example.cineai.util.NumberFormatUtils
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminDashboardScreen(
    onFilmClick: (Film) -> Unit,
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val filmRepo = CineContainer.filmRepository
    val interactionRepo = CineContainer.interactionRepository
    val authRepo = CineContainer.authRepository
    val context = LocalContext.current

    val currentUser by authRepo.currentUser.collectAsState()
    val films by filmRepo.films.collectAsState()
    val reports by interactionRepo.reports.collectAsState()
    val appUpdateAnnouncement by interactionRepo.appUpdateAnnouncement.collectAsState()
    val platformSettings by interactionRepo.platformSettings.collectAsState()

    var isSyncing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            filmRepo.syncCatalog(forceServer = true)
            interactionRepo.loadAdminData()
        }
    }

    DisposableEffect(Unit) {
        val filmsReg = try {
            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection("films")
                .addSnapshotListener { snapshot, error ->
                    if (error == null && snapshot != null) {
                        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                            try {
                                val remote = snapshot.documents.mapNotNull { it.toObject(Film::class.java) }
                                if (remote.isNotEmpty()) {
                                    filmRepo.updateFilmsFromRemote(remote)
                                }
                            } catch (_: Exception) {}
                        }
                    }
                }
        } catch (_: Exception) { null }

        val reportsReg = try {
            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection("reports")
                .addSnapshotListener { snapshot, error ->
                    if (error == null && snapshot != null) {
                        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                            try {
                                val remoteReports = snapshot.documents.mapNotNull { it.toObject(Report::class.java) }
                                interactionRepo.updateReportsFromRemote(remoteReports)
                            } catch (_: Exception) {}
                        }
                    }
                }
        } catch (_: Exception) { null }

        onDispose {
            filmsReg?.remove()
            reportsReg?.remove()
        }
    }

    val pendingFilms = remember(films) { films.filter { it.status == FilmStatus.PENDING } }
    val approvedFilms = remember(films) { films.filter { it.status == FilmStatus.APPROVED } }
    val pendingReports = remember(reports) { reports.filter { it.status == ReportStatus.PENDING } }
    val totalViews = remember(films) { films.sumOf { it.viewsCount } }
    val totalLikes = remember(films) { films.sumOf { it.likesCount } }

    val adConfig by CineAdManager.adConfig.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "Approvals (${pendingFilms.size})",
        "Live Films (${approvedFilms.size})",
        "Reports (${pendingReports.size})",
        "App Updates",
        "Ad Monetization",
        "Platform Overview"
    )

    var filmToReject by remember { mutableStateOf<Film?>(null) }
    var filmToEditClassification by remember { mutableStateOf<Film?>(null) }
    var notificationMessage by remember { mutableStateOf<String?>(null) }

    // Classification & Content Warnings Modal
    if (filmToEditClassification != null) {
        EditClassificationDialog(
            film = filmToEditClassification ?: return,
            onDismiss = { filmToEditClassification = null },
            onSave = { newRating, warnings ->
                coroutineScope.launch {
                    val target = filmToEditClassification ?: return@launch
                    filmRepo.updateFilmClassification(target.id, newRating, warnings)
                    filmToEditClassification = null
                    notificationMessage = "✓ '${target.title}' updated: $newRating with ${warnings.size} warning(s)."
                }
            }
        )
    }



    // Rejection Reason Modal
    if (filmToReject != null) {
        RejectReasonDialog(
            film = filmToReject ?: return,
            onDismiss = { filmToReject = null },
            onConfirmReject = { reason ->
                coroutineScope.launch {
                    val rejectedFilm = filmToReject ?: return@launch
                    filmRepo.rejectFilm(rejectedFilm.id, reason)
                    filmToReject = null
                    notificationMessage = "Film '${rejectedFilm.title}' rejected. Reason saved."
                }
            }
        )
    }

    if (currentUser?.isAdmin != true) {
        Box(
            modifier = modifier.fillMaxSize().background(CineBackground).padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = CinemaRed, modifier = Modifier.size(56.dp))
                Text("Access Restricted", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "Administrator privileges are required to access the CineMora Command Center. Please sign in with an authorized administrator account.",
                    color = CineTextSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    fontSize = 14.sp
                )
                Button(
                    onClick = onSignOut,
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaGold, contentColor = Color.Black)
                ) {
                    Text("Exit / Sign In as Admin", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CineBackground)
            .statusBarsPadding()
    ) {
        // Admin Command Center Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CineSurface)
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Image(
                        painter = painterResource(R.drawable.cinemora_icon),
                        contentDescription = "Cinemora Admin",
                        modifier = Modifier.size(40.dp)
                    )
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Cinemora Admin",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Surface(
                                color = CinemaAmber.copy(alpha = 0.15f),
                                border = BorderStroke(0.5.dp, CinemaAmber.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(3.dp)
                            ) {
                                Text(
                                    text = "COMMAND CENTER",
                                    color = CinemaAmber,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.5.dp)
                                )
                            }
                        }
                        Text(
                            text = "Operations & Moderation Hub",
                            color = CineTextMuted,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }

                // Dedicated, Elegantly Styled Live Sync Button
                Surface(
                    onClick = {
                        if (!isSyncing) {
                            isSyncing = true
                            coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                filmRepo.syncCatalog(forceServer = true)
                                interactionRepo.loadAdminData()
                                kotlinx.coroutines.delay(400)
                                isSyncing = false
                                notificationMessage = "✓ Live Catalog & Reports Synced"
                            }
                        }
                    },
                    color = if (isSyncing) CinemaGold.copy(alpha = 0.25f) else CineSurfaceVariant,
                    border = BorderStroke(1.dp, if (isSyncing) CinemaGold else CineBorder),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Sync",
                            tint = CinemaGold,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isSyncing) "Syncing…" else "Live Sync",
                            color = CinemaGold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Quick KPIs (Spacious 2x2 Command Grid)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdminKpiCard(
                        icon = Icons.Rounded.HourglassTop,
                        label = "Pending Approvals",
                        value = "${pendingFilms.size}",
                        accentColor = CinemaElectricBlue,
                        modifier = Modifier.weight(1f)
                    )
                    AdminKpiCard(
                        icon = Icons.Rounded.Movie,
                        label = "Live Films",
                        value = "${approvedFilms.size}",
                        accentColor = CinemaGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdminKpiCard(
                        icon = Icons.Rounded.Visibility,
                        label = "Global Views",
                        value = NumberFormatUtils.formatCompactCount(totalViews),
                        accentColor = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    AdminKpiCard(
                        icon = Icons.Rounded.Flag,
                        label = "Open Reports",
                        value = "${reports.count { it.status == ReportStatus.PENDING }}",
                        accentColor = CinemaRed,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Sign Out / Exit Session (Placed cleanly down below the KPIs)
            OutlinedButton(
                onClick = onSignOut,
                border = BorderStroke(1.dp, CinemaRed.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = CinemaRed.copy(alpha = 0.08f),
                    contentColor = CinemaRed
                ),
                contentPadding = PaddingValues(vertical = 8.dp, horizontal = 16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Exit Admin Session & Sign Out", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Urgent Action Required Alert Banner (Founder Attention)
        if (pendingFilms.isNotEmpty()) {
            Surface(
                color = CinemaAmber.copy(alpha = 0.15f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CinemaAmber.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationImportant,
                        contentDescription = null,
                        tint = CinemaAmber,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "🚨 Attention: New Film Submission(s) Waiting",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "${pendingFilms.size} film(s) awaiting approval before appearing on Cinemora.",
                            color = CineTextSecondary,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Notification Message Pill
        if (notificationMessage != null) {
            Surface(
                color = CinemaGold.copy(alpha = 0.15f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = notificationMessage ?: "", color = CinemaGold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = { notificationMessage = null }, modifier = Modifier.size(20.dp)) {
                        Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close", tint = CinemaGold)
                    }
                }
            }
        }

        // Tab Navigation
        PrimaryScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = CineSurfaceVariant,
            contentColor = CinemaNeonCyan,
            edgePadding = 12.dp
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
                            color = if (selectedTab == index) CinemaNeonCyan else CineTextSecondary
                        )
                    }
                )
            }
        }

        // Tab Contents
        when (selectedTab) {
            0 -> PendingFilmsTab(
                pendingFilms = pendingFilms,
                onApprove = { film ->
                    coroutineScope.launch {
                        filmRepo.approveFilm(film.id)
                        notificationMessage = "✓ '${film.title}' approved and published to Cinemora."
                    }
                },
                onReject = { film -> filmToReject = film },
                onPreview = onFilmClick
            )
            1 -> ApprovedFilmsTab(
                approvedFilms = approvedFilms,
                onFilmClick = onFilmClick,
                onEditClassification = { film -> filmToEditClassification = film }
            )
            2 -> ReportsTab(
                reports = pendingReports,
                onResolve = { id, status ->
                    coroutineScope.launch {
                        interactionRepo.resolveReport(id, status)
                        notificationMessage = "✓ Report ${if (status == ReportStatus.RESOLVED) "resolved" else "dismissed"}."
                    }
                }
            )
            3 -> AppUpdateBroadcastTab(
                announcement = appUpdateAnnouncement,
                onSaveAnnouncement = { updated ->
                    coroutineScope.launch {
                        val res = interactionRepo.setAppUpdateAnnouncement(updated)
                        if (res.isSuccess) {
                            notificationMessage = if (updated.isUpdateActive) {
                                "✓ App update broadcast is now LIVE worldwide!"
                            } else {
                                "✓ App update broadcast turned OFF."
                            }
                        } else {
                            notificationMessage = "Failed to update broadcast: ${res.exceptionOrNull()?.localizedMessage}"
                        }
                    }
                }
            )
            4 -> AdMonetizationTab(
                adConfig = adConfig,
                onSaveConfig = { updated ->
                    coroutineScope.launch {
                        CineAdManager.updateAdConfig(updated)
                        notificationMessage = "✓ Ad monetization configuration updated & synced worldwide!"
                    }
                }
            )
            5 -> AdminPlatformSettingsTab(
                totalFilmsCount = films.size,
                approvedCount = approvedFilms.size,
                totalViews = totalViews
            )
        }
    }
}

@Composable
fun AdminKpiCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CineSurfaceHigh,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CineBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = accentColor.copy(alpha = 0.15f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = value,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = label,
                    color = CineTextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun PendingFilmsTab(
    pendingFilms: List<Film>,
    onApprove: (Film) -> Unit,
    onReject: (Film) -> Unit,
    onPreview: (Film) -> Unit
) {
    if (pendingFilms.isEmpty()) {
        EmptyStateView(
            icon = Icons.Rounded.CheckCircleOutline,
            title = "Moderation Queue Clear",
            subtitle = stringResource(R.string.empty_pending)
        )
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Surface(
                    color = CinemaAmber.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CinemaAmber.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.SlowMotionVideo, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(24.dp))
                        Column {
                            Text(
                                text = "Admin Checklist: Intro Video Verification",
                                color = CinemaAmber,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Check that film starts with the mandatory Cinemora intro video (00:00). If missing, tap Reject and select 'Missing official Cinemora intro video'.",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }

            items(pendingFilms, key = { it.id }) { film ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CineSurfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(film.resolvedThumbnailUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = film.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(80.dp, 55.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = film.title,
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Creator: ${film.creatorName} • ${film.genre}",
                                    color = CineTextSecondary,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "Tools: " + film.aiToolsUsed.joinToString(", "),
                                    color = CinemaGold,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Text(
                            text = film.description,
                            color = CineTextMuted,
                            fontSize = 12.sp,
                            maxLines = 2
                        )

                        // AI Disclosure and Copyright confirmation
                        Surface(
                            color = CineSurfaceHigh,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "AI Disclosure: ${film.aiPromptNotes.ifBlank { "Standard neural pipeline" }}",
                                    color = CinemaNeonCyan,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = "Copyright: Confirmed ownership by creator",
                                    color = CinemaGreen,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        // Moderation Action Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onPreview(film) },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Preview", fontSize = 12.sp)
                            }
                            Button(
                                onClick = { onReject(film) },
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed, contentColor = Color.White),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.admin_btn_reject), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { onApprove(film) },
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaGreen, contentColor = Color.Black),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1.2f)
                            ) {
                                Text(stringResource(R.string.admin_btn_approve), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ApprovedFilmsTab(
    approvedFilms: List<Film>,
    onFilmClick: (Film) -> Unit,
    onEditClassification: (Film) -> Unit
) {
    if (approvedFilms.isEmpty()) {
        EmptyStateView(
            icon = Icons.Rounded.Movie,
            title = "No Live Films",
            subtitle = "There are currently no approved films published to Cinemora."
        )
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(approvedFilms, key = { it.id }) { film ->
                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = CineSurfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.clickable { onFilmClick(film) }
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(film.resolvedThumbnailUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = film.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(60.dp, 45.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = film.title,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${film.creatorName} • ${film.viewsCount} views • ${film.contentRating}",
                                    color = CineTextSecondary,
                                    fontSize = 12.sp
                                )
                                if (film.contentWarnings.isNotEmpty()) {
                                    Text(
                                        text = "Warnings: " + film.contentWarnings.joinToString(", "),
                                        color = CinemaAmber,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }

                        // Admin Action Controls for Live Film
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onEditClassification(film) },
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(13.dp), tint = CinemaGold)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Rating: ${film.contentRating}", fontSize = 11.sp, color = CinemaGold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EditClassificationDialog(
    film: Film,
    onDismiss: () -> Unit,
    onSave: (String, List<String>) -> Unit
) {
    val ratingOptions = listOf("U", "U/A 7+", "U/A 13+", "U/A 16+", "A")
    val warningOptions = listOf("Violence", "Horror", "Strong Language", "Mature Themes")
    var selectedRating by remember { mutableStateOf(film.contentRating) }
    var selectedWarnings by remember { mutableStateOf(film.contentWarnings.toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Classification: ${film.title}", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Age Classification (CineMora Guidelines):",
                    color = CinemaGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ratingOptions.forEach { rating ->
                        val isSelected = selectedRating == rating
                        Surface(
                            color = if (isSelected) CinemaGold else CineSurfaceHigh,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (isSelected) CinemaGold else CineBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedRating = rating }
                        ) {
                            Text(
                                text = rating,
                                color = if (isSelected) Color.Black else CineTextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = CineBorder)

                Text(
                    text = "Content Warnings:",
                    color = CinemaGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                warningOptions.forEach { warning ->
                    val isChecked = selectedWarnings.contains(warning)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedWarnings = if (isChecked) selectedWarnings - warning else selectedWarnings + warning
                            }
                            .padding(vertical = 4.dp)
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                selectedWarnings = if (checked) selectedWarnings + warning else selectedWarnings - warning
                            },
                            colors = CheckboxDefaults.colors(checkedColor = CinemaGold)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = warning, color = Color.White, fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedRating, selectedWarnings.toList()) },
                colors = ButtonDefaults.buttonColors(containerColor = CinemaGold, contentColor = Color.Black)
            ) {
                Text("Save Changes", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = CineTextMuted)
            }
        },
        containerColor = CineSurfaceVariant
    )
}

@Composable
fun RestrictFilmDialog(
    film: Film,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restrict Film Streaming", color = CinemaHotPink, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Restricting \"${film.title}\" will immediately hide it from public browse, search, and playback. The filmmaker will be notified.",
                    color = CineTextSecondary,
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Restriction Reason *") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = CinemaHotPink,
                        unfocusedBorderColor = CineBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason.trim().ifBlank { "Restricted by platform administrator" }) },
                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed, contentColor = Color.White)
            ) {
                Text("Confirm Restriction", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = CineTextMuted)
            }
        },
        containerColor = CineSurfaceHigh
    )
}

@Composable
fun ReportsTab(
    reports: List<Report>,
    onResolve: (String, ReportStatus) -> Unit
) {
    if (reports.isEmpty()) {
        EmptyStateView(
            icon = Icons.Rounded.Shield,
            title = "No Pending Reports",
            subtitle = stringResource(R.string.empty_reports)
        )
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(reports, key = { it.id }) { report ->
                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = CineSurfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Report: ${report.targetTitle}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Surface(
                                color = if (report.status == ReportStatus.PENDING) CinemaRed.copy(alpha = 0.2f) else CinemaGreen.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = report.status.name,
                                    color = if (report.status == ReportStatus.PENDING) CinemaRed else CinemaGreen,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(text = "Reason: ${report.reason}", color = CinemaGold, fontSize = 12.sp)
                        if (report.details.isNotBlank()) {
                            Text(text = "Details: ${report.details}", color = CineTextSecondary, fontSize = 12.sp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { onResolve(report.id, ReportStatus.DISMISSED) }) {
                                Text("Dismiss", color = CineTextMuted, fontSize = 12.sp)
                            }
                            Button(
                                onClick = { onResolve(report.id, ReportStatus.RESOLVED) },
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaGreen, contentColor = Color.Black),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("Resolve", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun RejectReasonDialog(
    film: Film,
    onDismiss: () -> Unit,
    onConfirmReject: (String) -> Unit
) {
    val reasons = listOf(
        stringResource(R.string.admin_reason_missing_intro),
        stringResource(R.string.admin_reason_copyright),
        stringResource(R.string.admin_reason_quality),
        stringResource(R.string.admin_reason_missing_info),
        stringResource(R.string.admin_reason_guidelines),
        stringResource(R.string.admin_reason_misleading),
        stringResource(R.string.admin_reason_other)
    )
    var selectedReason by remember { mutableStateOf(reasons[0]) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CineSurfaceVariant),
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.admin_reject_dialog_title),
                    color = CinemaRed,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Rejecting '${film.title}'. Creator will receive this explanation:",
                    color = CineTextSecondary,
                    fontSize = 13.sp
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    reasons.forEach { r ->
                        val isSelected = (r == selectedReason)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSelected) CineSurfaceHigh else Color.Transparent)
                                .clickable { selectedReason = r }
                                .padding(8.dp)
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { selectedReason = r },
                                colors = RadioButtonDefaults.colors(selectedColor = CinemaRed)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = r, color = CineTextPrimary, fontSize = 12.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = CineTextMuted) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirmReject(selectedReason) },
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed, contentColor = Color.White),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Confirm Rejection", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun AppUpdateBroadcastTab(
    announcement: AppUpdateAnnouncement,
    onSaveAnnouncement: (AppUpdateAnnouncement) -> Unit
) {
    val context = LocalContext.current
    var isActive by remember(announcement) { mutableStateOf(announcement.isUpdateActive) }
    var versionName by remember(announcement) { mutableStateOf(announcement.versionName) }
    var title by remember(announcement) { mutableStateOf(announcement.title) }
    var message by remember(announcement) { mutableStateOf(announcement.message) }
    var downloadUrl by remember(announcement) { mutableStateOf(announcement.downloadUrl) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CineSurfaceVariant),
                border = BorderStroke(1.dp, if (isActive) CinemaGold else CineBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Worldwide Update Broadcast",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isActive) "BANNER IS ACTIVE FOR ALL USERS" else "Banner is currently hidden",
                                color = if (isActive) CinemaGold else CineTextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Switch(
                            checked = isActive,
                            onCheckedChange = { isActive = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CinemaGold,
                                checkedTrackColor = CinemaGold.copy(alpha = 0.3f),
                                uncheckedThumbColor = CineTextMuted,
                                uncheckedTrackColor = CineSurfaceHigh
                            )
                        )
                    }

                    HorizontalDivider(color = CineBorder)

                    Text(
                        text = "Broadcast Configuration",
                        color = CinemaGold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = versionName,
                        onValueChange = { versionName = it },
                        label = { Text("Version Name (e.g. v1.1.0)", color = CineTextSecondary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = CinemaGold,
                            unfocusedBorderColor = CineBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Banner Title", color = CineTextSecondary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = CinemaGold,
                            unfocusedBorderColor = CineBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Release Notes / Message for Users", color = CineTextSecondary) },
                        minLines = 3,
                        maxLines = 5,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = CinemaGold,
                            unfocusedBorderColor = CineBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = downloadUrl,
                        onValueChange = { downloadUrl = it },
                        label = { Text("Download / APK / Store Link", color = CineTextSecondary) },
                        placeholder = { Text("https://cinemora-web-gamma.vercel.app", color = CineTextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = CinemaGold,
                            unfocusedBorderColor = CineBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Live Banner Preview
                    Text(
                        text = "User Screen Live Preview:",
                        color = CineTextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Surface(
                        color = CinemaGold.copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = CinemaGold,
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = versionName.ifBlank { "v1.0.0" },
                                        color = Color.Black,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = title.ifBlank { "New Version Available" },
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = message.ifBlank { "Update your app for the latest features." },
                                color = CineTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val trimmedTitle = title.trim()
                            val trimmedMsg = message.trim()
                            if (isActive) {
                                CinemoraNotificationHelper.sendBroadcastNotification(
                                    context = context,
                                    title = trimmedTitle.ifBlank { "Cinemora Update Available" },
                                    message = trimmedMsg.ifBlank { "A new version of Cinemora is here! Where your film deserves a screen." }
                                )
                            }
                            onSaveAnnouncement(
                                AppUpdateAnnouncement(
                                    isUpdateActive = isActive,
                                    versionName = versionName.trim(),
                                    title = trimmedTitle,
                                    message = trimmedMsg,
                                    downloadUrl = downloadUrl.trim(),
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CinemaGold,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isActive) "Publish & Broadcast Update Worldwide" else "Save Broadcast Settings",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
@Composable
fun AdminPlatformSettingsTab(
    totalFilmsCount: Int,
    approvedCount: Int,
    totalViews: Long
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            color = CineSurfaceVariant,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = CinemaGold.copy(alpha = 0.15f),
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Public, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(20.dp))
                        }
                    }
                    Column {
                        Text(
                            text = "Cinemora Open Cinema Network",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "100% Free Platform Policy",
                            color = CinemaNeonCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Text(
                    text = "Cinemora operates as an open, free distribution network for independent creators. Film submissions, playback, milestones, and community curation are completely free with zero fees or charges.",
                    color = CineTextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(CineBorder)
                )

                // Platform Metrics Overview
                Surface(
                    color = CineSurfaceHigh,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = "TOTAL CATALOG FILMS:", color = CineTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(text = "$totalFilmsCount title(s)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = "LIVE APPROVED FILMS:", color = CineTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(text = "$approvedCount live", color = CinemaGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = "GLOBAL AUDIENCE ENGAGEMENT:", color = CineTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(text = "${NumberFormatUtils.formatCompactCount(totalViews)} views", color = CinemaGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = "MONETIZATION & FEES:", color = CineTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(text = "₹0 • Free For All", color = CinemaNeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdMonetizationTab(
    adConfig: CineAdConfig,
    onSaveConfig: (CineAdConfig) -> Unit
) {
    var isAdsEnabled by remember(adConfig) { mutableStateOf(adConfig.isAdsEnabled) }

    var enableDirectSponsor by remember(adConfig) { mutableStateOf(adConfig.enableDirectSponsor) }
    var adSourceMode by remember(adConfig) { mutableStateOf(adConfig.adSourceMode.ifBlank { "BOTH" }) }
    var adAudienceMode by remember(adConfig) { mutableStateOf(adConfig.adAudienceMode.ifBlank { "AUTO_AGE" }) }
    var vastTagAllAges by remember(adConfig) { mutableStateOf(adConfig.vastTagAllAges) }
    var vastTag18Plus by remember(adConfig) { mutableStateOf(adConfig.vastTag18Plus) }
    var enableMidRoll by remember(adConfig) { mutableStateOf(adConfig.enableMidRoll) }
    var midRollIntervalMinutes by remember(adConfig) { mutableIntStateOf(adConfig.midRollIntervalMinutes.coerceIn(5, 120)) }
    var sponsorAdsList by remember(adConfig) { mutableStateOf(adConfig.sponsorAds.toMutableList()) }

    var showAddSponsorDialog by remember { mutableStateOf(false) }
    var editingSponsorAdIndex by remember { mutableStateOf<Int?>(null) }
    var previewSponsorAd by remember { mutableStateOf<CineSponsorAd?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Master Control Card
        Surface(
            color = CineSurfaceVariant,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, if (isAdsEnabled) CinemaGold.copy(alpha = 0.5f) else CineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = if (isAdsEnabled) CinemaGold.copy(alpha = 0.15f) else CineSurfaceHigh,
                            shape = CircleShape,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MonetizationOn,
                                    contentDescription = null,
                                    tint = if (isAdsEnabled) CinemaGold else CineTextMuted,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Pre-Roll Ad Engine",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isAdsEnabled) "ACTIVE • Dynamic Multi-Ad System" else "DISABLED • Ad-Free Playback",
                                color = if (isAdsEnabled) CinemaGreen else CinemaRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Switch(
                        checked = isAdsEnabled,
                        onCheckedChange = { isAdsEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CinemaGold,
                            checkedTrackColor = CinemaGold.copy(alpha = 0.3f),
                            uncheckedThumbColor = CineTextMuted,
                            uncheckedTrackColor = CineSurfaceHigh
                        )
                    )
                }

                // Strict UI Ad-Free Guarantee Banner
                Surface(
                    color = CinemaNeonCyan.copy(alpha = 0.1f),
                    border = BorderStroke(0.5.dp, CinemaNeonCyan.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = CinemaNeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Zero Scam / Zero Redirect Guarantee: External web redirects and static banners are completely removed. All ads play natively inside the app with full-screen video and skip countdowns.",
                            color = CineTextPrimary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        }

        // Ad Source Mode & Age-Targeted Delivery Settings Card
        Surface(
            color = CineSurfaceVariant,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Ad Source, Age Targeting & VAST Network",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )

                Text("Ad Source Mode", color = CineTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "BOTH" to "Both",
                        "DIRECT_ONLY" to "Direct Only",
                        "VAST_ONLY" to "VAST Only"
                    ).forEach { (key, label) ->
                        val selected = adSourceMode == key
                        FilterChip(
                            selected = selected,
                            onClick = {
                                adSourceMode = key
                                enableDirectSponsor = key != "VAST_ONLY"
                            },
                            label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CinemaGold,
                                selectedLabelColor = Color.Black,
                                containerColor = CineSurfaceHigh,
                                labelColor = CineTextSecondary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text("Age Targeting Mode", color = CineTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "AUTO_AGE" to "Age-Based (Auto)",
                            "BOTH" to "Both Pools (18+)"
                        ).forEach { (key, label) ->
                            val selected = adAudienceMode == key
                            FilterChip(
                                selected = selected,
                                onClick = { adAudienceMode = key },
                                label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CinemaGold,
                                    selectedLabelColor = Color.Black,
                                    containerColor = CineSurfaceHigh,
                                    labelColor = CineTextSecondary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "ALL_AGES_ONLY" to "Below 18 / All Ages",
                            "ADULTS_ONLY" to "18+ Only"
                        ).forEach { (key, label) ->
                            val selected = adAudienceMode == key
                            FilterChip(
                                selected = selected,
                                onClick = { adAudienceMode = key },
                                label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (key == "ADULTS_ONLY") CinemaRed else CinemaGreen,
                                    selectedLabelColor = Color.White,
                                    containerColor = CineSurfaceHigh,
                                    labelColor = CineTextSecondary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                val vastFieldColors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = CinemaGold,
                    unfocusedBorderColor = CineBorder,
                    focusedLabelColor = CinemaGold,
                    unfocusedLabelColor = CineTextMuted,
                    cursorColor = CinemaGold
                )

                OutlinedTextField(
                    value = vastTagAllAges,
                    onValueChange = { vastTagAllAges = it },
                    label = { Text("Below 18 / All-Ages VAST XML Tag URL (HTTPS)") },
                    placeholder = { Text("https://your-vast-network.com/vast.xml") },
                    singleLine = true,
                    colors = vastFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = vastTag18Plus,
                    onValueChange = { vastTag18Plus = it },
                    label = { Text("18+ Adults VAST XML Tag URL (HTTPS)") },
                    placeholder = { Text("https://your-adult-vast-network.com/vast-18plus.xml") },
                    supportingText = {
                        Text("Strictly blocked for under-18 viewer accounts.", color = CineTextMuted, fontSize = 10.sp)
                    },
                    singleLine = true,
                    colors = vastFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = CineBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Watch-Time Mid-Roll Breaks", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Plays extra ad break during long films", color = CineTextMuted, fontSize = 10.sp)
                    }
                    Switch(
                        checked = enableMidRoll,
                        onCheckedChange = { enableMidRoll = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CinemaGold,
                            checkedTrackColor = CinemaGold.copy(alpha = 0.3f),
                            uncheckedThumbColor = CineTextMuted,
                            uncheckedTrackColor = CineSurfaceHigh
                        )
                    )
                }

                if (enableMidRoll) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mid-Roll Interval (mins):", color = CineTextSecondary, fontSize = 12.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalIconButton(
                                onClick = { if (midRollIntervalMinutes > 5) midRollIntervalMinutes -= 5 },
                                modifier = Modifier.size(28.dp)
                            ) { Text("-", fontWeight = FontWeight.Bold) }
                            Text("${midRollIntervalMinutes}m", color = CinemaGold, fontWeight = FontWeight.Bold)
                            FilledTonalIconButton(
                                onClick = { if (midRollIntervalMinutes < 120) midRollIntervalMinutes += 5 },
                                modifier = Modifier.size(28.dp)
                            ) { Text("+", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }

        // Cinemora Dynamic In-App Video Pre-Roll Pool
        Surface(
            color = CineSurfaceVariant,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, if (enableDirectSponsor) CinemaGold.copy(alpha = 0.4f) else CineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = CinemaGold.copy(alpha = 0.15f),
                            shape = CircleShape,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(20.dp))
                            }
                        }
                        Column {
                            Text(
                                text = "Cinemora Video Pre-Roll Pool",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${sponsorAdsList.count { it.enabled }} Active Rotating Video Ads",
                                color = CinemaGold,
                                fontSize = 10.sp
                            )
                        }
                    }
                    Switch(
                        checked = enableDirectSponsor,
                        onCheckedChange = { enableDirectSponsor = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CinemaGold,
                            checkedTrackColor = CinemaGold.copy(alpha = 0.3f),
                            uncheckedThumbColor = CineTextMuted,
                            uncheckedTrackColor = CineSurfaceHigh
                        )
                    )
                }

                if (enableDirectSponsor) {
                    Text(
                        text = "Every time a user watches a film, the engine dynamically selects a different video ad from this pool. Viewers never see the same ad repeatedly!",
                        color = CineTextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )

                    if (sponsorAdsList.isEmpty()) {
                        Surface(
                            color = CineSurfaceHigh,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, CineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Videocam,
                                    contentDescription = null,
                                    tint = CineTextMuted,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "No Promotional Ads Configured",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Films will play directly without pre-roll ads. Tap '+ Add Custom Video Ad' below to add your first sponsor video.",
                                    color = CineTextMuted,
                                    fontSize = 11.sp,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    } else {
                        // List of Rotating Video Ads
                        sponsorAdsList.forEachIndexed { index, ad ->
                            Surface(
                                color = CineSurfaceHigh,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(0.5.dp, if (ad.enabled) CinemaGold.copy(alpha = 0.4f) else CineBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f, fill = false)
                                        ) {
                                            Surface(
                                                color = CinemaGold,
                                                shape = RoundedCornerShape(3.dp)
                                            ) {
                                                Text(
                                                    text = "AD #${index + 1}",
                                                    color = Color.Black,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                            Surface(
                                                color = when (ad.ageGroup) {
                                                    "ADULTS_ONLY" -> CinemaRed.copy(alpha = 0.25f)
                                                    "BOTH" -> CinemaNeonCyan.copy(alpha = 0.2f)
                                                    else -> CinemaGreen.copy(alpha = 0.2f)
                                                },
                                                shape = RoundedCornerShape(3.dp)
                                            ) {
                                                Text(
                                                    text = when (ad.ageGroup) {
                                                        "ADULTS_ONLY" -> "18+"
                                                        "BOTH" -> "ALL+18"
                                                        else -> "ALL"
                                                    },
                                                    color = when (ad.ageGroup) {
                                                        "ADULTS_ONLY" -> CinemaRed
                                                        "BOTH" -> CinemaNeonCyan
                                                        else -> CinemaGreen
                                                    },
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = ad.title.ifBlank { "Untitled Ad" },
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            // Preview / Test Ad
                                            IconButton(
                                                onClick = { previewSponsorAd = ad },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.PlayCircle,
                                                    contentDescription = "Test Play Ad",
                                                    tint = CinemaGold,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }

                                            // Edit Ad
                                            IconButton(
                                                onClick = { editingSponsorAdIndex = index },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Edit,
                                                    contentDescription = "Edit Ad",
                                                    tint = CinemaNeonCyan,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }

                                            Switch(
                                                checked = ad.enabled,
                                                onCheckedChange = { isEnabled ->
                                                    val updated = sponsorAdsList.toMutableList()
                                                    updated[index] = ad.copy(enabled = isEnabled)
                                                    sponsorAdsList = updated
                                                },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = CinemaGold,
                                                    checkedTrackColor = CinemaGold.copy(alpha = 0.3f)
                                                ),
                                                modifier = Modifier.scale(0.75f)
                                            )

                                            IconButton(
                                                onClick = {
                                                    val updated = sponsorAdsList.toMutableList()
                                                    updated.removeAt(index)
                                                    sponsorAdsList = updated
                                                },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CinemaRed, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }

                                    val isDriveUrl = ad.videoUrl.contains("drive.google.com") || ad.videoUrl.contains("drive.usercontent")
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            color = if (isDriveUrl) CinemaNeonCyan.copy(alpha = 0.15f) else CinemaGold.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(3.dp)
                                        ) {
                                            Text(
                                                text = if (isDriveUrl) "Google Drive Stream" else "Direct MP4",
                                                color = if (isDriveUrl) CinemaNeonCyan else CinemaGold,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = ad.videoUrl,
                                            color = CineTextMuted,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Skip in: ${ad.skipSeconds}s",
                                            color = CinemaGold,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (ad.targetUrl.isNotBlank()) "Link: ${ad.targetUrl}" else "No Click Link",
                                            color = CinemaNeonCyan,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Add New Sponsor Button
                    OutlinedButton(
                        onClick = { showAddSponsorDialog = true },
                        border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CinemaGold.copy(alpha = 0.08f),
                            contentColor = CinemaGold
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("+ Add Custom Video Ad (Google Drive / MP4)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        // Save & Deploy Button
        Button(
            onClick = {
                onSaveConfig(
                    CineAdConfig(
                        isAdsEnabled = isAdsEnabled,
                        enableDirectSponsor = adSourceMode != "VAST_ONLY" && enableDirectSponsor,
                        adSourceMode = adSourceMode,
                        adAudienceMode = adAudienceMode,
                        vastTagAllAges = vastTagAllAges.trim(),
                        vastTag18Plus = vastTag18Plus.trim(),
                        enableMidRoll = enableMidRoll,
                        midRollIntervalMinutes = midRollIntervalMinutes.coerceIn(5, 120),
                        sponsorAds = sponsorAdsList
                    )
                )
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = CinemaGold,
                contentColor = Color.Black
            ),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 24.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Save,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Save & Sync Ad Config Worldwide",
                fontWeight = FontWeight.Bold
            )
        }
    }

    val dialogFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedBorderColor = CinemaGold,
        unfocusedBorderColor = CineBorder,
        focusedLabelColor = CinemaGold,
        unfocusedLabelColor = CineTextMuted,
        cursorColor = CinemaGold
    )

    // Modal to add a new rotating sponsor/promotional video
    if (showAddSponsorDialog) {
        var newTitle by remember { mutableStateOf("") }
        var newVideoUrl by remember { mutableStateOf("") }
        var newTargetUrl by remember { mutableStateOf("") }
        var newSkipSeconds by remember { mutableIntStateOf(5) }
        var newAgeGroup by remember { mutableStateOf("ALL_AGES") }

        val isDrive = newVideoUrl.contains("drive.google.com") || newVideoUrl.contains("drive.usercontent")

        AlertDialog(
            onDismissRequest = { showAddSponsorDialog = false },
            title = { Text("Add Promotional Video", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Brand / Title") },
                        placeholder = { Text("e.g. Cinemora Special Promo") },
                        singleLine = true,
                        colors = dialogFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newVideoUrl,
                        onValueChange = { newVideoUrl = it },
                        label = { Text("Video URL (Google Drive / MP4)") },
                        placeholder = { Text("Paste Google Drive sharing link or .mp4 URL") },
                        supportingText = {
                            if (isDrive) {
                                Text("✓ Google Drive Link Detected • Direct stream will be used automatically", color = CinemaGreen, fontSize = 10.sp)
                            } else {
                                Text("Supports Google Drive sharing links & direct MP4 streams", color = CineTextMuted, fontSize = 10.sp)
                            }
                        },
                        singleLine = true,
                        colors = dialogFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newTargetUrl,
                        onValueChange = { newTargetUrl = it },
                        label = { Text("Learn More Website Link") },
                        placeholder = { Text("https://example.com") },
                        singleLine = true,
                        colors = dialogFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Skip Countdown:", color = Color.White, fontSize = 12.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalIconButton(
                                onClick = { if (newSkipSeconds > 1) newSkipSeconds-- },
                                modifier = Modifier.size(28.dp)
                            ) { Text("-", fontWeight = FontWeight.Bold) }
                            Text("${newSkipSeconds}s", color = CinemaGold, fontWeight = FontWeight.Bold)
                            FilledTonalIconButton(
                                onClick = { if (newSkipSeconds < 30) newSkipSeconds++ },
                                modifier = Modifier.size(28.dp)
                            ) { Text("+", fontWeight = FontWeight.Bold) }
                        }
                    }
                    Text("Audience Age Target:", color = Color.White, fontSize = 12.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ALL_AGES" to "Below 18", "ADULTS_ONLY" to "18+ Only", "BOTH" to "Both").forEach { (k, lbl) ->
                            FilterChip(
                                selected = newAgeGroup == k,
                                onClick = { newAgeGroup = k },
                                label = { Text(lbl, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (k == "ADULTS_ONLY") CinemaRed else CinemaGold,
                                    selectedLabelColor = if (k == "ADULTS_ONLY") Color.White else Color.Black
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newVideoUrl.isNotBlank()) {
                            val updated = sponsorAdsList.toMutableList()
                            updated.add(
                                CineSponsorAd(
                                    id = "ad_${System.currentTimeMillis()}",
                                    title = newTitle.trim().ifBlank { "Promotional Video #${updated.size + 1}" },
                                    videoUrl = newVideoUrl.trim(),
                                    targetUrl = newTargetUrl.trim(),
                                    skipSeconds = newSkipSeconds,
                                    enabled = true,
                                    ageGroup = newAgeGroup
                                )
                            )
                            sponsorAdsList = updated
                            showAddSponsorDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaGold, contentColor = Color.Black)
                ) {
                    Text("Add Ad to Pool", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddSponsorDialog = false }) {
                    Text("Cancel", color = CineTextMuted)
                }
            },
            containerColor = CineSurfaceHigh
        )
    }

    // Modal to edit an existing promotional video
    if (editingSponsorAdIndex != null && editingSponsorAdIndex!! in sponsorAdsList.indices) {
        val targetIndex = editingSponsorAdIndex!!
        val currentAd = sponsorAdsList[targetIndex]
        var editTitle by remember(currentAd.id, targetIndex) { mutableStateOf(currentAd.title) }
        var editVideoUrl by remember(currentAd.id, targetIndex) { mutableStateOf(currentAd.videoUrl) }
        var editTargetUrl by remember(currentAd.id, targetIndex) { mutableStateOf(currentAd.targetUrl) }
        var editSkipSeconds by remember(currentAd.id, targetIndex) { mutableIntStateOf(currentAd.skipSeconds) }
        var editAgeGroup by remember(currentAd.id, targetIndex) { mutableStateOf(currentAd.ageGroup.ifBlank { "ALL_AGES" }) }

        val isDrive = editVideoUrl.contains("drive.google.com") || editVideoUrl.contains("drive.usercontent")

        AlertDialog(
            onDismissRequest = { editingSponsorAdIndex = null },
            title = { Text("Edit Promotional Video", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("Brand / Title") },
                        singleLine = true,
                        colors = dialogFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editVideoUrl,
                        onValueChange = { editVideoUrl = it },
                        label = { Text("Video URL (Google Drive / MP4)") },
                        supportingText = {
                            if (isDrive) {
                                Text("✓ Google Drive Link Detected • Direct stream will be used automatically", color = CinemaGreen, fontSize = 10.sp)
                            } else {
                                Text("Supports Google Drive sharing links & direct MP4 streams", color = CineTextMuted, fontSize = 10.sp)
                            }
                        },
                        singleLine = true,
                        colors = dialogFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editTargetUrl,
                        onValueChange = { editTargetUrl = it },
                        label = { Text("Learn More Website Link") },
                        singleLine = true,
                        colors = dialogFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Skip Countdown:", color = Color.White, fontSize = 12.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalIconButton(
                                onClick = { if (editSkipSeconds > 1) editSkipSeconds-- },
                                modifier = Modifier.size(28.dp)
                            ) { Text("-", fontWeight = FontWeight.Bold) }
                            Text("${editSkipSeconds}s", color = CinemaGold, fontWeight = FontWeight.Bold)
                            FilledTonalIconButton(
                                onClick = { if (editSkipSeconds < 30) editSkipSeconds++ },
                                modifier = Modifier.size(28.dp)
                            ) { Text("+", fontWeight = FontWeight.Bold) }
                        }
                    }
                    Text("Audience Age Target:", color = Color.White, fontSize = 12.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ALL_AGES" to "Below 18", "ADULTS_ONLY" to "18+ Only", "BOTH" to "Both").forEach { (k, lbl) ->
                            FilterChip(
                                selected = editAgeGroup == k,
                                onClick = { editAgeGroup = k },
                                label = { Text(lbl, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (k == "ADULTS_ONLY") CinemaRed else CinemaGold,
                                    selectedLabelColor = if (k == "ADULTS_ONLY") Color.White else Color.Black
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editVideoUrl.isNotBlank()) {
                            val updated = sponsorAdsList.toMutableList()
                            updated[targetIndex] = currentAd.copy(
                                title = editTitle.trim().ifBlank { "Promotional Video #${targetIndex + 1}" },
                                videoUrl = editVideoUrl.trim(),
                                targetUrl = editTargetUrl.trim(),
                                skipSeconds = editSkipSeconds,
                                ageGroup = editAgeGroup
                            )
                            sponsorAdsList = updated
                            editingSponsorAdIndex = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaGold, contentColor = Color.Black)
                ) {
                    Text("Save Changes", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSponsorAdIndex = null }) {
                    Text("Cancel", color = CineTextMuted)
                }
            },
            containerColor = CineSurfaceHigh
        )
    }

    // Interactive Full-Screen Test / Preview Dialog
    if (previewSponsorAd != null) {
        DirectSponsorAdDialog(
            sponsorAd = previewSponsorAd!!,
            onAdFinished = { previewSponsorAd = null }
        )
    }
}
