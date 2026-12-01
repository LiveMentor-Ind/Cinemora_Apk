package com.example.cineai.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.cineai.R
import com.example.cineai.data.model.Film
import com.example.cineai.data.model.VideoSourceType
import com.example.cineai.theme.*
import kotlinx.coroutines.delay

fun isNetworkConnected(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } else {
        @Suppress("DEPRECATION")
        cm.activeNetworkInfo?.isConnected == true
    }
}

enum class PlaybackDiagnosis {
    NO_INTERNET,           // No Wi-Fi or cellular network connection on device
    DRIVE_BANDWIDTH_LIMIT, // Online, but Google Drive streaming bandwidth/rate-limit hit
    STREAM_INTERRUPTED     // Online, but transient stream/connection failure
}

@Composable
fun PlaybackErrorOverlay(
    diagnosis: PlaybackDiagnosis,
    onRetry: () -> Unit,
    onSwitchToWeb: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val (icon, badgeText, title, message) = when (diagnosis) {
        PlaybackDiagnosis.NO_INTERNET -> Quadruple(
            Icons.Rounded.WifiOff,
            "CONNECTIVITY NOTICE",
            "No Internet Connection",
            "Your Android device is not connected to the internet. Please check your Wi-Fi or mobile data network and tap Retry."
        )
        PlaybackDiagnosis.DRIVE_BANDWIDTH_LIMIT -> Quadruple(
            Icons.Rounded.CloudOff,
            "GOOGLE DRIVE BANDWIDTH",
            "Streaming Bandwidth Limit Reached",
            "High viewer traffic has temporarily consumed today's Google Drive streaming bandwidth for this film. Tap Retry to reconnect, or try screening again shortly."
        )
        PlaybackDiagnosis.STREAM_INTERRUPTED -> Quadruple(
            Icons.Rounded.Warning,
            "STREAMING NOTICE",
            "Stream Temporarily Interrupted",
            "The cinema playback connection was interrupted. Tap Retry to reconnect and resume watching."
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.95f))
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.widthIn(max = 440.dp)
        ) {
            Surface(
                color = CinemaAmber.copy(alpha = 0.12f),
                shape = CircleShape,
                border = BorderStroke(1.dp, CinemaAmber.copy(alpha = 0.45f)),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = CinemaAmber,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Surface(
                color = CinemaAmber.copy(alpha = 0.14f),
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(0.5.dp, CinemaAmber.copy(alpha = 0.5f))
            ) {
                Text(
                    text = badgeText,
                    color = CinemaAmber,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            Text(
                text = title,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Text(
                text = message,
                color = CineTextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaGold, contentColor = Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(44.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.player_retry),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                if (onSwitchToWeb != null) {
                    Button(
                        onClick = onSwitchToWeb,
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaNeonCyan, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Universal Player",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

enum class PlayerEngine {
    GOOGLE_DRIVE_STREAM,
    NATIVE_EXOPLAYER
}

@OptIn(UnstableApi::class)
@Composable
fun CineVideoPlayer(
    film: Film,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = true,
    externalPaused: Boolean = false,
    viewThresholdSeconds: Int = 15,
    onQualifiedView: (String) -> Unit = {},
    isFullscreen: Boolean = false,
    onToggleFullscreen: (() -> Unit)? = null,
    onCloseFullscreen: (() -> Unit)? = null
) {
    var forceWebEngine by remember(film.id) { mutableStateOf(false) }
    val isGoogleDrive = remember(film.videoUrl, film.videoSourceType) {
        VideoResolver.isGoogleDriveUrl(film.videoUrl) || film.videoSourceType == VideoSourceType.GOOGLE_DRIVE
    }

    if (forceWebEngine && isGoogleDrive) {
        GoogleDriveCinemaPlayer(
            film = film,
            modifier = modifier.fillMaxSize(),
            externalPaused = externalPaused,
            viewThresholdSeconds = viewThresholdSeconds,
            onQualifiedView = onQualifiedView,
            isFullscreen = isFullscreen,
            onToggleFullscreen = onToggleFullscreen,
            onCloseFullscreen = onCloseFullscreen,
            onSwitchToNative = { forceWebEngine = false }
        )
    } else {
        NativeExoPlayerCinemaPlayer(
            film = film,
            autoPlay = autoPlay,
            externalPaused = externalPaused,
            viewThresholdSeconds = viewThresholdSeconds,
            onQualifiedView = onQualifiedView,
            isFullscreen = isFullscreen,
            onToggleFullscreen = onToggleFullscreen,
            onCloseFullscreen = onCloseFullscreen,
            onFallbackToWeb = { forceWebEngine = true },
            modifier = modifier.fillMaxSize()
        )
    }
}

/**
 * Dedicated Google Drive Cinema Player with 100% custom Netflix / Prime Video UI.
 * Completely strips and hides all Google Drive / YouTube menus, buttons, and popouts.
 * Directly controls playback, rewind 10s, forward 10s, and scrubbing via native Compose controls.
 */
@Composable
fun GoogleDriveCinemaPlayer(
    film: Film,
    modifier: Modifier = Modifier,
    externalPaused: Boolean = false,
    viewThresholdSeconds: Int = 15,
    onQualifiedView: (String) -> Unit = {},
    isFullscreen: Boolean = false,
    onToggleFullscreen: (() -> Unit)? = null,
    onCloseFullscreen: (() -> Unit)? = null,
    onSwitchToNative: () -> Unit = {}
) {
    val context = LocalContext.current
    val previewUrl = remember(film.videoUrl) {
        VideoResolver.getGoogleDrivePreviewUrl(film.videoUrl)
    }
    val isGoogleDrive = remember(film.videoUrl, film.videoSourceType) {
        VideoResolver.isGoogleDriveUrl(film.videoUrl) || film.videoSourceType == VideoSourceType.GOOGLE_DRIVE
    }

    var isLoading by remember { mutableStateOf(false) }
    var hasError by remember { mutableStateOf(false) }
    var playbackDiagnosis by remember { mutableStateOf<PlaybackDiagnosis?>(null) }
    var isPlaying by remember { mutableStateOf(true) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var totalDurationMs by remember { mutableLongStateOf(film.durationSeconds * 1000L) }
    var showControls by remember { mutableStateOf(true) }
    var isCinemaFill by remember { mutableStateOf(false) }
    var fillFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var areCaptionsEnabled by remember { mutableStateOf(false) }
    var captionFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var qualifiedViewLogged by remember { mutableStateOf(false) }
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }

    // Quick auto-dismiss for loading indicator so video is never blocked
    LaunchedEffect(previewUrl) {
        delay(600)
        isLoading = false
    }

    LaunchedEffect(externalPaused, webViewInstance) {
        val wv = webViewInstance ?: return@LaunchedEffect
        if (externalPaused) {
            wv.evaluateJavascript("document.querySelectorAll('video').forEach(v=>v.pause());", null)
        } else {
            wv.evaluateJavascript("document.querySelectorAll('video').forEach(v=>v.play());", null)
        }
    }

    LaunchedEffect(fillFeedbackMessage) {
        if (fillFeedbackMessage != null) {
            delay(1800)
            fillFeedbackMessage = null
        }
    }

    LaunchedEffect(captionFeedbackMessage) {
        if (captionFeedbackMessage != null) {
            delay(1800)
            captionFeedbackMessage = null
        }
    }

    // Auto-hide controls after 3.5s of playback (Netflix / Prime Video style)
    LaunchedEffect(showControls, isPlaying) {
        if (showControls && isPlaying) {
            delay(3500)
            showControls = false
        }
    }

    // Teardown playback and release all WebView resources immediately upon exit
    DisposableEffect(Unit) {
        onDispose {
            try {
                webViewInstance?.let { wv ->
                    wv.stopLoading()
                    wv.loadUrl("about:blank")
                    wv.onPause()
                    (wv.parent as? ViewGroup)?.removeView(wv)
                    wv.removeAllViews()
                    wv.destroy()
                }
                webViewInstance = null
            } catch (_: Exception) {}
        }
    }

    // Script to completely suppress Google Drive / YouTube web controls and fill screen cleanly
    val cinemaScript = remember {
        """
        (function() {
            var meta = document.querySelector('meta[name="viewport"]');
            if (!meta) {
                meta = document.createElement('meta');
                meta.name = 'viewport';
                document.head.appendChild(meta);
            }
            meta.content = 'width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no';

            var existingStyle = document.getElementById('cine-cinema-clean-style');
            if (!existingStyle) {
                var style = document.createElement('style');
                style.id = 'cine-cinema-clean-style';
                style.type = 'text/css';
                style.innerHTML = `
                    * { -webkit-tap-highlight-color: transparent !important; }
                    html, body {
                        position: fixed !important;
                        top: 0 !important;
                        left: 0 !important;
                        width: 100vw !important;
                        height: 100vh !important;
                        max-width: 100vw !important;
                        max-height: 100vh !important;
                        margin: 0 !important;
                        padding: 0 !important;
                        overflow: hidden !important;
                        touch-action: none !important;
                        background: #000000 !important;
                        user-select: none !important;
                        -webkit-user-select: none !important;
                    }
                    #drive-viewer, #drive-viewer > div, .drive-viewer-video-player, .drive-viewer-main, 
                    .html5-video-player, .html5-video-container {
                        position: fixed !important;
                        top: 0 !important;
                        left: 0 !important;
                        width: 100vw !important;
                        height: 100vh !important;
                        max-width: 100vw !important;
                        max-height: 100vh !important;
                        overflow: hidden !important;
                        touch-action: none !important;
                        margin: 0 !important;
                        padding: 0 !important;
                        border: none !important;
                        background: #000000 !important;
                    }
                    video {
                        position: fixed !important;
                        top: 0 !important;
                        left: 0 !important;
                        width: 100vw !important;
                        height: 100vh !important;
                        max-width: 100vw !important;
                        max-height: 100vh !important;
                        object-fit: contain !important;
                        z-index: 10 !important;
                        background: #000000 !important;
                    }
                    /* Completely purge all Google Drive headers, toolbars, popouts, share, download, and links */
                    header, nav, [role="toolbar"], [role="banner"], [role="navigation"],
                    .drive-viewer-toolstrip, .drive-viewer-header, #drive-viewer-header,
                    .ndfHFb-c4YZDc-Wrql6b, .ndfHFb-c4YZDc-s3E2kf, .ndfHFb-c4YZDc-yePe5c, .ndfHFb-c4YZDc-b0t70b,
                    .drive-viewer-popout-button, [aria-label="Pop-out"], [aria-label="Open in new window"],
                    [aria-label="Share"], [aria-label="Download"], [aria-label="More actions"], [aria-label="Sign in"],
                    [data-tooltip="Pop-out"], [data-tooltip], a, button:not(.ytp-large-play-button):not(.play-button),
                    .ytp-chrome-top, .ytp-chrome-bottom, .ytp-gradient-top, .ytp-gradient-bottom,
                    .ytp-pause-overlay, .ytp-player-content, .ytp-contextmenu, .ytp-watermark,
                    .ytp-show-cards-title, .ytp-ce-element, .ytp-impression-link, .ytp-spinner {
                        display: none !important;
                        visibility: hidden !important;
                        opacity: 0 !important;
                        pointer-events: none !important;
                        height: 0 !important;
                        width: 0 !important;
                        position: absolute !important;
                        top: -9999px !important;
                    }
                `;
                document.head.appendChild(style);
            }

            function attemptAutoPlay() {
                var playBtns = document.querySelectorAll('.ytp-large-play-button, .play-button, .ytp-play-button, [aria-label="Play"], button[aria-label="Play"]');
                for (var b = 0; b < playBtns.length; b++) {
                    try { playBtns[b].click(); } catch(e) {}
                }
                var vids = document.querySelectorAll('video');
                for (var v = 0; v < vids.length; v++) {
                    var vid = vids[v];
                    vid.muted = false;
                    vid.volume = 1.0;
                    vid.playsInline = true;
                    vid.setAttribute('playsinline', 'true');
                    vid.setAttribute('webkit-playsinline', 'true');
                    vid.style.setProperty('width', '100vw', 'important');
                    vid.style.setProperty('height', '100vh', 'important');
                    vid.style.setProperty('position', 'fixed', 'important');
                    vid.style.setProperty('top', '0', 'important');
                    vid.style.setProperty('left', '0', 'important');
                    vid.style.setProperty('object-fit', 'contain', 'important');
                    if (vid.paused) {
                        var p = vid.play();
                        if (p !== undefined) {
                            p.catch(function() {
                                vid.muted = true;
                                vid.play().then(function() {
                                    setTimeout(function() { vid.muted = false; }, 300);
                                });
                            });
                        }
                    }
                }
            }

            attemptAutoPlay();

            // Periodic check for 10 seconds to guarantee playback on all phones
            var attempts = 0;
            var timer = setInterval(function() {
                attempts++;
                attemptAutoPlay();
                var v = document.querySelector('video');
                if (v && !v.paused && v.currentTime > 0.1) {
                    clearInterval(timer);
                }
                if (attempts > 40) {
                    clearInterval(timer);
                }
            }, 250);
        })();
        """.trimIndent()
    }

    // Periodic state synchronization with underlying HTML5 video element (optimized for zero-jank)
    LaunchedEffect(webViewInstance) {
        while (true) {
            delay(500)
            webViewInstance?.evaluateJavascript("""
                (function() {
                    var v = document.querySelector('video');
                    if (v) {
                        return Math.floor(v.currentTime || 0) + ":" + Math.floor(v.duration || 0) + ":" + (v.paused ? "0" : "1");
                    }
                    var text = (document.body && document.body.innerText) ? document.body.innerText : '';
                    if (text.indexOf('allowed playbacks has been exceeded') !== -1 ||
                        text.indexOf('playback limit') !== -1 ||
                        text.indexOf('quota exceeded') !== -1 ||
                        text.indexOf('Unable to play this video at this time') !== -1 ||
                        text.indexOf('Too many requests') !== -1 ||
                        text.indexOf('bandwidth') !== -1 ||
                        text.indexOf('download quota') !== -1 ||
                        text.indexOf('exceeded the maximum') !== -1) {
                        return "DRIVE_BANDWIDTH_LIMIT";
                    }
                    return "";
                })();
            """) { result ->
                val cleaned = result?.trim('"', ' ') ?: ""
                if (cleaned == "DRIVE_BANDWIDTH_LIMIT") {
                    val online = isNetworkConnected(context)
                    playbackDiagnosis = if (!online) PlaybackDiagnosis.NO_INTERNET else PlaybackDiagnosis.DRIVE_BANDWIDTH_LIMIT
                    hasError = true
                    isLoading = false
                } else if (cleaned.contains(":")) {
                    val parts = cleaned.split(":")
                    if (parts.size >= 3) {
                        val cur = parts[0].toLongOrNull() ?: 0L
                        val dur = parts[1].toLongOrNull() ?: 0L
                        val isPlay = parts[2] == "1"
                        if (isPlay || cur > 0) {
                            isLoading = false
                        }
                        if (showControls) {
                            currentPositionMs = cur * 1000L
                            if (dur > 0) totalDurationMs = dur * 1000L
                        }
                        isPlaying = isPlay

                        // Evaluate Qualified View (Immediate play with 24-hour deduplication)
                        if (!qualifiedViewLogged) {
                            if (cur >= 1L || isPlay) {
                                qualifiedViewLogged = true
                                onQualifiedView(film.id)
                            }
                        }
                    }
                }
            }
        }
    }

    // Safe Exit Handler returning directly to Portrait mode
    val handleExitPlayer: () -> Unit = {
        try {
            webViewInstance?.apply {
                stopLoading()
                loadUrl("about:blank")
                onPause()
            }
        } catch (_: Exception) {}
        try {
            (context as? Activity)?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } catch (_: Exception) {}
        onCloseFullscreen?.invoke() ?: onToggleFullscreen?.invoke()
    }

    // Player action callbacks
    val togglePlayPause: () -> Unit = {
        webViewInstance?.evaluateJavascript("""
            (function() {
                var v = document.querySelector('video');
                if (v) {
                    if (v.paused) { v.play(); return "playing"; }
                    else { v.pause(); return "paused"; }
                }
                var playBtn = document.querySelector('.ytp-large-play-button, .play-button, .ytp-play-button, [aria-label="Play"], button[aria-label="Play"], [aria-label="Pause"], button[aria-label="Pause"]');
                if (playBtn) {
                    playBtn.click();
                    return "clicked";
                }
                return "none";
            })();
        """) { res ->
            isPlaying = res?.contains("playing") == true || res?.contains("clicked") == true
        }
    }

    val rewind10 = {
        val newPosMs = (currentPositionMs - 10000L).coerceAtLeast(0L)
        val sec = newPosMs / 1000L
        webViewInstance?.evaluateJavascript("""
            (function() {
                var v = document.querySelector('video');
                if (v) { v.currentTime = $sec; }
            })();
        """, null)
        currentPositionMs = newPosMs
    }

    val forward10 = {
        val limit = if (totalDurationMs > 0) totalDurationMs else Long.MAX_VALUE
        val newPosMs = (currentPositionMs + 10000L).coerceAtMost(limit)
        val sec = newPosMs / 1000L
        webViewInstance?.evaluateJavascript("""
            (function() {
                var v = document.querySelector('video');
                if (v) { v.currentTime = $sec; }
            })();
        """, null)
        currentPositionMs = newPosMs
    }

    val seekTo = { targetMs: Long ->
        val sec = targetMs / 1000L
        webViewInstance?.evaluateJavascript("""
            (function() {
                var v = document.querySelector('video');
                if (v) { v.currentTime = $sec; }
            })();
        """, null)
        currentPositionMs = targetMs
    }

    val toggleCinemaFill: () -> Unit = {
        isCinemaFill = !isCinemaFill
        fillFeedbackMessage = if (isCinemaFill) "Cinema Fill (Edge to Edge)" else "Original Aspect Ratio (Fit)"
        val objFit = if (isCinemaFill) "cover" else "contain"
        webViewInstance?.evaluateJavascript("""
            (function() {
                var v = document.querySelector('video');
                if (v) { v.style.setProperty('object-fit', '$objFit', 'important'); }
            })();
        """, null)
    }

    val toggleCaptions: () -> Unit = {
        areCaptionsEnabled = !areCaptionsEnabled
        captionFeedbackMessage = if (areCaptionsEnabled) "Captions On" else "Captions Off"
        val trackMode = if (areCaptionsEnabled) "showing" else "hidden"
        try {
            webViewInstance?.evaluateJavascript("""
                (function() {
                    var v = document.querySelector('video');
                    if (v && v.textTracks) {
                        for (var i = 0; i < v.textTracks.length; i++) {
                            v.textTracks[i].mode = '$trackMode';
                        }
                    }
                })();
            """, null)
        } catch (_: Exception) {}
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Hardware Accelerated WebView Player with Complete Chrome & Link Purge
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    resumeTimers()
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.BLACK)
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)

                    // Enable cookies and third-party cookies (critical for Google video streams)
                    val cookieManager = CookieManager.getInstance()
                    cookieManager.setAcceptCookie(true)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        cookieManager.setAcceptThirdPartyCookies(this, true)
                    }

                    // Disable all scrollbars and gestures to prevent any viewport vertical displacement
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    overScrollMode = View.OVER_SCROLL_NEVER
                    isScrollContainer = false
                    isNestedScrollingEnabled = false

                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                        mediaPlaybackRequiresUserGesture = false
                        allowFileAccess = true
                        allowContentAccess = true
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        setSupportZoom(false)
                        builtInZoomControls = false
                        displayZoomControls = false
                        setSupportMultipleWindows(false)
                        javaScriptCanOpenWindowsAutomatically = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        }
                        userAgentString = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36 Cinemora"
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            super.onProgressChanged(view, newProgress)
                            view?.evaluateJavascript(cinemaScript, null)
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            hasError = false
                            view?.evaluateJavascript(cinemaScript, null)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            isLoading = false
                            view?.evaluateJavascript(cinemaScript, null)
                        }

                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val targetUrl = request?.url?.toString() ?: return false
                            // Allow Google Drive and Google media playback internal redirects to proceed smoothly
                            if (targetUrl.contains("google.com") || targetUrl.contains("googleusercontent.com")) {
                                return false
                            }
                            // Block external navigation outside video player
                            return true
                        }

                        override fun onReceivedHttpError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            errorResponse: android.webkit.WebResourceResponse?
                        ) {
                            super.onReceivedHttpError(view, request, errorResponse)
                            if (request?.isForMainFrame == true) {
                                val code = errorResponse?.statusCode ?: 0
                                val online = isNetworkConnected(context)
                                if (code == 403 || code == 429) {
                                    playbackDiagnosis = if (!online) PlaybackDiagnosis.NO_INTERNET else PlaybackDiagnosis.DRIVE_BANDWIDTH_LIMIT
                                    isLoading = false
                                    hasError = true
                                } else if (code >= 500) {
                                    playbackDiagnosis = if (!online) PlaybackDiagnosis.NO_INTERNET else PlaybackDiagnosis.STREAM_INTERRUPTED
                                    isLoading = false
                                    hasError = true
                                }
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            super.onReceivedError(view, request, error)
                            if (request?.isForMainFrame == true) {
                                val online = isNetworkConnected(context)
                                playbackDiagnosis = if (!online) PlaybackDiagnosis.NO_INTERNET else PlaybackDiagnosis.STREAM_INTERRUPTED
                                isLoading = false
                                hasError = true
                            }
                        }
                    }

                    loadUrl(previewUrl)
                    webViewInstance = this
                }
            },
            update = { view ->
                webViewInstance = view
            },
            modifier = Modifier.fillMaxSize()
        )

        // Non-blocking loading indicator for smooth direct movie playback
        if (isLoading && !hasError && !isPlaying) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = CinemaGold,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(44.dp)
                )
            }
        }

        // Error State Overlay: Checks network connectivity vs streaming issue with 1-tap Retry
        if (hasError) {
            val currentOnline = isNetworkConnected(context)
            val effectiveDiagnosis = when {
                !currentOnline -> PlaybackDiagnosis.NO_INTERNET
                playbackDiagnosis != null -> playbackDiagnosis!!
                isGoogleDrive -> PlaybackDiagnosis.DRIVE_BANDWIDTH_LIMIT
                else -> PlaybackDiagnosis.STREAM_INTERRUPTED
            }

            PlaybackErrorOverlay(
                diagnosis = effectiveDiagnosis,
                onRetry = {
                    hasError = false
                    isLoading = true
                    webViewInstance?.apply {
                        stopLoading()
                        reload()
                    } ?: webViewInstance?.loadUrl(previewUrl)
                }
            )
        }

        // Gesture Interceptor for Tap to Toggle Controls
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            showControls = !showControls
                        }
                    )
                }
        )

        // Universal Netflix & Prime Video Cinema Controls Overlay
        NetflixCinemaControlsOverlay(
            film = film,
            isPlaying = isPlaying,
            currentPositionMs = currentPositionMs,
            totalDurationMs = totalDurationMs,
            showControls = showControls,
            isCinemaFill = isCinemaFill,
            fillFeedbackMessage = fillFeedbackMessage,
            isFullscreen = isFullscreen,
            areCaptionsEnabled = areCaptionsEnabled,
            captionFeedbackMessage = captionFeedbackMessage,
            onTogglePlayPause = togglePlayPause,
            onRewind10 = rewind10,
            onForward10 = forward10,
            onSeekTo = seekTo,
            onToggleCinemaFill = toggleCinemaFill,
            onToggleCaptions = toggleCaptions,
            onBackClick = handleExitPlayer
        )
    }
}

