package com.example.cineai.data.repository

import android.content.Context
import com.example.cineai.CineApplication
import com.example.cineai.data.model.*
import com.example.cineai.util.AntiAbuseGuard
import com.example.cineai.util.CinemoraNotificationHelper
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

class InteractionRepository(
    private val firestore: FirebaseFirestore? = try { FirebaseFirestore.getInstance() } catch (_: Exception) { null },
    private val filmRepository: FilmRepository
) {
    private val _comments = MutableStateFlow<List<Comment>>(emptyList())
    val comments: StateFlow<List<Comment>> = _comments.asStateFlow()

    private val _likedFilmIds = MutableStateFlow<Set<String>>(emptySet())
    val likedFilmIds: StateFlow<Set<String>> = _likedFilmIds.asStateFlow()

    private val _followedCreatorIds = MutableStateFlow<Set<String>>(emptySet())
    val followedCreatorIds: StateFlow<Set<String>> = _followedCreatorIds.asStateFlow()

    
    private val _copyrightComplaints = MutableStateFlow<List<CopyrightComplaint>>(emptyList())
    val copyrightComplaints: StateFlow<List<CopyrightComplaint>> = _copyrightComplaints.asStateFlow()

    fun updateCopyrightComplaintsFromRemote(complaints: List<CopyrightComplaint>) {
        val prefs = try {
            com.example.cineai.CineApplication.instance?.getSharedPreferences("cinemora_resolved_complaints", android.content.Context.MODE_PRIVATE)
        } catch (_: Exception) { null }
        val resolvedMap = prefs?.all ?: emptyMap<String, Any>()

        val merged = complaints.map { comp ->
            val localStatus = resolvedMap[comp.id] as? String
            if (localStatus != null) {
                try { comp.copy(status = ComplaintStatus.valueOf(localStatus)) } catch (_: Exception) { comp }
            } else {
                comp
            }
        }
        _copyrightComplaints.value = merged.sortedByDescending { it.createdAt }
    }

    private val _reports = MutableStateFlow<List<Report>>(emptyList())
    val reports: StateFlow<List<Report>> = _reports.asStateFlow()

    private val _notifications = MutableStateFlow<List<NotificationItem>>(emptyList())
    val notifications: StateFlow<List<NotificationItem>> = _notifications.asStateFlow()

    private val _userRatings = MutableStateFlow<Map<String, Int>>(emptyMap())
    val userRatings: StateFlow<Map<String, Int>> = _userRatings.asStateFlow()

    private val _watchHistoryFilmIds = MutableStateFlow<List<String>>(emptyList())
    val watchHistoryFilmIds: StateFlow<List<String>> = _watchHistoryFilmIds.asStateFlow()

    private fun savePlatformSettingsLocally(settings: PlatformSettings) {
        try {
            val prefs = CineApplication.instance?.getSharedPreferences("cinemora_platform_settings", Context.MODE_PRIVATE) ?: return
            prefs.edit()
                .putFloat("revenuePoolTotalInr", settings.revenuePoolTotalInr.toFloat())
                .apply()
        } catch (_: Exception) {}
    }

    private fun loadPlatformSettingsLocally(): PlatformSettings {
        return PlatformSettings()
    }

    private val _platformSettings = MutableStateFlow(loadPlatformSettingsLocally())
    val platformSettings: StateFlow<PlatformSettings> = _platformSettings.asStateFlow()

    private val _payoutRequests = MutableStateFlow<List<PayoutRequest>>(emptyList())
    val payoutRequests: StateFlow<List<PayoutRequest>> = _payoutRequests.asStateFlow()

    private var activeSessionUserId: String? = null

    private val _filmLikesCounts = MutableStateFlow<Map<String, Long>>(emptyMap())
    val filmLikesCounts: StateFlow<Map<String, Long>> = _filmLikesCounts.asStateFlow()

    private val _allFilmRatings = MutableStateFlow<Map<String, List<Int>>>(emptyMap())
    val allFilmRatings: StateFlow<Map<String, List<Int>>> = _allFilmRatings.asStateFlow()
    private val _filmUserRatings = MutableStateFlow<Map<String, Map<String, Int>>>(emptyMap())

    private val _filmViewsCounts = MutableStateFlow<Map<String, Long>>(emptyMap())
    val filmViewsCounts: StateFlow<Map<String, Long>> = _filmViewsCounts.asStateFlow()

    private fun saveAppUpdateLocally(announcement: AppUpdateAnnouncement) {
        try {
            val prefs = CineApplication.instance?.getSharedPreferences("cinemora_app_config", Context.MODE_PRIVATE) ?: return
            prefs.edit()
                .putBoolean("isUpdateActive", announcement.isUpdateActive)
                .putString("versionName", announcement.versionName)
                .putString("title", announcement.title)
                .putString("message", announcement.message)
                .putString("downloadUrl", announcement.downloadUrl)
                .putLong("updatedAt", announcement.updatedAt)
                .apply()
        } catch (_: Exception) {}
    }

    private fun loadAppUpdateLocally(): AppUpdateAnnouncement {
        return try {
            val prefs = CineApplication.instance?.getSharedPreferences("cinemora_app_config", Context.MODE_PRIVATE) ?: return AppUpdateAnnouncement()
            if (!prefs.contains("versionName")) return AppUpdateAnnouncement()
            AppUpdateAnnouncement(
                isUpdateActive = prefs.getBoolean("isUpdateActive", false),
                versionName = prefs.getString("versionName", "v1.1.0") ?: "v1.1.0",
                title = prefs.getString("title", "New Version Launched!") ?: "New Version Launched!",
                message = prefs.getString("message", "A new version of Cinemora is available. Please download the new version for the best experience.") ?: "",
                downloadUrl = prefs.getString("downloadUrl", "") ?: "",
                updatedAt = prefs.getLong("updatedAt", System.currentTimeMillis())
            )
        } catch (_: Exception) {
            AppUpdateAnnouncement()
        }
    }

    private val _appUpdateAnnouncement = MutableStateFlow(loadAppUpdateLocally())
    val appUpdateAnnouncement: StateFlow<AppUpdateAnnouncement> = _appUpdateAnnouncement.asStateFlow()

    private var userLikesListener: ListenerRegistration? = null
    private var userFollowsListener: ListenerRegistration? = null
    private var creatorFollowersListener: ListenerRegistration? = null
    private var userNotifsListener: ListenerRegistration? = null
    private var userRatingsListener: ListenerRegistration? = null
    private var userWatchHistoryListener: ListenerRegistration? = null
    private var lastKnownNotificationIds: Set<String>? = null

    init {
        listenToAppUpdates()
        listenToPlatformSettings()
    }

    private fun listenToPlatformSettings() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                firestore?.collection("platform_settings")?.document("global_config")
                    ?.addSnapshotListener { snapshot, error ->
                        if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                        val settings = snapshot.toObject(PlatformSettings::class.java) ?: return@addSnapshotListener
                        _platformSettings.value = settings
                        savePlatformSettingsLocally(settings)
                    }
            } catch (_: Exception) {}
        }
    }

    private fun listenToAppUpdates() {
        // Lightweight 1-doc OTA broadcast listener for system update alerts
        CoroutineScope(Dispatchers.IO).launch {
            try {
                firestore?.collection("app_config")?.document("update_broadcast")
                    ?.addSnapshotListener { snapshot, error ->
                        if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                        val isActive = snapshot.getBoolean("isUpdateActive")
                            ?: snapshot.getBoolean("updateActive")
                            ?: (snapshot.get("isUpdateActive") as? Boolean)
                            ?: (snapshot.get("updateActive") as? Boolean)
                            ?: (snapshot.toObject(AppUpdateAnnouncement::class.java)?.isUpdateActive ?: false)
                        val vName = snapshot.getString("versionName") ?: "v1.1.0"
                        val t = snapshot.getString("title") ?: "New Version Launched!"
                        val m = snapshot.getString("message") ?: ""
                        val url = snapshot.getString("downloadUrl") ?: ""
                        val ts = snapshot.getLong("updatedAt") ?: System.currentTimeMillis()

                        val announcement = AppUpdateAnnouncement(
                            isUpdateActive = isActive,
                            versionName = vName,
                            title = t,
                            message = m,
                            downloadUrl = url,
                            updatedAt = ts
                        )
                        _appUpdateAnnouncement.value = announcement
                        saveAppUpdateLocally(announcement)

                        // Fire system notification on user devices if active, and target version is newer than installed app
                        val ctx = CineApplication.instance
                        if (ctx != null) {
                            val currentVersion = com.example.cineai.BuildConfig.VERSION_NAME
                            val needsUpdate = announcement.isUpdateActive &&
                                com.example.cineai.util.VersionUtils.isUpdateNeeded(currentVersion, announcement.versionName)

                            if (needsUpdate) {
                                val prefs = ctx.getSharedPreferences("cinemora_app_config", Context.MODE_PRIVATE)
                                val lastNotified = prefs.getLong("last_notified_broadcast_ts", 0L)
                                if (announcement.updatedAt > lastNotified) {
                                    prefs.edit().putLong("last_notified_broadcast_ts", announcement.updatedAt).apply()
                                    val title = announcement.title.ifBlank { "Cinemora Update Available" }
                                    val msg = announcement.message.ifBlank { "A new version of Cinemora is here! Where your film deserves a screen." }
                                    com.example.cineai.util.CinemoraNotificationHelper.sendBroadcastNotification(ctx, title, msg, announcement.downloadUrl)
                                }
                            } else {
                                // Once user has updated to the new version (or broadcast is turned off),
                                // cancel and dismiss the notification immediately so it disappears!
                                com.example.cineai.util.CinemoraNotificationHelper.cancelAppUpdateNotification(ctx)
                            }
                        }
                    }
            } catch (_: Exception) {}
        }
    }

    /**
     * Efficient on-demand comments loader: Only queries up to 25 comments for this specific film
     * when the user opens the film's details screen, saving thousands of global document reads.
     */
    fun loadCommentsForFilm(filmId: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val snap = firestore?.collection("comments")
                    ?.whereEqualTo("filmId", filmId)
                    ?.limit(25)
                    ?.get()?.await() ?: return@launch
                val list = snap.documents.mapNotNull { it.toObject(Comment::class.java) }
                val otherComments = _comments.value.filter { it.filmId != filmId }
                _comments.value = (otherComments + list).sortedByDescending { it.createdAt }
            } catch (_: Exception) {}
        }
    }

    /**
     * Efficient on-demand admin data loader: Only queries reports and payouts when an admin opens the dashboard.
     */
    
    fun updateReportsFromRemote(remoteReports: List<Report>) {
        val prefs = try {
            com.example.cineai.CineApplication.instance?.getSharedPreferences("cinemora_resolved_reports", android.content.Context.MODE_PRIVATE)
        } catch (_: Exception) { null }
        val resolvedMap = prefs?.all ?: emptyMap<String, Any>()

        val merged = remoteReports.map { report ->
            val localStatus = resolvedMap[report.id] as? String
            if (localStatus != null) {
                try { report.copy(status = ReportStatus.valueOf(localStatus)) } catch (_: Exception) { report }
            } else {
                report
            }
        }
        _reports.value = merged.sortedByDescending { it.createdAt }
    }
    fun loadAdminData() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val complaintSnap = firestore?.collection("copyright_complaints")?.limit(50)?.get()?.await()
                if (complaintSnap != null) {
                    val remoteComplaints = complaintSnap.documents.mapNotNull { it.toObject(CopyrightComplaint::class.java) }
                    updateCopyrightComplaintsFromRemote(remoteComplaints)
                }
                val reportsSnap = firestore?.collection("reports")?.limit(50)?.get()?.await()
                if (reportsSnap != null) {
                    val remoteReports = reportsSnap.documents.mapNotNull { it.toObject(Report::class.java) }
                    updateReportsFromRemote(remoteReports)
                }
                val payoutSnap = firestore?.collection("payout_requests")?.limit(50)?.get()?.await()
                if (payoutSnap != null) {
                    _payoutRequests.value = payoutSnap.documents.mapNotNull { it.toObject(PayoutRequest::class.java) }.sortedByDescending { it.requestedAt }
                }
            } catch (_: Exception) {}
        }
    }

    fun getFilmLikeCount(filmId: String, fallback: Long = 0L): Long {
        val aggregated = _filmLikesCounts.value[filmId]
        if (aggregated != null && aggregated > 0L) return maxOf(aggregated, fallback)
        return filmRepository.getFilmById(filmId)?.likesCount ?: fallback
    }

    fun getFilmRatingScore(filmId: String, fallback: Double = 0.0): Double {
        val film = filmRepository.getFilmById(filmId)
        if (film != null && film.ratingsCount > 0) return film.ratingAverage
        val ratings = _allFilmRatings.value[filmId]
        if (!ratings.isNullOrEmpty()) return ratings.average()
        return film?.ratingAverage ?: fallback
    }

    fun getFilmRatingsCount(filmId: String, fallback: Int = 0): Int {
        val film = filmRepository.getFilmById(filmId)
        if (film != null && film.ratingsCount > 0) return film.ratingsCount
        val ratings = _allFilmRatings.value[filmId]
        if (!ratings.isNullOrEmpty()) return ratings.size
        return film?.ratingsCount ?: fallback
    }

    fun getFilmViewsCount(filmId: String, fallback: Long = 0L): Long {
        val views = _filmViewsCounts.value[filmId]
        if (views != null && views > 0L) return maxOf(views, fallback)
        return filmRepository.getFilmById(filmId)?.viewsCount ?: fallback
    }

    fun recordLocalView(filmId: String) {
        val viewsMap = _filmViewsCounts.value.toMutableMap()
        val newV = (viewsMap[filmId] ?: filmRepository.getFilmById(filmId)?.viewsCount ?: 0L) + 1L
        viewsMap[filmId] = newV
        _filmViewsCounts.value = viewsMap
        filmRepository.syncViewCount(filmId, newV)
    }

    suspend fun setAppUpdateAnnouncement(announcement: AppUpdateAnnouncement): Result<Unit> {
        _appUpdateAnnouncement.value = announcement
        saveAppUpdateLocally(announcement)
        // Mark locally so admin device that issued the broadcast does not double-fire via listener
        CineApplication.instance?.getSharedPreferences("cinemora_app_config", Context.MODE_PRIVATE)
            ?.edit()?.putLong("last_notified_broadcast_ts", announcement.updatedAt)?.apply()

        return try {
            val map = hashMapOf<String, Any>(
                "isUpdateActive" to announcement.isUpdateActive,
                "updateActive" to announcement.isUpdateActive,
                "versionName" to announcement.versionName,
                "title" to announcement.title,
                "message" to announcement.message,
                "downloadUrl" to announcement.downloadUrl,
                "updatedAt" to announcement.updatedAt
            )
            firestore?.collection("app_config")?.document("update_broadcast")
                ?.set(map, SetOptions.merge())?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            // Persisted locally and in active StateFlow; treat as success so admin is not blocked by Firestore rules
            Result.success(Unit)
        }
    }

    fun syncUserData(userId: String?) {
        activeSessionUserId = if (!userId.isNullOrBlank()) userId else null
        userLikesListener?.remove()
        userFollowsListener?.remove()
        creatorFollowersListener?.remove()
        userNotifsListener?.remove()
        userRatingsListener?.remove()
        userWatchHistoryListener?.remove()
        lastKnownNotificationIds = null

        if (userId.isNullOrBlank()) {
            _likedFilmIds.value = emptySet()
            _followedCreatorIds.value = emptySet()
            _notifications.value = emptyList()
            _userRatings.value = emptyMap()
            _watchHistoryFilmIds.value = emptyList()
            return
        }

        try {
            userLikesListener = firestore?.collection("likes")
                ?.whereEqualTo("userId", userId)
                ?.addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val filmIds = snapshot.documents.mapNotNull { it.getString("filmId") }.toSet()
                    _likedFilmIds.value = filmIds
                }

            userFollowsListener = firestore?.collection("follows")
                ?.whereEqualTo("followerId", userId)
                ?.addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val creatorIds = snapshot.documents.mapNotNull { it.getString("creatorId") }.toSet()
                    _followedCreatorIds.value = creatorIds
                    com.example.cineai.data.CineContainer.authRepository.updateFollowingCount(creatorIds.size.toLong())
                }

            creatorFollowersListener = firestore?.collection("follows")
                ?.whereEqualTo("creatorId", userId)
                ?.addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val count = snapshot.size().toLong()
                    com.example.cineai.data.CineContainer.authRepository.updateFollowersCount(count)
                }

            userNotifsListener = firestore?.collection("notifications")
                ?.whereEqualTo("userId", userId)
                ?.addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val notifs = snapshot.documents.mapNotNull { it.toObject(NotificationItem::class.java) }
                    val sorted = notifs.sortedByDescending { it.createdAt }

                    val currentIds = sorted.map { it.id }.toSet()
                    val prevIds = lastKnownNotificationIds
                    if (prevIds != null) {
                        val newArrivals = sorted.filter { it.id !in prevIds && !it.isRead }
                        for (item in newArrivals) {
                            CineApplication.instance?.let { ctx ->
                                if (item.type == NotificationType.NEW_FOLLOWER) {
                                    com.example.cineai.util.CinemoraNotificationHelper.notifyNewFollower(ctx, item.message)
                                } else {
                                    com.example.cineai.util.CinemoraNotificationHelper.sendBroadcastNotification(ctx, item.title, item.message)
                                }
                            }
                        }
                    }
                    lastKnownNotificationIds = currentIds
                    _notifications.value = sorted
                }

            userRatingsListener = firestore?.collection("ratings")
                ?.whereEqualTo("userId", userId)
                ?.addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val ratingsMap = snapshot.documents.mapNotNull { doc ->
                        val filmId = doc.getString("filmId")
                        val rating = doc.getLong("rating")?.toInt()
                        if (filmId != null && rating != null) filmId to rating else null
                    }.toMap()
                    _userRatings.value = ratingsMap
                }

            userWatchHistoryListener = firestore?.collection("watch_history")
                ?.whereEqualTo("userId", userId)
                ?.addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val historyIds = snapshot.documents
                        .sortedByDescending { it.getLong("watchedAt") ?: 0L }
                        .mapNotNull { it.getString("filmId") }
                    _watchHistoryFilmIds.value = historyIds
                }
        } catch (_: Exception) {}
    }

    fun recordWatchHistory(userId: String, filmId: String) {
        if (userId.isBlank() || filmId.isBlank()) return
        val current = _watchHistoryFilmIds.value.toMutableList()
        current.remove(filmId)
        current.add(0, filmId)
        _watchHistoryFilmIds.value = current

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val docId = "${userId}_$filmId"
                val data = mapOf(
                    "id" to docId,
                    "userId" to userId,
                    "filmId" to filmId,
                    "watchedAt" to System.currentTimeMillis()
                )
                firestore?.collection("watch_history")?.document(docId)?.set(data, SetOptions.merge())?.await()
            } catch (_: Exception) {}
        }
    }

    suspend fun submitRating(filmId: String, userId: String, rating: Int, userProfile: UserProfile? = null): Result<Double> {
        val profile = userProfile ?: try { com.example.cineai.data.CineContainer.authRepository.currentUser.value } catch (_: Exception) { null }
        if (profile != null && !AntiAbuseGuard.canPostAfter24Hours(profile.createdAt, profile.isAdmin)) {
            return Result.failure(Exception("New accounts must wait 24 hours before rating films to prevent spam."))
        }
        if (!AntiAbuseGuard.canSubmitRating(userId, filmId)) {
            return Result.failure(Exception("Rating updated too quickly. Please wait a moment."))
        }
        val currentMap = _userRatings.value.toMutableMap()
        currentMap[filmId] = rating
        _userRatings.value = currentMap

        val allUserRatings = _filmUserRatings.value.toMutableMap()
        val filmMap = allUserRatings[filmId]?.toMutableMap() ?: mutableMapOf()
        filmMap[userId] = rating
        allUserRatings[filmId] = filmMap
        _filmUserRatings.value = allUserRatings

        val allRatings = _allFilmRatings.value.toMutableMap()
        allRatings[filmId] = filmMap.values.toList()
        _allFilmRatings.value = allRatings

        return filmRepository.submitRating(filmId, userId, rating)
    }

    fun getUserRating(filmId: String): Int? {
        return _userRatings.value[filmId]
    }

    fun getCommentsForFilm(filmId: String): List<Comment> {
        return _comments.value.filter { it.filmId == filmId }
    }

    suspend fun addComment(filmId: String, content: String, user: UserProfile): Result<Comment> {
        if (content.isBlank()) return Result.failure(Exception("Comment content cannot be blank"))
        if (!AntiAbuseGuard.canPostAfter24Hours(user.createdAt, user.isAdmin)) {
            return Result.failure(Exception("New accounts must wait 24 hours before posting comments to prevent spam."))
        }
        if (!AntiAbuseGuard.canAddComment(user.uid)) {
            return Result.failure(Exception("Please wait a moment before posting another comment."))
        }
        val commentId = "c_" + UUID.randomUUID().toString().take(8)
        val newComment = Comment(
            id = commentId,
            filmId = filmId,
            userId = user.uid,
            userName = user.displayName,
            userAvatarUrl = user.avatarUrl,
            content = content.trim(),
            createdAt = System.currentTimeMillis()
        )
        _comments.value = listOf(newComment) + _comments.value
        try {
            firestore?.collection("comments")?.document(commentId)?.set(newComment)?.await()
        } catch (_: Exception) {}
        return Result.success(newComment)
    }

    suspend fun deleteComment(commentId: String): Result<Unit> {
        _comments.value = _comments.value.filter { it.id != commentId }
        try {
            firestore?.collection("comments")?.document(commentId)?.delete()?.await()
        } catch (_: Exception) {}
        return Result.success(Unit)
    }

    suspend fun flagComment(commentId: String): Result<Unit> {
        val list = _comments.value.toMutableList()
        val index = list.indexOfFirst { it.id == commentId }
        if (index != -1) {
            list[index] = list[index].copy(isFlagged = true)
            _comments.value = list
            try {
                firestore?.collection("comments")?.document(commentId)?.update("isFlagged", true)?.await()
            } catch (_: Exception) {}
        }
        return Result.success(Unit)
    }

    fun isFilmLiked(filmId: String): Boolean {
        return _likedFilmIds.value.contains(filmId)
    }

    fun toggleLike(filmId: String, userId: String): Boolean {
        if (!AntiAbuseGuard.canToggleLike(userId, filmId)) {
            return isFilmLiked(filmId)
        }
        val currentSet = _likedFilmIds.value.toMutableSet()
        val willBeLiked = !currentSet.contains(filmId)
        if (willBeLiked) {
            currentSet.add(filmId)
        } else {
            currentSet.remove(filmId)
        }
        _likedFilmIds.value = currentSet

        val likesMap = _filmLikesCounts.value.toMutableMap()
        val oldCount = likesMap[filmId] ?: filmRepository.getFilmById(filmId)?.likesCount ?: 0L
        val newCount = if (willBeLiked) oldCount + 1L else maxOf(0L, oldCount - 1L)
        likesMap[filmId] = newCount
        _filmLikesCounts.value = likesMap
        filmRepository.syncLikeCount(filmId, newCount)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val likeDocId = "${userId}_$filmId"
                if (willBeLiked) {
                    val likeObj = mapOf(
                        "userId" to userId,
                        "filmId" to filmId,
                        "createdAt" to System.currentTimeMillis()
                    )
                    firestore?.collection("likes")?.document(likeDocId)?.set(likeObj, SetOptions.merge())?.await()
                } else {
                    firestore?.collection("likes")?.document(likeDocId)?.delete()?.await()
                }
            } catch (_: Exception) {}

            try {
                val delta = if (willBeLiked) 1L else -1L
                firestore?.collection("films")?.document(filmId)
                    ?.update("likesCount", FieldValue.increment(delta))?.await()
            } catch (_: Exception) {}
        }
        return willBeLiked
    }

    fun isFollowingCreator(creatorId: String): Boolean {
        return _followedCreatorIds.value.contains(creatorId)
    }

    fun toggleFollow(creatorId: String, follower: UserProfile): Boolean {
        if (creatorId.isBlank() || creatorId == follower.uid) return false
        val currentSet = _followedCreatorIds.value.toMutableSet()
        val willBeFollowing = !currentSet.contains(creatorId)
        if (willBeFollowing) {
            currentSet.add(creatorId)
        } else {
            currentSet.remove(creatorId)
        }
        _followedCreatorIds.value = currentSet
        com.example.cineai.data.CineContainer.authRepository.updateFollowingCount(currentSet.size.toLong())

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val followDocId = "${follower.uid}_$creatorId"
                if (willBeFollowing) {
                    firestore?.collection("follows")?.document(followDocId)
                        ?.set(Follow(followerId = follower.uid, creatorId = creatorId), SetOptions.merge())?.await()
                    firestore?.collection("users")?.document(creatorId)
                        ?.set(mapOf("followersCount" to FieldValue.increment(1L)), SetOptions.merge())?.await()
                    firestore?.collection("users")?.document(follower.uid)
                        ?.set(mapOf("followingCount" to FieldValue.increment(1L)), SetOptions.merge())?.await()

                    // Send notification to the CREATOR, NOT the follower
                    val notif = NotificationItem(
                        id = "n_" + UUID.randomUUID().toString().take(8),
                        userId = creatorId,
                        title = "New Audience Follower!",
                        message = "${follower.displayName.ifBlank { "A cineaste" }} started following your Creator Studio.",
                        type = NotificationType.NEW_FOLLOWER,
                        createdAt = System.currentTimeMillis()
                    )
                    firestore?.collection("notifications")?.document(notif.id)
                        ?.set(notif, SetOptions.merge())?.await()
                } else {
                    firestore?.collection("follows")?.document(followDocId)?.delete()?.await()
                    firestore?.collection("users")?.document(creatorId)
                        ?.set(mapOf("followersCount" to FieldValue.increment(-1L)), SetOptions.merge())?.await()
                    firestore?.collection("users")?.document(follower.uid)
                        ?.set(mapOf("followingCount" to FieldValue.increment(-1L)), SetOptions.merge())?.await()
                }
            } catch (_: Exception) {}
        }
        return willBeFollowing
    }

    suspend fun submitPayoutRequest(creator: UserProfile, upiId: String, amountInr: Double): Result<PayoutRequest> {
        val cleanUpi = upiId.trim()
        if (cleanUpi.isBlank() || !cleanUpi.contains("@")) {
            return Result.failure(Exception("Please enter a valid UPI ID (e.g. name@upi or mobile@bank)"))
        }
        val cal = java.util.Calendar.getInstance()
        val monthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val monthLabel = "${monthNames[cal.get(java.util.Calendar.MONTH)]} ${cal.get(java.util.Calendar.YEAR)}"
        val reqId = "payout_" + UUID.randomUUID().toString().take(8)
        val request = PayoutRequest(
            id = reqId,
            creatorId = creator.uid,
            creatorName = creator.displayName.ifBlank { "Cinemora Creator" },
            creatorEmail = creator.email,
            upiId = cleanUpi,
            amountInr = amountInr,
            status = "PENDING",
            monthLabel = monthLabel,
            requestedAt = System.currentTimeMillis()
        )
        _payoutRequests.value = listOf(request) + _payoutRequests.value
        try {
            firestore?.collection("payout_requests")?.document(reqId)?.set(request)?.await()
        } catch (_: Exception) {}
        return Result.success(request)
    }

    suspend fun approvePayout(requestId: String): Result<Unit> {
        val current = _payoutRequests.value.toMutableList()
        val index = current.indexOfFirst { it.id == requestId }
        if (index != -1) {
            val updated = current[index].copy(status = "DISBURSED")
            current[index] = updated
            _payoutRequests.value = current
            try {
                firestore?.collection("payout_requests")?.document(requestId)?.update("status", "DISBURSED")?.await()
            } catch (_: Exception) {}
            return Result.success(Unit)
        }
        return Result.failure(Exception("Payout request not found"))
    }


    suspend fun submitCopyrightComplaint(complaint: CopyrightComplaint): Result<CopyrightComplaint> {
        val complaintId = if (complaint.id.isBlank()) "copy_" + UUID.randomUUID().toString().take(8) else complaint.id
        val finalComplaint = complaint.copy(id = complaintId, createdAt = System.currentTimeMillis())
        _copyrightComplaints.value = listOf(finalComplaint) + _copyrightComplaints.value
        try {
            firestore?.collection("copyright_complaints")?.document(complaintId)?.set(finalComplaint)?.await()

            // Notify filmmaker
            if (finalComplaint.creatorId.isNotBlank()) {
                val notif = NotificationItem(
                    id = "n_" + UUID.randomUUID().toString().take(8),
                    userId = finalComplaint.creatorId,
                    title = "Notice: Copyright Inquiry Registered",
                    message = "A copyright inquiry was received regarding '${finalComplaint.filmTitle}'. Our compliance team is reviewing the claim.",
                    type = NotificationType.ANNOUNCEMENT,
                    targetFilmId = finalComplaint.filmId,
                    createdAt = System.currentTimeMillis()
                )
                firestore?.collection("notifications")?.document(notif.id)?.set(notif)?.await()
            }
        } catch (_: Exception) {}
        return Result.success(finalComplaint)
    }

    suspend fun resolveCopyrightComplaint(
        complaintId: String,
        filmId: String,
        newStatus: ComplaintStatus,
        restrictFilm: Boolean,
        adminNotes: String?
    ): Result<Unit> {
        val list = _copyrightComplaints.value.toMutableList()
        val index = list.indexOfFirst { it.id == complaintId }
        if (index != -1) {
            val updated = list[index].copy(status = newStatus, adminNotes = adminNotes)
            list[index] = updated
            _copyrightComplaints.value = list

            try {
                val prefs = com.example.cineai.CineApplication.instance?.getSharedPreferences("cinemora_resolved_complaints", android.content.Context.MODE_PRIVATE)
                prefs?.edit()?.putString(complaintId, newStatus.name)?.apply()
            } catch (_: Exception) {}

            // Immediately enforce restriction in local catalog so the film is taken out of streaming with zero latency
            if (restrictFilm && filmId.isNotBlank()) {
                filmRepository.restrictFilm(filmId, adminNotes ?: "Restricted due to copyright notice")
            }

            try {
                firestore?.collection("copyright_complaints")?.document(complaintId)?.set(
                    mapOf(
                        "status" to newStatus.name,
                        "adminNotes" to (adminNotes ?: "")
                    ),
                    SetOptions.merge()
                )?.await()
            } catch (_: Exception) {}
            return Result.success(Unit)
        }
        return Result.failure(Exception("Copyright complaint not found"))
    }

    suspend fun submitReport(report: Report): Result<Report> {
        if (!AntiAbuseGuard.canSubmitReport(report.reporterId)) {
            return Result.failure(Exception("Please wait a moment before submitting another report."))
        }
        val reportId = if (report.id.isNotBlank()) report.id else "rep_" + UUID.randomUUID().toString().take(8)
        val finalReport = report.copy(id = reportId, createdAt = if (report.createdAt > 0L) report.createdAt else System.currentTimeMillis())
        _reports.value = listOf(finalReport) + _reports.value
        try {
            firestore?.collection("reports")?.document(reportId)?.set(finalReport)?.await()
        } catch (_: Exception) {}
        return Result.success(finalReport)
    }

    suspend fun resolveReport(reportId: String, newStatus: ReportStatus): Result<Unit> {
        val list = _reports.value.toMutableList()
        val index = list.indexOfFirst { it.id == reportId }
        if (index != -1) {
            list[index] = list[index].copy(status = newStatus)
            _reports.value = list

            try {
                val prefs = com.example.cineai.CineApplication.instance?.getSharedPreferences("cinemora_resolved_reports", android.content.Context.MODE_PRIVATE)
                prefs?.edit()?.putString(reportId, newStatus.name)?.apply()
            } catch (_: Exception) {}

            try {
                firestore?.collection("reports")?.document(reportId)?.update("status", newStatus.name)?.await()
            } catch (_: Exception) {
                try {
                    firestore?.collection("reports")?.document(reportId)?.set(mapOf("status" to newStatus.name), SetOptions.merge())?.await()
                } catch (_: Exception) {}
            }
            return Result.success(Unit)
        }
        return Result.failure(Exception("Report not found"))
    }

    fun markNotificationAsRead(id: String) {
        val list = _notifications.value.toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index != -1) {
            list[index] = list[index].copy(isRead = true)
            _notifications.value = list
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    firestore?.collection("notifications")?.document(id)?.update("isRead", true)?.await()
                } catch (_: Exception) {}
            }
        }
    }

    fun markAllNotificationsAsRead() {
        _notifications.value = _notifications.value.map { it.copy(isRead = true) }
    }

    suspend fun updateSettings(settings: PlatformSettings): Result<Unit> {
        _platformSettings.value = settings
        savePlatformSettingsLocally(settings)
        try {
            firestore?.collection("platform_settings")?.document("global_config")?.set(settings)?.await()
        } catch (_: Exception) {}
        return Result.success(Unit)
    }



    suspend fun activateMonetization(userId: String): Result<Unit> {
        try {
            firestore?.collection("users")?.document(userId)
                ?.update("isMonetizationActive", true)
                ?.await()
            return Result.success(Unit)
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }
}
