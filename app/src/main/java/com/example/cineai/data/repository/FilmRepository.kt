package com.example.cineai.data.repository

import android.content.Context
import com.example.cineai.CineApplication
import com.example.cineai.data.model.Film
import com.example.cineai.data.model.FilmStatus
import com.example.cineai.data.model.VideoSourceType
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class FilmRepository(
    private val firestore: FirebaseFirestore? = try { FirebaseFirestore.getInstance() } catch (_: Exception) { null }
) {
    // Master in-memory films state loaded instantly from local disk cache, delta-synced with Firestore
    private val _films = MutableStateFlow<List<Film>>(emptyList())
    val films: StateFlow<List<Film>> = _films.asStateFlow()

    private val liveLikes = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val liveViews = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val liveRatingScores = java.util.concurrent.ConcurrentHashMap<String, Double>()
    private val liveRatingCounts = java.util.concurrent.ConcurrentHashMap<String, Int>()

    @Volatile private var cachedFeaturedFilm: Film? = null
    @Volatile private var cachedTrending: List<Film> = emptyList()
    @Volatile private var cachedNewReleases: List<Film> = emptyList()
    @Volatile private var cachedTopRated: List<Film> = emptyList()
    private val cachedGenreMap = java.util.concurrent.ConcurrentHashMap<String, List<Film>>()

    init {
        // Step 1: Instant 0ms Local Load (0 reads, 100% offline-ready)
        val localFilms = loadFilmsFromDisk()
        if (localFilms.isNotEmpty()) {
            recomputeCategoryCaches(localFilms)
            _films.value = localFilms
        }

        // Step 2: Background smart sync (1-read catalog check with 15-minute cooldown)
        syncCatalog(forceServer = localFilms.isEmpty())
    }

    private fun saveFilmsToDisk(filmsList: List<Film>) {
        try {
            val ctx = CineApplication.instance ?: return
            val file = File(ctx.filesDir, "cinemora_films_cache.json")
            val arr = JSONArray()
            for (f in filmsList) {
                val obj = JSONObject()
                obj.put("id", f.id)
                obj.put("title", f.title)
                obj.put("description", f.description)
                obj.put("genre", f.genre)
                obj.put("language", f.language)
                obj.put("durationSeconds", f.durationSeconds)
                obj.put("thumbnailUrl", f.thumbnailUrl)
                obj.put("bannerUrl", f.bannerUrl)
                obj.put("videoUrl", f.videoUrl)
                obj.put("videoSourceType", f.videoSourceType.name)
                obj.put("creatorId", f.creatorId)
                obj.put("creatorName", f.creatorName)
                obj.put("creatorAvatarUrl", f.creatorAvatarUrl)
                obj.put("productionType", f.productionType)
                obj.put("isAiGenerated", f.isAiGenerated)
                val toolsArr = JSONArray()
                f.aiToolsUsed.forEach { toolsArr.put(it) }
                obj.put("aiToolsUsed", toolsArr)
                obj.put("aiPromptNotes", f.aiPromptNotes)
                obj.put("copyrightConfirmed", f.copyrightConfirmed)
                obj.put("contentRating", f.contentRating)
                obj.put("status", f.status.name)
                obj.put("rejectionReason", f.rejectionReason ?: "")
                obj.put("viewsCount", f.viewsCount)
                obj.put("likesCount", f.likesCount)
                obj.put("ratingAverage", f.ratingAverage)
                obj.put("ratingsCount", f.ratingsCount)
                obj.put("featured", f.featured)
                obj.put("isVerified", f.isVerified)
                obj.put("boostPriority", f.boostPriority)
                obj.put("createdAt", f.createdAt)
                f.publishedAt?.let { obj.put("publishedAt", it) }
                arr.put(obj)
            }
            file.writeText(arr.toString())
        } catch (_: Exception) {}
    }

    private fun loadFilmsFromDisk(): List<Film> {
        return try {
            val ctx = CineApplication.instance ?: return emptyList()
            val file = File(ctx.filesDir, "cinemora_films_cache.json")
            if (!file.exists()) return emptyList()
            val text = file.readText()
            if (text.isBlank()) return emptyList()
            val arr = JSONArray(text)
            val list = mutableListOf<Film>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val tools = mutableListOf<String>()
                val toolsArr = obj.optJSONArray("aiToolsUsed")
                if (toolsArr != null) {
                    for (j in 0 until toolsArr.length()) {
                        tools.add(toolsArr.getString(j))
                    }
                }
                val film = Film(
                    id = obj.optString("id", ""),
                    title = obj.optString("title", ""),
                    description = obj.optString("description", ""),
                    genre = obj.optString("genre", "Sci-Fi"),
                    language = obj.optString("language", "English"),
                    durationSeconds = obj.optInt("durationSeconds", 180),
                    thumbnailUrl = obj.optString("thumbnailUrl", ""),
                    bannerUrl = obj.optString("bannerUrl", ""),
                    videoUrl = obj.optString("videoUrl", ""),
                    videoSourceType = try { VideoSourceType.valueOf(obj.optString("videoSourceType", "GOOGLE_DRIVE")) } catch (_: Exception) { VideoSourceType.GOOGLE_DRIVE },
                    creatorId = obj.optString("creatorId", ""),
                    creatorName = obj.optString("creatorName", ""),
                    creatorAvatarUrl = obj.optString("creatorAvatarUrl", ""),
                    productionType = obj.optString("productionType", "Indie Film"),
                    isAiGenerated = obj.optBoolean("isAiGenerated", false),
                    aiToolsUsed = tools,
                    aiPromptNotes = obj.optString("aiPromptNotes", ""),
                    copyrightConfirmed = obj.optBoolean("copyrightConfirmed", true),
                    contentRating = obj.optString("contentRating", "U/A 13+"),
                    status = try { FilmStatus.valueOf(obj.optString("status", "APPROVED")) } catch (_: Exception) { FilmStatus.APPROVED },
                    rejectionReason = obj.optString("rejectionReason").takeIf { it.isNotBlank() },
                    viewsCount = obj.optLong("viewsCount", 0L),
                    likesCount = obj.optLong("likesCount", 0L),
                    ratingAverage = obj.optDouble("ratingAverage", 0.0),
                    ratingsCount = obj.optInt("ratingsCount", 0),
                    featured = obj.optBoolean("featured", false),
                    isVerified = obj.optBoolean("isVerified", false),
                    boostPriority = obj.optInt("boostPriority", 0),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    publishedAt = if (obj.has("publishedAt")) obj.optLong("publishedAt") else null
                )
                list.add(film)
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun notifyCatalogUpdated() {
        try {
            saveFilmsToDisk(_films.value)
            val now = System.currentTimeMillis()
            firestore?.collection("metadata")?.document("catalog")?.set(
                mapOf(
                    "lastUpdated" to now,
                    "totalFilms" to _films.value.size
                ),
                SetOptions.merge()
            )?.await()
            val prefs = CineApplication.instance?.getSharedPreferences("cinemora_film_sync", Context.MODE_PRIVATE)
            prefs?.edit()?.putLong("local_catalog_version", now)?.apply()
        } catch (_: Exception) {}
    }

    /**
     * Highly optimized catalog synchronizer:
     * - Cooldown Throttling: If synced within 15 minutes and local cache is valid, 0 network reads.
     * - 1-Read Catalog Check: Reads only /metadata/catalog. If version matches, aborts immediately (1 read).
     * - Full collection read only occurs if catalog has new releases or if cache was empty.
     */
    fun syncCatalog(forceServer: Boolean = false) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val ctx = CineApplication.instance ?: return@launch
                val prefs = ctx.getSharedPreferences("cinemora_film_sync", Context.MODE_PRIVATE)
                val lastSyncTime = prefs.getLong("last_sync_timestamp", 0L)
                val localVersion = prefs.getLong("local_catalog_version", 0L)
                val now = System.currentTimeMillis()

                // 15-minute cooldown between background server requests if local cache is present
                if (!forceServer && _films.value.isNotEmpty() && (now - lastSyncTime < 15 * 60 * 1000L)) {
                    return@launch // Zero reads!
                }

                // Step 1: Read single metadata document (1 read total)
                var remoteVersion = 0L
                try {
                    val metaSnap = firestore?.collection("metadata")?.document("catalog")?.get()?.await()
                    remoteVersion = metaSnap?.getLong("lastUpdated") ?: 0L
                } catch (_: Exception) {}

                // If catalog is unchanged and we already have films locally, we are done!
                if (!forceServer && _films.value.isNotEmpty() && remoteVersion > 0L && remoteVersion <= localVersion) {
                    prefs.edit().putLong("last_sync_timestamp", now).apply()
                    return@launch // Cost: 1 single read!
                }

                // Step 2: Fetch remote films (only executed when new films released or cache empty)
                val snapshot = firestore?.collection("films")?.get()?.await() ?: return@launch
                val remoteFilms = snapshot.documents.mapNotNull { it.toObject(Film::class.java) }
                if (remoteFilms.isNotEmpty()) {
                    val currentMap = _films.value.associateBy { it.id }
                    val merged = remoteFilms.map { film ->
                        val existing = currentMap[film.id]
                        val lCount = maxOf(film.likesCount, existing?.likesCount ?: 0L, liveLikes[film.id] ?: 0L)
                        val vCount = maxOf(film.viewsCount, existing?.viewsCount ?: 0L, liveViews[film.id] ?: 0L)
                        val rCount = maxOf(film.ratingsCount, existing?.ratingsCount ?: 0, liveRatingCounts[film.id] ?: 0)
                        val rAvg = if ((liveRatingCounts[film.id] ?: 0) > 0) {
                            liveRatingScores[film.id] ?: film.ratingAverage
                        } else if (existing != null && existing.ratingsCount > film.ratingsCount) {
                            existing.ratingAverage
                        } else {
                            film.ratingAverage
                        }
                        film.copy(
                            likesCount = lCount,
                            viewsCount = vCount,
                            ratingsCount = rCount,
                            ratingAverage = rAvg
                        )
                    }

                    recomputeCategoryCaches(merged)
                    _films.value = merged
                    saveFilmsToDisk(merged)

                    val effectiveVersion = if (remoteVersion > 0L) remoteVersion else now
                    prefs.edit()
                        .putLong("local_catalog_version", effectiveVersion)
                        .putLong("last_sync_timestamp", now)
                        .apply()

                    if (remoteVersion == 0L) {
                        try {
                            firestore?.collection("metadata")?.document("catalog")?.set(
                                mapOf("lastUpdated" to now, "totalFilms" to merged.size),
                                SetOptions.merge()
                            )?.await()
                        } catch (_: Exception) {}
                    }
                }
            } catch (_: Exception) {
                // Offline fallback - local disk cache is already serving UI seamlessly
            }
        }
    }

    private fun recomputeCategoryCaches(filmsList: List<Film>) {
        try {
            val approved = filmsList.filter { it.status == FilmStatus.APPROVED }
            // 100% Organic Spotlight & Hero Selection based purely on views & audience ratings
            cachedFeaturedFilm = approved.maxByOrNull { (it.viewsCount * 3) + (it.ratingAverage * 50).toLong() }
                ?: approved.firstOrNull { it.featured }
                ?: approved.firstOrNull()

            // 100% Organic Trending: Ranked purely by views
            val trending = approved
                .sortedWith(
                    compareByDescending<Film> { it.viewsCount }
                        .thenByDescending { it.createdAt }
                )
            cachedTrending = trending

            cachedNewReleases = approved
                .sortedByDescending { it.createdAt }

            cachedTopRated = approved
                .filter { it.ratingsCount > 0 && it.ratingAverage >= 3.5 }
                .sortedWith(
                    compareByDescending<Film> { it.ratingAverage }
                        .thenByDescending { it.ratingsCount }
                        .thenByDescending { it.viewsCount }
                )

            val newGenreMap = java.util.concurrent.ConcurrentHashMap<String, List<Film>>()
            for (f in approved) {
                val g = f.genre.trim().lowercase()
                val cur = newGenreMap[g] ?: emptyList()
                newGenreMap[g] = (cur + f).sortedByDescending { it.viewsCount }
            }
            cachedGenreMap.clear()
            cachedGenreMap.putAll(newGenreMap)
        } catch (_: Exception) {}
    }


    val approvedFilms = _films.map { list ->
        list.filter { it.status == FilmStatus.APPROVED }
    }

    val pendingFilms = _films.map { list ->
        list.filter { it.status == FilmStatus.PENDING }
    }

    val rejectedFilms = _films.map { list ->
        list.filter { it.status == FilmStatus.REJECTED }
    }

    fun getFilmById(id: String): Film? {
        return _films.value.firstOrNull { it.id == id }
    }

    
    fun getEligibleApprovedFilms(userAge: Int = 0): List<Film> {
        return _films.value.filter { film ->
            if (film.status != FilmStatus.APPROVED) {
                false
            } else if (userAge > 0) {
                film.isUserAgeEligible(userAge)
            } else {
                // When user is guest or age is unconfirmed, hide "A" (Adult 18+) titles
                film.minAgeRequired < 18
            }
        }
    }

    fun getSpotlightFilms(userAge: Int = 0): List<Film> {
        val approved = getEligibleApprovedFilms(userAge)
        if (approved.isEmpty()) return emptyList()

        // 1. Manually boosted / featured spotlight films first (controlled by Admin in DB)
        val manualSpotlights = approved
            .filter { it.featured || it.boostPriority > 0 }
            .sortedByDescending { it.boostPriority }

        if (manualSpotlights.size >= 3) {
            return manualSpotlights.take(3)
        }

        // 2. Fill remaining slots up to 3 using top-rated / trending films so hero always has 3
        val existingIds = manualSpotlights.map { it.id }.toSet()
        val fill = approved
            .filterNot { it.id in existingIds }
            .sortedWith(
                compareByDescending<Film> { (it.viewsCount * 3) + (it.ratingAverage * 50).toLong() }
                    .thenByDescending { it.createdAt }
            )
            .take(3 - manualSpotlights.size)

        return (manualSpotlights + fill).take(3)
    }

    fun updateFilmsFromRemote(remoteFilms: List<Film>) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (remoteFilms.isNotEmpty()) {
                    val currentMap = _films.value.associateBy { it.id }
                    val merged = remoteFilms.map { film ->
                        val existing = currentMap[film.id]
                        val lCount = maxOf(film.likesCount, existing?.likesCount ?: 0L, liveLikes[film.id] ?: 0L)
                        val vCount = maxOf(film.viewsCount, existing?.viewsCount ?: 0L, liveViews[film.id] ?: 0L)
                        val rCount = maxOf(film.ratingsCount, existing?.ratingsCount ?: 0, liveRatingCounts[film.id] ?: 0)
                        val rAvg = if ((liveRatingCounts[film.id] ?: 0) > 0) {
                            liveRatingScores[film.id] ?: film.ratingAverage
                        } else if (existing != null && existing.ratingsCount > film.ratingsCount) {
                            existing.ratingAverage
                        } else {
                            film.ratingAverage
                        }
                        film.copy(
                            likesCount = lCount,
                            viewsCount = vCount,
                            ratingsCount = rCount,
                            ratingAverage = rAvg
                        )
                    }
                    recomputeCategoryCaches(merged)
                    _films.value = merged
                    saveFilmsToDisk(merged)
                }
            } catch (_: Exception) {}
        }
    }

    fun getFeaturedFilm(userAge: Int = 0): Film? {
        val approved = getEligibleApprovedFilms(userAge)
        return approved.firstOrNull { it.featured }
            ?: approved.maxByOrNull { (it.viewsCount * 2) + (it.ratingAverage * 50).toLong() }
            ?: approved.firstOrNull()
    }

    fun getTrendingFilms(userAge: Int = 0): List<Film> {
        val eligible = getEligibleApprovedFilms(userAge)
        return eligible
            .filter { it.viewsCount > 0 }
            .sortedByDescending { it.viewsCount }
            .ifEmpty { getNewReleases(userAge) }
    }

    fun getNewReleases(userAge: Int = 0): List<Film> {
        return getEligibleApprovedFilms(userAge)
            .sortedByDescending { it.createdAt }
    }

    fun getTopRatedFilms(userAge: Int = 0): List<Film> {
        return getEligibleApprovedFilms(userAge)
            .filter { it.ratingsCount > 0 && it.ratingAverage >= 3.5 }
            .sortedWith(
                compareByDescending<Film> { it.ratingAverage }
                    .thenByDescending { it.ratingsCount }
                    .thenByDescending { it.viewsCount }
            )
    }

    fun getFilmsByGenre(genre: String, userAge: Int = 0): List<Film> {
        return getEligibleApprovedFilms(userAge).filter {
            it.genre.equals(genre, ignoreCase = true)
        }
    }

    fun getCreatorFilms(creatorId: String): List<Film> {
        return _films.value.filter { it.creatorId == creatorId }
    }

    suspend fun submitFilm(film: Film): Result<Film> {
        val filmId = if (film.id.isBlank()) "film_" + UUID.randomUUID().toString().take(8) else film.id
        val newFilm = film.copy(
            id = filmId,
            status = FilmStatus.PENDING,
            createdAt = System.currentTimeMillis()
        )
        _films.value = listOf(newFilm) + _films.value
        try {
            firestore?.collection("films")?.document(filmId)?.set(newFilm)?.await()
            notifyCatalogUpdated()
        } catch (_: Exception) {}
        return Result.success(newFilm)
    }


    suspend fun restrictFilm(filmId: String, reason: String?): Result<Unit> {
        val currentList = _films.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == filmId }
        if (index != -1) {
            val isRestricting = reason != null
            val updated = currentList[index].copy(
                isRestricted = isRestricting,
                status = FilmStatus.APPROVED,
                restrictionReason = reason
            )
            currentList[index] = updated
            recomputeCategoryCaches(currentList)
            _films.value = currentList
            saveFilmsToDisk(currentList)
            try {
                val updates = mutableMapOf<String, Any>(
                    "isRestricted" to isRestricting,
                    "status" to FilmStatus.APPROVED.name
                )
                if (reason != null) {
                    updates["restrictionReason"] = reason
                } else {
                    updates["restrictionReason"] = FieldValue.delete()
                }
                firestore?.collection("films")?.document(filmId)?.set(
                    updates,
                    SetOptions.merge()
                )?.await()
                notifyCatalogUpdated()
            } catch (_: Exception) {}
            return Result.success(Unit)
        }
        return Result.failure(Exception("Film not found"))
    }

    suspend fun updateFilmClassification(
        filmId: String,
        contentRating: String,
        contentWarnings: List<String>
    ): Result<Unit> {
        val currentList = _films.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == filmId }
        if (index != -1) {
            val updated = currentList[index].copy(
                contentRating = contentRating,
                contentWarnings = contentWarnings
            )
            currentList[index] = updated
            _films.value = currentList
            saveFilmsToDisk(currentList)
            try {
                firestore?.collection("films")?.document(filmId)?.set(
                    mapOf(
                        "contentRating" to contentRating,
                        "contentWarnings" to contentWarnings
                    ),
                    SetOptions.merge()
                )?.await()
                notifyCatalogUpdated()
            } catch (_: Exception) {}
            return Result.success(Unit)
        }
        return Result.failure(Exception("Film not found"))
    }

    suspend fun approveFilm(filmId: String): Result<Unit> {
        val currentList = _films.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == filmId }
        if (index != -1) {
            val updated = currentList[index].copy(
                status = FilmStatus.APPROVED,
                rejectionReason = null,
                publishedAt = System.currentTimeMillis()
            )
            currentList[index] = updated
            _films.value = currentList
            com.example.cineai.CineApplication.instance?.let { ctx ->
                com.example.cineai.util.CinemoraNotificationHelper.notifyNewPremiere(ctx, updated.title, updated.genre)
            }
            try {
                firestore?.collection("films")?.document(filmId)?.set(
                    mapOf(
                        "status" to FilmStatus.APPROVED.name,
                        "publishedAt" to updated.publishedAt,
                        "rejectionReason" to null
                    ),
                    SetOptions.merge()
                )?.await()
                if (updated.creatorId.isNotBlank()) {
                    firestore?.collection("users")?.document(updated.creatorId)
                        ?.set(mapOf("approvedFilmsCount" to FieldValue.increment(1L)), SetOptions.merge())
                        ?.await()
                }
                notifyCatalogUpdated()
            } catch (_: Exception) {}
            return Result.success(Unit)
        }
        return Result.failure(Exception("Film not found"))
    }

    suspend fun rejectFilm(filmId: String, reason: String): Result<Unit> {
        val currentList = _films.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == filmId }
        if (index != -1) {
            val updated = currentList[index].copy(
                status = FilmStatus.REJECTED,
                rejectionReason = reason
            )
            currentList[index] = updated
            _films.value = currentList
            try {
                firestore?.collection("films")?.document(filmId)?.set(
                    mapOf(
                        "status" to FilmStatus.REJECTED.name,
                        "rejectionReason" to reason
                    ),
                    SetOptions.merge()
                )?.await()
                notifyCatalogUpdated()
            } catch (_: Exception) {}
            return Result.success(Unit)
        }
        return Result.failure(Exception("Film not found"))
    }

    suspend fun adminUploadFilm(film: Film): Result<Film> {
        val filmId = if (film.id.isBlank()) "film_admin_" + UUID.randomUUID().toString().take(8) else film.id
        val approvedFilm = film.copy(
            id = filmId,
            status = FilmStatus.APPROVED,
            createdAt = System.currentTimeMillis(),
            publishedAt = System.currentTimeMillis()
        )
        _films.value = listOf(approvedFilm) + _films.value
        try {
            firestore?.collection("films")?.document(filmId)?.set(approvedFilm, SetOptions.merge())?.await()
            if (approvedFilm.creatorId.isNotBlank()) {
                firestore?.collection("users")?.document(approvedFilm.creatorId)
                    ?.set(mapOf("approvedFilmsCount" to FieldValue.increment(1L)), SetOptions.merge())
                    ?.await()
            }
            notifyCatalogUpdated()
        } catch (_: Exception) {}
        return Result.success(approvedFilm)
    }

    suspend fun deleteFilm(filmId: String): Result<Unit> {
        val target = _films.value.firstOrNull { it.id == filmId }
        _films.value = _films.value.filter { it.id != filmId }
        try {
            firestore?.collection("films")?.document(filmId)?.delete()?.await()
            if (target?.status == FilmStatus.APPROVED && target.creatorId.isNotBlank()) {
                firestore?.collection("users")?.document(target.creatorId)
                    ?.set(mapOf("approvedFilmsCount" to FieldValue.increment(-1L)), SetOptions.merge())
                    ?.await()
            }
            notifyCatalogUpdated()
        } catch (_: Exception) {}
        return Result.success(Unit)
    }

    fun batchSyncLikes(likesMap: Map<String, Long>) {
        if (likesMap.isEmpty()) return
        liveLikes.putAll(likesMap)
        val current = _films.value
        var changed = false
        val updated = current.map { film ->
            val newL = likesMap[film.id]
            if (newL != null && newL != film.likesCount) {
                changed = true
                film.copy(likesCount = newL)
            } else {
                film
            }
        }
        if (changed) {
            recomputeCategoryCaches(updated)
            _films.value = updated
        }
    }

    fun batchSyncRatings(ratingsMap: Map<String, List<Int>>) {
        if (ratingsMap.isEmpty()) return
        val current = _films.value
        var changed = false
        val updated = current.map { film ->
            val list = ratingsMap[film.id]
            if (!list.isNullOrEmpty()) {
                val newAvg = list.average()
                val newCount = list.size
                liveRatingScores[film.id] = newAvg
                liveRatingCounts[film.id] = newCount
                if (film.ratingAverage != newAvg || film.ratingsCount != newCount) {
                    changed = true
                    film.copy(ratingAverage = newAvg, ratingsCount = newCount)
                } else {
                    film
                }
            } else {
                film
            }
        }
        if (changed) {
            recomputeCategoryCaches(updated)
            _films.value = updated
        }
    }

    fun batchSyncViews(viewsMap: Map<String, Long>) {
        if (viewsMap.isEmpty()) return
        liveViews.putAll(viewsMap)
        val current = _films.value
        var changed = false
        val updated = current.map { film ->
            val newV = viewsMap[film.id]
            if (newV != null && newV > film.viewsCount) {
                changed = true
                film.copy(viewsCount = newV)
            } else {
                film
            }
        }
        if (changed) {
            recomputeCategoryCaches(updated)
            _films.value = updated
        }
    }

    fun syncLikeCount(filmId: String, count: Long) {
        liveLikes[filmId] = maxOf(liveLikes[filmId] ?: 0L, count)
        val currentList = _films.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == filmId }
        if (index != -1 && currentList[index].likesCount != count) {
            currentList[index] = currentList[index].copy(likesCount = count)
            recomputeCategoryCaches(currentList)
            _films.value = currentList
        }
    }

    fun syncFilmRating(filmId: String, average: Double, count: Int) {
        liveRatingScores[filmId] = average
        liveRatingCounts[filmId] = maxOf(liveRatingCounts[filmId] ?: 0, count)
        val currentList = _films.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == filmId }
        if (index != -1) {
            if (currentList[index].ratingAverage != average || currentList[index].ratingsCount != count) {
                currentList[index] = currentList[index].copy(ratingAverage = average, ratingsCount = count)
                recomputeCategoryCaches(currentList)
                _films.value = currentList
            }
        }
    }

    fun syncViewCount(filmId: String, count: Long) {
        liveViews[filmId] = maxOf(liveViews[filmId] ?: 0L, count)
        val currentList = _films.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == filmId }
        if (index != -1 && count > currentList[index].viewsCount) {
            currentList[index] = currentList[index].copy(viewsCount = count)
            recomputeCategoryCaches(currentList)
            _films.value = currentList
        }
    }

    fun incrementLikeCount(filmId: String, delta: Long) {
        val currentList = _films.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == filmId }
        if (index != -1) {
            val newCount = (currentList[index].likesCount + delta).coerceAtLeast(0L)
            liveLikes[filmId] = newCount
            val updated = currentList[index].copy(likesCount = newCount)
            currentList[index] = updated
            _films.value = currentList
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    firestore?.collection("films")?.document(filmId)
                        ?.update("likesCount", FieldValue.increment(delta))?.await()
                } catch (_: Exception) {
                    try {
                        firestore?.collection("films")?.document(filmId)
                            ?.set(mapOf("likesCount" to FieldValue.increment(delta)), SetOptions.merge())?.await()
                    } catch (_: Exception) {}
                }
            }
        }
    }

    fun incrementViewCount(filmId: String) {
        val currentList = _films.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == filmId }
        if (index != -1) {
            val newCount = currentList[index].viewsCount + 1L
            liveViews[filmId] = newCount
            val updated = currentList[index].copy(viewsCount = newCount)
            currentList[index] = updated
            _films.value = currentList
            recomputeCategoryCaches(currentList)
            saveFilmsToDisk(currentList)
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                firestore?.collection("films")?.document(filmId)
                    ?.update("viewsCount", FieldValue.increment(1L))?.await()
            } catch (_: Exception) {
                try {
                    firestore?.collection("films")?.document(filmId)
                        ?.set(mapOf("viewsCount" to FieldValue.increment(1L)), SetOptions.merge())?.await()
                } catch (_: Exception) {}
            }
        }
    }

    fun decrementViewCount(filmId: String) {
        val currentList = _films.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == filmId }
        if (index != -1) {
            val newCount = maxOf(0L, currentList[index].viewsCount - 1L)
            liveViews[filmId] = newCount
            val updated = currentList[index].copy(viewsCount = newCount)
            currentList[index] = updated
            _films.value = currentList
            recomputeCategoryCaches(currentList)
            saveFilmsToDisk(currentList)
        }
    }

    private val userRatingsCache = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.ConcurrentHashMap<String, Int>>()

    suspend fun submitRating(filmId: String, userId: String, ratingScore: Int): Result<Double> {
        val clampedRating = ratingScore.coerceIn(1, 5)
        val ratingId = "${filmId}_$userId"
        val ratingObj = mapOf(
            "id" to ratingId,
            "filmId" to filmId,
            "userId" to userId,
            "rating" to clampedRating,
            "createdAt" to System.currentTimeMillis()
        )

        val filmRatings = userRatingsCache.getOrPut(filmId) { java.util.concurrent.ConcurrentHashMap() }
        val previousRating = filmRatings[userId]
        filmRatings[userId] = clampedRating

        if (firestore != null) {
            try {
                firestore.collection("ratings").document(ratingId).set(ratingObj, SetOptions.merge()).await()
                val snap = firestore.collection("ratings").whereEqualTo("filmId", filmId).get().await()
                val allRatings = snap.documents.mapNotNull { it.getLong("rating")?.toInt() }
                val (avg, count) = if (allRatings.isNotEmpty()) {
                    allRatings.average() to allRatings.size
                } else {
                    clampedRating.toDouble() to 1
                }
                liveRatingScores[filmId] = avg
                liveRatingCounts[filmId] = count

                try {
                    firestore.collection("films").document(filmId).update(
                        mapOf(
                            "ratingAverage" to avg,
                            "ratingsCount" to count
                        )
                    ).await()
                } catch (_: Exception) {
                    firestore.collection("films").document(filmId).set(
                        mapOf(
                            "ratingAverage" to avg,
                            "ratingsCount" to count
                        ),
                        SetOptions.merge()
                    ).await()
                }

                val current = _films.value.toMutableList()
                val idx = current.indexOfFirst { it.id == filmId }
                if (idx != -1) {
                    current[idx] = current[idx].copy(ratingAverage = avg, ratingsCount = count)
                    _films.value = current
                    recomputeCategoryCaches(current)
                    saveFilmsToDisk(current)
                }
                return Result.success(avg)
            } catch (_: Exception) {
                // fall through to in-memory fallback
            }
        }

        val current = _films.value.toMutableList()
        val idx = current.indexOfFirst { it.id == filmId }
        if (idx != -1) {
            val oldFilm = current[idx]
            val (newAvg, newCount) = if (previousRating != null) {
                // User is changing their existing rating! Count does NOT increase!
                val count = oldFilm.ratingsCount.coerceAtLeast(1)
                val updatedAvg = ((oldFilm.ratingAverage * count) - previousRating + clampedRating) / count
                updatedAvg to count
            } else {
                // First-time rating by this user! Count increments by 1.
                val count = oldFilm.ratingsCount + 1
                val updatedAvg = ((oldFilm.ratingAverage * oldFilm.ratingsCount) + clampedRating) / count
                updatedAvg to count
            }
            liveRatingScores[filmId] = newAvg
            liveRatingCounts[filmId] = newCount
            current[idx] = oldFilm.copy(ratingAverage = newAvg, ratingsCount = newCount)
            _films.value = current
            recomputeCategoryCaches(current)
            saveFilmsToDisk(current)
            return Result.success(newAvg)
        }
        return Result.failure(Exception("Film not found"))
    }

    fun searchFilms(
        query: String,
        genre: String? = null,
        language: String? = null,
        durationFilter: String? = null,
        sortBy: String = "Trending",
        userAge: Int = 0
    ): List<Film> {
        var result = getEligibleApprovedFilms(userAge)

        if (query.isNotBlank()) {
            val q = query.trim().lowercase()
            result = result.filter {
                it.title.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.creatorName.lowercase().contains(q) ||
                it.genre.lowercase().contains(q) ||
                it.aiToolsUsed.any { tool -> tool.lowercase().contains(q) }
            }
        }

        if (!genre.isNullOrBlank() && !genre.equals("All", ignoreCase = true)) {
            result = result.filter { it.genre.equals(genre, ignoreCase = true) }
        }

        if (!language.isNullOrBlank() && !language.equals("All", ignoreCase = true)) {
            result = result.filter { it.language.equals(language, ignoreCase = true) }
        }

        if (!durationFilter.isNullOrBlank()) {
            result = when (durationFilter) {
                "< 5 min" -> result.filter { it.durationSeconds < 300 }
                "5–15 min" -> result.filter { it.durationSeconds in 300..900 }
                "15+ min" -> result.filter { it.durationSeconds > 900 }
                else -> result
            }
        }

        return when (sortBy) {
            "Newest" -> result.sortedByDescending { it.createdAt }
            "Top Rated" -> result.sortedWith(
                compareByDescending<Film> { it.ratingAverage }
                    .thenByDescending { it.ratingsCount }
                    .thenByDescending { it.viewsCount }
            )
            "Most Watched" -> result.sortedByDescending { it.viewsCount }
            "Most Liked" -> result.sortedByDescending { it.likesCount }
            else -> result.sortedWith(
                compareByDescending<Film> { it.viewsCount }
                    .thenByDescending { it.createdAt }
            )
        }
    }
}