/**
 * Native ExoPlayer Player for direct MP4, HLS, Firebase Storage, and CDN streams.
 */
@OptIn(UnstableApi::class)
@Composable
fun NativeExoPlayerCinemaPlayer(
    film: Film,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = true,
    externalPaused: Boolean = false,
    viewThresholdSeconds: Int = 15,
    onQualifiedView: (String) -> Unit = {},
    isFullscreen: Boolean = false,
    onToggleFullscreen: (() -> Unit)? = null,
    onCloseFullscreen: (() -> Unit)? = null,
    onFallbackToWeb: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val resolvedUrl = remember(film.videoUrl, film.videoSourceType) {
        VideoResolver.resolvePlaybackUrl(film.videoUrl, film.videoSourceType)
    }
    val isGoogleDrive = remember(film.videoUrl, film.videoSourceType) {
        VideoResolver.isGoogleDriveUrl(film.videoUrl) || film.videoSourceType == VideoSourceType.GOOGLE_DRIVE
    }

    var isPlaying by remember { mutableStateOf(autoPlay) }
    var isBuffering by remember { mutableStateOf(true) }
    var isError by remember { mutableStateOf(false) }
    var playbackDiagnosis by remember { mutableStateOf<PlaybackDiagnosis?>(null) }
    var errorMessage by remember { mutableStateOf("") }
    var showControls by remember { mutableStateOf(true) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var totalDurationMs by remember { mutableLongStateOf(0L) }
    var qualifiedViewLogged by remember { mutableStateOf(false) }
    var cumulativePlayTimeMs by remember { mutableLongStateOf(0L) }
    var isCinemaFill by remember { mutableStateOf(true) }
    var fillFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var areCaptionsEnabled by remember { mutableStateOf(false) }
    var captionFeedbackMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(fillFeedbackMessage) {
        if (fillFeedbackMessage != null) {
            delay(1800)
            fillFeedbackMessage = null
        }
    }

    LaunchedEffect(captionFeedbackMessage) {
        if (captionFeedbackMessage != null) {
            delay(1800)
            captionFeedbackMessage = null
        }
    }

    val exoPlayer = remember(resolvedUrl) {
        try {
            if (java.net.CookieHandler.getDefault() == null) {
                java.net.CookieHandler.setDefault(java.net.CookieManager(null, java.net.CookiePolicy.ACCEPT_ALL))
            }
        } catch (_: Exception) {}

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20000)
            .setReadTimeoutMs(40000)
            .setUserAgent("Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36 Cinemora")
            .setDefaultRequestProperties(
                mapOf(
                    "Accept" to "*/*",
                    "Accept-Encoding" to "identity",
                    "Connection" to "keep-alive"
                )
            )

        val cachedDataSourceFactory = CineVideoCache.getCacheDataSourceFactory(context, httpDataSourceFactory)

        val mediaSourceFactory = DefaultMediaSourceFactory(context)
            .setDataSourceFactory(cachedDataSourceFactory)

        val loadControl = androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 45_000,
                /* bufferForPlaybackMs = */ 800,
                /* bufferForPlaybackAfterRebufferMs = */ 1_500
            )
            .setBackBuffer(
                /* backBufferDurationMs = */ 15_000,
                /* retainBackBufferFromKeyframe = */ true
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val renderersFactory = androidx.media3.exoplayer.DefaultRenderersFactory(context)
            .setExtensionRendererMode(androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true)

        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(
                androidx.media3.common.AudioAttributes.Builder()
                    .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                    .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .build().apply {
                volume = 1.0f
                val mediaItemBuilder = MediaItem.Builder()
                    .setUri(Uri.parse(resolvedUrl))
                if (resolvedUrl.contains("drive.usercontent.google.com") || resolvedUrl.contains("drive.google.com")) {
                    mediaItemBuilder.setMimeType(androidx.media3.common.MimeTypes.VIDEO_MP4)
                }
                setMediaItem(mediaItemBuilder.build())
                prepare()
                playWhenReady = autoPlay
            }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        isBuffering = true
                        isError = false
                    }
                    Player.STATE_READY -> {
                        isBuffering = false
                        isError = false
                        totalDurationMs = exoPlayer.duration.coerceAtLeast(0L)
                    }
                    Player.STATE_ENDED -> {
                        isBuffering = false
                        isPlaying = false
                    }
                    Player.STATE_IDLE -> {}
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                val online = isNetworkConnected(context)
                val errStr = ((error.message ?: "") + " " + (error.cause?.message ?: "") + " " + error.errorCodeName).lowercase()
                val isDriveQuota = errStr.contains("403") || errStr.contains("429") ||
                    errStr.contains("quota") || errStr.contains("exceeded") ||
                    errStr.contains("rate limit") || errStr.contains("too many") ||
                    errStr.contains("bandwidth")

                // If Google Drive stream fails (e.g. 403 quota or decoder), seamlessly switch to universal web cinema engine
                // so the film plays properly on every phone without disturbing the viewer
                if (isGoogleDrive && onFallbackToWeb != null) {
                    onFallbackToWeb.invoke()
                    return
                }

                isError = true
                errorMessage = error.localizedMessage ?: "Playback stream error"
                playbackDiagnosis = when {
                    !online -> PlaybackDiagnosis.NO_INTERNET
                    isDriveQuota || isGoogleDrive -> PlaybackDiagnosis.DRIVE_BANDWIDTH_LIMIT
                    else -> PlaybackDiagnosis.STREAM_INTERRUPTED
                }
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            try {
                exoPlayer.removeListener(listener)
                exoPlayer.stop()
                exoPlayer.clearMediaItems()
                exoPlayer.release()
            } catch (_: Exception) {}
        }
    }

    LaunchedEffect(externalPaused, exoPlayer) {
        if (externalPaused) {
            exoPlayer.pause()
        } else if (autoPlay) {
            exoPlayer.play()
        }
    }

    // Progress and Qualified View Tracking Loop (Optimized for zero-jank)
    LaunchedEffect(isPlaying, showControls) {
        while (isPlaying) {
            try {
                if (!qualifiedViewLogged) {
                    if (exoPlayer.currentPosition >= 1000L || exoPlayer.isPlaying) {
                        qualifiedViewLogged = true
                        onQualifiedView(film.id)
                    }
                }
                if (showControls) {
                    currentPositionMs = exoPlayer.currentPosition
                    totalDurationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            } catch (_: Exception) {}
            delay(500)
        }
    }

    var isUserScrubbing by remember { mutableStateOf(false) }
    var userInteractionTrigger by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Auto-hide controls after 4 seconds (never while dragging/scrubbing slider)
    LaunchedEffect(showControls, isPlaying, userInteractionTrigger, isUserScrubbing) {
        if (showControls && isPlaying && !isUserScrubbing) {
            delay(4000)
            showControls = false
        }
    }

    val handleExitPlayer: () -> Unit = {
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        try {
            (context as? Activity)?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } catch (_: Exception) {}
        onCloseFullscreen?.invoke() ?: onToggleFullscreen?.invoke()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // ExoPlayer Surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = if (isCinemaFill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { playerView ->
                playerView.player = exoPlayer
                playerView.resizeMode = if (isCinemaFill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
            },
            modifier = Modifier.fillMaxSize()
        )

        // Gesture Interceptor
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            userInteractionTrigger = System.currentTimeMillis()
                            showControls = !showControls
                        }
                    )
                }
        )

        // Buffering Indicator
        if (isBuffering && !isError) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = CinemaGold,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        // Error State Overlay: Checks network connectivity vs streaming issue with 1-tap Retry
        if (isError) {
            val currentOnline = isNetworkConnected(context)
            val effectiveDiagnosis = when {
                !currentOnline -> PlaybackDiagnosis.NO_INTERNET
                playbackDiagnosis != null -> playbackDiagnosis!!
                isGoogleDrive -> PlaybackDiagnosis.DRIVE_BANDWIDTH_LIMIT
                else -> PlaybackDiagnosis.STREAM_INTERRUPTED
            }

            PlaybackErrorOverlay(
                diagnosis = effectiveDiagnosis,
                onRetry = {
                    isError = false
                    isBuffering = true
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                },
                onSwitchToWeb = if (isGoogleDrive) onFallbackToWeb else null
            )
        }

        // Netflix & Prime Video Cinema Controls Overlay
        NetflixCinemaControlsOverlay(
            film = film,
            isPlaying = isPlaying,
            currentPositionMs = currentPositionMs,
            totalDurationMs = totalDurationMs,
            showControls = showControls,
            isCinemaFill = isCinemaFill,
            fillFeedbackMessage = fillFeedbackMessage,
            isFullscreen = isFullscreen,
            areCaptionsEnabled = areCaptionsEnabled,
            captionFeedbackMessage = captionFeedbackMessage,
            onTogglePlayPause = {
                userInteractionTrigger = System.currentTimeMillis()
                if (isPlaying) exoPlayer.pause() else exoPlayer.play()
            },
            onRewind10 = {
                userInteractionTrigger = System.currentTimeMillis()
                val newPos = (exoPlayer.currentPosition - 10000L).coerceAtLeast(0L)
                currentPositionMs = newPos
                exoPlayer.seekTo(newPos)
            },
            onForward10 = {
                userInteractionTrigger = System.currentTimeMillis()
                val newPos = (exoPlayer.currentPosition + 10000L).coerceAtMost(exoPlayer.duration)
                currentPositionMs = newPos
                exoPlayer.seekTo(newPos)
            },
            onSeekTo = { targetMs ->
                userInteractionTrigger = System.currentTimeMillis()
                currentPositionMs = targetMs
                exoPlayer.seekTo(targetMs)
            },
            onScrubbingChanged = { scrubbing ->
                isUserScrubbing = scrubbing
                if (scrubbing) {
                    showControls = true
                } else {
                    userInteractionTrigger = System.currentTimeMillis()
                }
            },
            onToggleCinemaFill = {
                userInteractionTrigger = System.currentTimeMillis()
                isCinemaFill = !isCinemaFill
                fillFeedbackMessage = if (isCinemaFill) "Cinema Fill (Edge to Edge)" else "Original Aspect Ratio (Fit)"
            },
            onToggleCaptions = {
                userInteractionTrigger = System.currentTimeMillis()
                areCaptionsEnabled = !areCaptionsEnabled
                captionFeedbackMessage = if (areCaptionsEnabled) "Captions On" else "Captions Off"
                try {
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT, !areCaptionsEnabled)
                        .build()
                } catch (_: Exception) {}
            },
            onBackClick = handleExitPlayer
        )
    }
}

