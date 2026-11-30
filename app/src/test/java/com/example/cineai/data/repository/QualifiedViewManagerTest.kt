package com.example.cineai.data.repository

import com.example.cineai.data.model.Film
import com.example.cineai.data.model.FilmStatus
import com.example.cineai.data.model.UserProfile
import com.example.cineai.data.model.UserRole
import com.example.cineai.data.model.VideoSourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class QualifiedViewManagerTest {

    private lateinit var filmRepository: FilmRepository
    private lateinit var interactionRepository: InteractionRepository
    private lateinit var qualifiedViewManager: QualifiedViewManager

    private val testCreator = UserProfile(
        uid = "creator_user_123",
        displayName = "Director AI",
        email = "director@cineai.com",
        role = UserRole.CREATOR
    )

    private val testViewer = UserProfile(
        uid = "viewer_user_456",
        displayName = "Cinema Fan",
        email = "viewer@cineai.com",
        role = UserRole.VIEWER
    )

    private val testFilm = Film(
        id = "film_test_001",
        title = "Neural Odyssey",
        description = "A speculative journey through artificial minds.",
        videoUrl = "https://example.com/stream.mp4",
        videoSourceType = VideoSourceType.EXTERNAL,
        creatorId = "creator_user_123",
        creatorName = "Director AI",
        durationSeconds = 120,
        genre = "Sci-Fi",
        viewsCount = 10,
        status = FilmStatus.APPROVED
    )

    @Before
    fun setup() {
        filmRepository = FilmRepository(firestore = null)
        interactionRepository = InteractionRepository(firestore = null, filmRepository = filmRepository)
        qualifiedViewManager = QualifiedViewManager(
            firestore = null,
            filmRepository = filmRepository,
            interactionRepository = interactionRepository
        )
    }

    @Test
    fun recordViewingEvent_creatorWatchesOwnFilm_counted() {
        // Creator watches their own film for 60 seconds (duration is 120s, 50% >= 25% threshold)
        val accepted = qualifiedViewManager.recordViewingEvent(
            film = testFilm,
            user = testCreator,
            elapsedWatchSeconds = 60,
            totalDurationSeconds = 120
        )
        assertTrue("Creator views meeting 25% runtime are counted", accepted)
    }

    @Test
    fun recordViewingEvent_immediateClickPlay_accepted() {
        val accepted = qualifiedViewManager.recordViewingEvent(
            film = testFilm.copy(id = "film_immediate"),
            user = testViewer,
            elapsedWatchSeconds = 1,
            totalDurationSeconds = 120
        )
        assertTrue("Immediate click / watch session is accepted", accepted)
    }

    @Test
    fun recordViewingEvent_meetsThreshold_accepted() {
        // Watched 35 seconds of a 120s film (meets default 30s threshold)
        val accepted = qualifiedViewManager.recordViewingEvent(
            film = testFilm,
            user = testViewer,
            elapsedWatchSeconds = 35,
            totalDurationSeconds = 120
        )
        assertTrue("Watch sessions meeting duration threshold must be accepted", accepted)
    }

    @Test
    fun recordViewingEvent_lifetimeUniqueView_repeatViewsRejected() {
        // First view meets threshold: must pass
        val firstView = qualifiedViewManager.recordViewingEvent(
            film = testFilm,
            user = testViewer,
            elapsedWatchSeconds = 40,
            totalDurationSeconds = 120
        )
        assertTrue("First qualified view must pass", firstView)

        // Repeat view by the same user on the same film: must be rejected
        val repeatView1 = qualifiedViewManager.recordViewingEvent(
            film = testFilm,
            user = testViewer,
            elapsedWatchSeconds = 40,
            totalDurationSeconds = 120
        )
        assertFalse("Second view by same user must be rejected under lifetime unique policy", repeatView1)

        // 1000th repeat view simulated: still rejected
        val repeatViewN = qualifiedViewManager.recordViewingEvent(
            film = testFilm,
            user = testViewer,
            elapsedWatchSeconds = 80,
            totalDurationSeconds = 120
        )
        assertFalse("Repeat views even with full watch must be rejected for same user", repeatViewN)

        // Different user watching the same film: must be accepted!
        val differentUser = UserProfile(uid = "other_viewer_999", displayName = "New Viewer", email = "new@cineai.com")
        val otherUserView = qualifiedViewManager.recordViewingEvent(
            film = testFilm,
            user = differentUser,
            elapsedWatchSeconds = 40,
            totalDurationSeconds = 120
        )
        assertTrue("A different user watching the same film must be accepted", otherUserView)

        // Same user watching a different film: must be accepted!
        val differentFilm = testFilm.copy(id = "film_different_002")
        val newFilmView = qualifiedViewManager.recordViewingEvent(
            film = differentFilm,
            user = testViewer,
            elapsedWatchSeconds = 40,
            totalDurationSeconds = 120
        )
        assertTrue("Same user watching a different film must be accepted", newFilmView)
    }

    @Test
    fun recordViewingEvent_shortFilmPercentThreshold_accepted() {
        // Very short film: 20 seconds total. Watched 12 seconds (60% >= 25% threshold)
        val shortFilm = testFilm.copy(id = "film_short_002", durationSeconds = 20)
        val accepted = qualifiedViewManager.recordViewingEvent(
            film = shortFilm,
            user = testViewer,
            elapsedWatchSeconds = 12,
            totalDurationSeconds = 20
        )
        assertTrue("Short films meeting percentage threshold must be accepted", accepted)
    }

    @Test
    fun recordViewingEvent_24HourCooldownBetweenPlays() {
        val firstPlay = qualifiedViewManager.recordViewingEvent(
            film = testFilm.copy(id = "film_cooldown_test"),
            user = testViewer,
            elapsedWatchSeconds = 1,
            totalDurationSeconds = 120
        )
        assertTrue("First play passes immediately", firstPlay)

        val immediateRepeat = qualifiedViewManager.recordViewingEvent(
            film = testFilm.copy(id = "film_cooldown_test"),
            user = testViewer,
            elapsedWatchSeconds = 1,
            totalDurationSeconds = 120
        )
        assertFalse("Immediate repeat within 24h is ignored", immediateRepeat)
    }
}
