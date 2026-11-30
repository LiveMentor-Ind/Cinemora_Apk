package com.example.cineai.data.repository

import com.example.cineai.data.model.Film
import com.example.cineai.data.model.UserProfile
import com.example.cineai.data.model.UserRole
import com.example.cineai.data.model.VideoSourceType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class InteractionRepositoryTest {

    private lateinit var filmRepository: FilmRepository
    private lateinit var interactionRepository: InteractionRepository

    private val testUser = UserProfile(
        uid = "user_test_001",
        displayName = "Cinema Lover",
        email = "viewer@example.com",
        role = UserRole.VIEWER,
        createdAt = System.currentTimeMillis() - (48 * 3600 * 1000L) // 48 hours old (past 24h cooldown)
    )

    @Before
    fun setup() {
        com.example.cineai.util.AntiAbuseGuard.reset()
        com.example.cineai.util.AntiAbuseGuard.isEnabled = false
        filmRepository = FilmRepository(firestore = null)
        interactionRepository = InteractionRepository(firestore = null, filmRepository = filmRepository)
    }

    @org.junit.After
    fun tearDown() {
        com.example.cineai.util.AntiAbuseGuard.reset()
        com.example.cineai.util.AntiAbuseGuard.isEnabled = true
    }

    @Test
    fun initialInteractions_areEmpty_withoutMockSeedData() {
        // Confirms all demo comments, reports, and notifications are purged from initial state
        assertTrue("Comments must start empty", interactionRepository.comments.value.isEmpty())
        assertTrue("Liked films must start empty", interactionRepository.likedFilmIds.value.isEmpty())
        assertTrue("Followed creators must start empty", interactionRepository.followedCreatorIds.value.isEmpty())
        assertTrue("Reports must start empty", interactionRepository.reports.value.isEmpty())
        assertTrue("Notifications must start empty", interactionRepository.notifications.value.isEmpty())
    }

    @Test
    fun toggleLike_addsAndRemovesFilmId() {
        val filmId = "film_101"
        assertFalse(interactionRepository.isFilmLiked(filmId))

        // First toggle: like
        val liked = interactionRepository.toggleLike(filmId, testUser.uid)
        assertTrue(liked)
        assertTrue(interactionRepository.isFilmLiked(filmId))

        // Second toggle: unlike
        val unliked = interactionRepository.toggleLike(filmId, testUser.uid)
        assertFalse(unliked)
        assertFalse(interactionRepository.isFilmLiked(filmId))
    }

    @Test
    fun toggleFollow_addsAndRemovesCreatorId() {
        val creatorId = "creator_888"
        assertFalse(interactionRepository.isFollowingCreator(creatorId))

        // First toggle: follow
        val following = interactionRepository.toggleFollow(creatorId, testUser)
        assertTrue(following)
        assertTrue(interactionRepository.isFollowingCreator(creatorId))

        // Second toggle: unfollow
        val unfollowed = interactionRepository.toggleFollow(creatorId, testUser)
        assertFalse(unfollowed)
        assertFalse(interactionRepository.isFollowingCreator(creatorId))
    }

    @Test
    fun addComment_addsToCommentsState() = runBlocking {
        val res = interactionRepository.addComment("film_202", "Mind-bending visual narrative!", testUser)
        assertTrue(res.isSuccess)

        val comments = interactionRepository.getCommentsForFilm("film_202")
        assertEquals(1, comments.size)
        assertEquals("Mind-bending visual narrative!", comments[0].content)
        assertEquals(testUser.displayName, comments[0].userName)
    }

    @Test
    fun recordWatchHistory_recordsAndDeduplicates() {
        interactionRepository.recordWatchHistory(testUser.uid, "film_history_1")
        assertEquals(listOf("film_history_1"), interactionRepository.watchHistoryFilmIds.value)

        // Adding second film puts it at front
        interactionRepository.recordWatchHistory(testUser.uid, "film_history_2")
        assertEquals(listOf("film_history_2", "film_history_1"), interactionRepository.watchHistoryFilmIds.value)

        // Re-watching first film moves it to the top
        interactionRepository.recordWatchHistory(testUser.uid, "film_history_1")
        assertEquals(listOf("film_history_1", "film_history_2"), interactionRepository.watchHistoryFilmIds.value)
    }

    @Test
    fun submitRating_storesUserRatingAndReturnsScore() = runBlocking {
        val film = Film(
            id = "film_303",
            title = "Cinemora Genesis",
            description = "Test Film",
            videoUrl = "https://example.com/stream.mp4",
            videoSourceType = VideoSourceType.EXTERNAL,
            creatorId = testUser.uid,
            creatorName = testUser.displayName
        )
        filmRepository.adminUploadFilm(film)

        val score = interactionRepository.submitRating("film_303", testUser.uid, 5)
        assertTrue(score.isSuccess)
        assertEquals(5, interactionRepository.getUserRating("film_303"))
    }

    @Test
    fun addComment_allowedImmediatelyForNewUsers() = runBlocking {
        val brandNewUser = UserProfile(
            uid = "brand_new_user",
            displayName = "Newbie",
            email = "new@example.com",
            role = UserRole.VIEWER,
            createdAt = System.currentTimeMillis() // 0 hours old
        )
        val res = interactionRepository.addComment("film_202", "Great movie!", brandNewUser)
        assertTrue("Comment should succeed for new users", res.isSuccess)
    }

    @Test
    fun submitRating_allowedImmediatelyForNewUsers() = runBlocking {
        val film = Film(
            id = "film_202",
            title = "Cinemora Genesis",
            description = "Test Film",
            videoUrl = "https://example.com/stream.mp4",
            videoSourceType = VideoSourceType.EXTERNAL,
            creatorId = testUser.uid,
            creatorName = testUser.displayName
        )
        filmRepository.adminUploadFilm(film)

        val brandNewUser = UserProfile(
            uid = "brand_new_user",
            displayName = "Newbie",
            email = "new@example.com",
            role = UserRole.VIEWER,
            createdAt = System.currentTimeMillis() // 0 hours old
        )
        val res = interactionRepository.submitRating("film_202", brandNewUser.uid, 5, brandNewUser)
        assertTrue("Rating should succeed for new users", res.isSuccess)
    }

    @Test
    fun multiUserRatings_computesAccurateWorldwideAverage_andUpdatingRatingPreservesCount() = runBlocking {
        val film = Film(
            id = "film_multi_rating",
            title = "Global Cinema",
            description = "Worldwide Audience Film",
            videoUrl = "https://example.com/stream.mp4",
            videoSourceType = VideoSourceType.EXTERNAL,
            creatorId = testUser.uid,
            creatorName = testUser.displayName,
            ratingAverage = 0.0,
            ratingsCount = 0
        )
        filmRepository.adminUploadFilm(film)

        // User 1 rates 5
        interactionRepository.submitRating("film_multi_rating", "user_1", 5)
        assertEquals(5.0, interactionRepository.getFilmRatingScore("film_multi_rating"), 0.01)
        assertEquals(1, interactionRepository.getFilmRatingsCount("film_multi_rating"))

        // User 2 rates 3
        interactionRepository.submitRating("film_multi_rating", "user_2", 3)
        assertEquals(4.0, interactionRepository.getFilmRatingScore("film_multi_rating"), 0.01)
        assertEquals(2, interactionRepository.getFilmRatingsCount("film_multi_rating"))

        // User 3 rates 4 -> Average (5 + 3 + 4) / 3 = 4.0
        interactionRepository.submitRating("film_multi_rating", "user_3", 4)
        assertEquals(4.0, interactionRepository.getFilmRatingScore("film_multi_rating"), 0.01)
        assertEquals(3, interactionRepository.getFilmRatingsCount("film_multi_rating"))

        // User 3 changes rating from 4 to 1 -> Average (5 + 3 + 1) / 3 = 3.0, Count must stay 3!
        interactionRepository.submitRating("film_multi_rating", "user_3", 1)
        assertEquals(3.0, interactionRepository.getFilmRatingScore("film_multi_rating"), 0.01)
        assertEquals(3, interactionRepository.getFilmRatingsCount("film_multi_rating"))
    }

    @Test
    fun resolveReport_marksResolvedAndDisappearsFromPending() = runBlocking {
        val report = com.example.cineai.data.model.Report(
            id = "rep_test_01",
            targetType = com.example.cineai.data.model.ReportTargetType.FILM,
            targetId = "film_202",
            targetTitle = "Cinemora Genesis",
            reporterId = "user_99",
            reason = "Inappropriate content",
            details = "Detailed issue",
            status = com.example.cineai.data.model.ReportStatus.PENDING,
            createdAt = System.currentTimeMillis()
        )
        interactionRepository.submitReport(report)
        assertEquals(1, interactionRepository.reports.value.size)
        assertEquals(com.example.cineai.data.model.ReportStatus.PENDING, interactionRepository.reports.value[0].status)

        // Resolve report
        val resolveRes = interactionRepository.resolveReport("rep_test_01", com.example.cineai.data.model.ReportStatus.RESOLVED)
        assertTrue(resolveRes.isSuccess)
        assertEquals(com.example.cineai.data.model.ReportStatus.RESOLVED, interactionRepository.reports.value[0].status)

        val pending = interactionRepository.reports.value.filter { it.status == com.example.cineai.data.model.ReportStatus.PENDING }
        assertTrue("Resolved report must disappear from pending reports", pending.isEmpty())
    }
}
