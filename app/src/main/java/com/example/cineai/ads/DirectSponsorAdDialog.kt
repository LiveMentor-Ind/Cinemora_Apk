package com.example.cineai.ads

import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.cineai.data.model.CineSponsorAd
import com.example.cineai.theme.CinemaGold
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun DirectSponsorAdDialog(
    sponsorAd: CineSponsorAd,
    onAdFinished: () -> Unit
) {
    val resolved = remember(sponsorAd.id, sponsorAd.videoUrl, sponsorAd.skipSeconds, sponsorAd.title, sponsorAd.targetUrl) {
        ResolvedPlayableAd(
            id = sponsorAd.id,
            title = sponsorAd.title,
            mediaUrl = sponsorAd.videoUrl,
            targetUrl = sponsorAd.targetUrl,
            skipSeconds = sponsorAd.skipSeconds.coerceIn(0, 30),
            isVast = false,
            isMidRoll = false
        )
    }
    DirectSponsorAdDialog(resolvedAd = resolved, onAdFinished = onAdFinished)
}

@OptIn(UnstableApi::class)
@Composable
fun DirectSponsorAdDialog(
    resolvedAd: ResolvedPlayableAd,
    onAdFinished: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val totalSeconds = remember(resolvedAd.id) { resolvedAd.skipSeconds.coerceIn(0, 30) }
    var remainingSeconds by remember(resolvedAd.id) { mutableIntStateOf(totalSeconds) }
    var canSkip by remember(resolvedAd.id) { mutableStateOf(totalSeconds == 0) }
    var isMuted by remember { mutableStateOf(false) }

    var impFired by remember(resolvedAd.id) { mutableStateOf(false) }
    var startFired by remember(resolvedAd.id) { mutableStateOf(false) }
    var q1Fired by remember(resolvedAd.id) { mutableStateOf(false) }
    var q2Fired by remember(resolvedAd.id) { mutableStateOf(false) }
    var q3Fired by remember(resolvedAd.id) { mutableStateOf(false) }
    var completeFired by remember(resolvedAd.id) { mutableStateOf(false) }

    val resolvedVideoUrl = remember(resolvedAd.mediaUrl) {
        val trimmed = resolvedAd.mediaUrl.trim()
        if (com.example.cineai.player.VideoResolver.isGoogleDriveUrl(trimmed)) {
            com.example.cineai.player.VideoResolver.extractGoogleDriveDirectStream(trimmed)
        } else {
            trimmed
        }
    }

    val exoPlayer = remember(resolvedAd.id, resolvedVideoUrl) {
        ExoPlayer.Builder(context).build().apply {
            val mediaItemBuilder = MediaItem.Builder().setUri(Uri.parse(resolvedVideoUrl))
            if (resolvedVideoUrl.contains("drive.usercontent.google.com") || resolvedVideoUrl.contains("drive.google.com")) {
                mediaItemBuilder.setMimeType(androidx.media3.common.MimeTypes.VIDEO_MP4)
            }
            setMediaItem(mediaItemBuilder.build())
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying && resolvedAd.isVast) {
                    if (!impFired) {
                        impFired = true
                        coroutineScope.launch { VastAdResolver.fireBeacons(resolvedAd.impressions) }
                    }
                    if (!startFired) {
                        startFired = true
                        coroutineScope.launch { VastAdResolver.fireBeacons(resolvedAd.trackingStart) }
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    if (resolvedAd.isVast && !completeFired) {
                        completeFired = true
                        coroutineScope.launch { VastAdResolver.fireBeacons(resolvedAd.trackingComplete) }
                    }
                    onAdFinished()
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                // Graceful fallback: If custom video stream fails or is restricted, don't trap viewer
                onAdFinished()
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.stop()
            exoPlayer.release()
        }
    }

    // Track VAST quartiles every 500ms while playing
    LaunchedEffect(resolvedAd.id, resolvedAd.isVast) {
        if (!resolvedAd.isVast) return@LaunchedEffect
        while (!completeFired) {
            delay(500L)
            val dur = exoPlayer.duration
            val pos = exoPlayer.currentPosition
            if (dur > 0L && pos >= 0L) {
                val pct = pos.toFloat() / dur.toFloat()
                if (!q1Fired && pct >= 0.25f) {
                    q1Fired = true
                    coroutineScope.launch { VastAdResolver.fireBeacons(resolvedAd.trackingFirstQuartile) }
                }
                if (!q2Fired && pct >= 0.50f) {
                    q2Fired = true
                    coroutineScope.launch { VastAdResolver.fireBeacons(resolvedAd.trackingMidpoint) }
                }
                if (!q3Fired && pct >= 0.75f) {
                    q3Fired = true
                    coroutineScope.launch { VastAdResolver.fireBeacons(resolvedAd.trackingThirdQuartile) }
                }
            }
        }
    }

    // Reliable countdown ticker - always resets when resolvedAd.id changes
    LaunchedEffect(resolvedAd.id) {
        remainingSeconds = totalSeconds
        canSkip = totalSeconds == 0
        while (remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
        }
        canSkip = true
    }

    Dialog(
        onDismissRequest = {
            if (canSkip) onAdFinished()
        },
        properties = DialogProperties(
            dismissOnBackPress = canSkip,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Top Header: Sponsor Badge + MUTE + Floating Countdown Chip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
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
                            text = if (resolvedAd.isMidRoll) "AD BREAK" else "AD • 1 of 1",
                            color = Color.Black,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = resolvedAd.title.ifBlank { "Cinemora Partner" },
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Top Countdown Pill (ALWAYS VISIBLE & PROMINENT)
                    Surface(
                        color = Color.Black.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, if (canSkip) CinemaGold else Color.White.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HourglassTop,
                                contentDescription = null,
                                tint = if (canSkip) CinemaGold else Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (canSkip) "Skip Ready" else "${remainingSeconds}s",
                                color = if (canSkip) CinemaGold else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Mute / Unmute Button
                    IconButton(
                        onClick = {
                            isMuted = !isMuted
                            exoPlayer.volume = if (isMuted) 0f else 1f
                        },
                        colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Black.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeMute else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Mute",
                            tint = Color.White
                        )
                    }
                }
            }

            // Bottom Action Bar: Learn More Button & Skip Ad Button
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) {
                // Countdown Progress Indicator
                LinearProgressIndicator(
                    progress = {
                        val denom = maxOf(1, totalSeconds).toFloat()
                        val elapsed = (totalSeconds - remainingSeconds).toFloat()
                        (elapsed / denom).coerceIn(0f, 1f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = CinemaGold,
                    trackColor = Color.White.copy(alpha = 0.2f)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Visit Sponsor / Learn More Button
                    if (resolvedAd.targetUrl.isNotBlank()) {
                        Button(
                            onClick = {
                                if (resolvedAd.isVast && resolvedAd.clickTrackings.isNotEmpty()) {
                                    coroutineScope.launch { VastAdResolver.fireBeacons(resolvedAd.clickTrackings) }
                                }
                                try {
                                    val rawUrl = resolvedAd.targetUrl.trim()
                                    val target = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) rawUrl else "https://$rawUrl"
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                                        addCategory(Intent.CATEGORY_BROWSABLE)
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                    context.startActivity(intent)
                                } catch (_: Exception) {}
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.9f),
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Learn More", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    // Skip Ad Button / Countdown (ALWAYS VISIBLE & GLOWING)
                    if (canSkip) {
                        Button(
                            onClick = {
                                if (resolvedAd.isVast && resolvedAd.trackingSkip.isNotEmpty()) {
                                    coroutineScope.launch { VastAdResolver.fireBeacons(resolvedAd.trackingSkip) }
                                }
                                onAdFinished()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CinemaGold,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text("Skip Ad", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    } else {
                        Surface(
                            color = Color.Black.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Skip in ${remainingSeconds}s",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