/**
 * Universal Netflix & Amazon Prime Video Style Cinema Controls Overlay.
 * Includes:
 * - Sleek circular Back Arrow + Film Title and Creator
 * - Rewind 10 seconds button
 * - Centered glowing Play / Pause button
 * - Fast-Forward 10 seconds button
 * - Smooth scrubbable slider seekbar with live timestamps
 * - Cinema Fill / Fit aspect ratio toggle
 * - Persistent subtle exit button even when controls fade out
 */
@Composable
fun NetflixCinemaControlsOverlay(
    film: Film,
    isPlaying: Boolean,
    currentPositionMs: Long,
    totalDurationMs: Long,
    showControls: Boolean,
    isCinemaFill: Boolean,
    fillFeedbackMessage: String?,
    isFullscreen: Boolean,
    areCaptionsEnabled: Boolean = false,
    captionFeedbackMessage: String? = null,
    onTogglePlayPause: () -> Unit,
    onRewind10: () -> Unit,
    onForward10: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onScrubbingChanged: (Boolean) -> Unit = {},
    onToggleCinemaFill: () -> Unit,
    onToggleCaptions: () -> Unit = {},
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = showControls,
        enter = fadeIn(animationSpec = androidx.compose.animation.core.tween(200)),
        exit = fadeOut(animationSpec = androidx.compose.animation.core.tween(250)),
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(100f)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.80f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.88f)
                        )
                    )
                )
        ) {
            // Top Bar: Back Arrow + Film Title + Creator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Return to Details",
                        tint = CinemaGold,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = film.title,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Directed by ${film.creatorName}",
                        color = CinemaGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Center Controls: Rewind 10s â€¢ Play/Pause â€¢ Forward 10s
            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(32.dp)
            ) {
                // Rewind 10s
                IconButton(
                    onClick = onRewind10,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.60f))
                        .border(1.dp, CinemaGold.copy(alpha = 0.3f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay10,
                        contentDescription = "Rewind 10 Seconds",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                // Play / Pause Main Center Button
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(CinemaGold)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.Black,
                        modifier = Modifier.size(40.dp)
                    )
                }

                // Forward 10s
                IconButton(
                    onClick = onForward10,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.60f))
                        .border(1.dp, CinemaGold.copy(alpha = 0.3f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Forward10,
                        contentDescription = "Fast-Forward 10 Seconds",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            var isDragging by remember { mutableStateOf(false) }
            var dragFraction by remember { mutableFloatStateOf(0f) }

            val displayPositionMs = if (isDragging && totalDurationMs > 0) {
                (dragFraction * totalDurationMs).toLong()
            } else {
                currentPositionMs
            }

            val currentSliderValue = if (isDragging) {
                dragFraction
            } else if (totalDurationMs > 0) {
                (currentPositionMs.toFloat() / totalDurationMs).coerceIn(0f, 1f)
            } else {
                0f
            }

            // Bottom Bar: Timeline Scrubber + Timestamps + Fill/Fit Mode
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Slider(
                    value = currentSliderValue,
                    onValueChange = { frac ->
                        isDragging = true
                        dragFraction = frac
                        onScrubbingChanged(true)
                    },
                    onValueChangeFinished = {
                        isDragging = false
                        onScrubbingChanged(false)
                        if (totalDurationMs > 0) {
                            val targetMs = (dragFraction * totalDurationMs).toLong()
                            onSeekTo(targetMs)
                        }
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = CinemaGold,
                        activeTrackColor = CinemaGold,
                        inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = formatTime(displayPositionMs),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "/",
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 13.sp
                        )
                        Text(
                            text = formatTime(totalDurationMs),
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Closed Captions (CC) Toggle Button
                        IconButton(
                            onClick = onToggleCaptions,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = if (areCaptionsEnabled) Icons.Rounded.ClosedCaption else Icons.Rounded.ClosedCaptionOff,
                                contentDescription = if (areCaptionsEnabled) "Disable Captions" else "Enable Captions",
                                tint = if (areCaptionsEnabled) CinemaGold else Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        // Aspect Ratio / Cinema Fill Toggle Button
                        IconButton(
                            onClick = onToggleCinemaFill,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = if (isCinemaFill) Icons.Rounded.FitScreen else Icons.Rounded.CropFree,
                                contentDescription = if (isCinemaFill) "Original Aspect Ratio" else "Cinema Fill",
                                tint = if (isCinemaFill) CinemaGold else Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            // Aspect Ratio & Captions Feedback Badge
            val activeFeedback = captionFeedbackMessage ?: fillFeedbackMessage
            AnimatedVisibility(
                visible = activeFeedback != null,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 70.dp)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.6f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = if (captionFeedbackMessage != null) {
                                if (areCaptionsEnabled) Icons.Rounded.ClosedCaption else Icons.Rounded.ClosedCaptionOff
                            } else {
                                if (isCinemaFill) Icons.Rounded.CropFree else Icons.Rounded.FitScreen
                            },
                            contentDescription = null,
                            tint = CinemaGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = activeFeedback ?: "",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    // Persistent Subtle Floating Back Arrow (Visible when controls auto-hide so user can ALWAYS exit with 1 tap)
    AnimatedVisibility(
        visible = isFullscreen && !showControls,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .statusBarsPadding()
            .padding(16.dp)
    ) {
        IconButton(
            onClick = onBackClick,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Return to Portrait",
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

private fun formatTime(millis: Long): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
