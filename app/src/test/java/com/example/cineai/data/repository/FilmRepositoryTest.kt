package com.example.cineai.data.repository

import com.example.cineai.data.model.Film
import com.example.cineai.data.model.FilmStatus
import com.example.cineai.data.model.VideoSourceType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FilmRepositoryTest {

    private lateinit var filmRepository: FilmRepository

    @Before
    fun setup() {
        // Instantiate without live firestore for unit testing
        filmRepository = FilmRepository(firestore = null)
    }

    @Test
    fun initialFilmCatalog_isEmpty_withoutMockSeedData() {
        // Confirms that all demo seed data has been purged from initial repository state
        val films = filmRepository.films.value
        assertTrue("Films catalog must start empty until synced from Firestore or submitted", films.isEmpty())
    }

    @Test
    fun submitFilm_createsPendingFilm() = runBlocking {
        val newFilm = Film(
            title = "Synthetic Dawn",
            description = "A synthetic exploration.",
            videoUrl = "https://example.com/video.mp4",
            videoSourceType = VideoSourceType.EXTERNAL,
            creatorId = "creator_999",
            creatorName = "Jane Director",
            durationSeconds = 180,
            genre = "Sci-Fi"
        )

        val result = filmRepository.submitFilm(newFilm)
        assertTrue(result.isSuccess)

        val submitted = result.getOrNull()
        assertNotNull(submitted)
        assertEquals(FilmStatus.PENDING, submitted?.status)
        assertTrue(submitted!!.id.startsWith("film_"))
        assertEquals(1, filmRepository.films.value.size)
    }

    @Test
    fun approveFilm_transitionsStatusToApproved() = runBlocking {
        val newFilm = Film(
            id = "film_to_approve",
            title = "Cyber Odyssey",
            description = "Cyberpunk AI tale.",
            videoUrl = "https://example.com/stream.mp4",
            videoSourceType = VideoSourceType.EXTERNAL,
            creatorId = "creator_123",
            creatorName = "Neo",
            status = FilmStatus.PENDING
        )
        filmRepository.submitFilm(newFilm)

        val approveResult = filmRepository.approveFilm("film_to_approve")
        assertTrue(approveResult.isSuccess)

        val approved = filmRepository.getFilmById("film_to_approve")
        assertNotNull(approved)
        assertEquals(FilmStatus.APPROVED, approved?.status)
        assertNotNull(approved?.publishedAt)
    }

    @Test
    fun rejectFilm_transitionsStatusToRejectedWithReason() = runBlocking {
        val newFilm = Film(
            id = "film_to_reject",
            title = "Unverified Footage",
            description = "Questionable source.",
            videoUrl = "https://example.com/stream.mp4",
            videoSourceType = VideoSourceType.EXTERNAL,
            creatorId = "creator_456",
            creatorName = "Anonymous",
            status = FilmStatus.PENDING
        )
        filmRepository.submitFilm(newFilm)

        val rejectResult = filmRepository.rejectFilm("film_to_reject", "Missing AI model disclosure")
        assertTrue(rejectResult.isSuccess)

        val rejected = filmRepository.getFilmById("film_to_reject")
        assertNotNull(rejected)
        assertEquals(FilmStatus.REJECTED, rejected?.status)
        assertEquals("Missing AI model disclosure", rejected?.rejectionReason)
    }

    @Test
    fun submitRating_updatesAverageAndRatingsCount() = runBlocking {
        val film = Film(
            id = "film_rated",
            title = "Aetherium",
            description = "AI Masterpiece",
            videoUrl = "https://example.com/stream.mp4",
            videoSourceType = VideoSourceType.EXTERNAL,
            creatorId = "creator_1",
            creatorName = "Auteur",
            status = FilmStatus.APPROVED,
            ratingAverage = 0.0,
            ratingsCount = 0
        )
        filmRepository.adminUploadFilm(film)

        val res1 = filmRepository.submitRating("film_rated", "user_1", 5)
        assertTrue(res1.isSuccess)
        val updated1 = filmRepository.getFilmById("film_rated")
        assertNotNull(updated1)
        assertEquals(1, updated1?.ratingsCount)
        assertEquals(5.0, updated1?.ratingAverage ?: 0.0, 0.01)

        val res2 = filmRepository.submitRating("film_rated", "user_2", 3)
        assertTrue(res2.isSuccess)
        val updated2 = filmRepository.getFilmById("film_rated")
        assertNotNull(updated2)
        assertEquals(2, updated2?.ratingsCount)
        assertEquals(4.0, updated2?.ratingAverage ?: 0.0, 0.01)
    }

    @Test
    fun getTopRatedFilms_ordersCorrectly() = runBlocking {
        val filmA = Film(id = "film_a", title = "Film A", ratingAverage = 4.8, ratingsCount = 10, status = FilmStatus.APPROVED)
        val filmB = Film(id = "film_b", title = "Film B", ratingAverage = 4.9, ratingsCount = 5, status = FilmStatus.APPROVED)
        val filmC = Film(id = "film_c", title = "Film C", ratingAverage = 4.2, ratingsCount = 20, status = FilmStatus.APPROVED)
        val filmPending = Film(id = "film_p", title = "Film P", ratingAverage = 5.0, ratingsCount = 50, status = FilmStatus.PENDING)

        filmRepository.adminUploadFilm(filmA)
        filmRepository.adminUploadFilm(filmB)
        filmRepository.adminUploadFilm(filmC)
        filmRepository.submitFilm(filmPending)

        val topRated = filmRepository.getTopRatedFilms()
        assertEquals(3, topRated.size)
        assertEquals("film_b", topRated[0].id)
        assertEquals("film_a", topRated[1].id)
        assertEquals("film_c", topRated[2].id)
    }

    @Test
    fun submitRating_multipleClicksBySameUser_doesNotIncreaseRatingCount() = runBlocking {
        val film = Film(
            id = "film_rating_test",
            title = "Test Film",
            status = FilmStatus.APPROVED,
            ratingAverage = 0.0,
            ratingsCount = 0
        )
        filmRepository.adminUploadFilm(film)

        // First click: User 1 rates 5 stars
        val res1 = filmRepository.submitRating("film_rating_test", "user_1", 5)
        assertTrue(res1.isSuccess)
        val filmAfterFirst = filmRepository.getFilmById("film_rating_test")!!
        assertEquals(1, filmAfterFirst.ratingsCount)
        assertEquals(5.0, filmAfterFirst.ratingAverage, 0.01)

        // Second click: Same User 1 updates to 3 stars
        val res2 = filmRepository.submitRating("film_rating_test", "user_1", 3)
        assertTrue(res2.isSuccess)
        val filmAfterSecond = filmRepository.getFilmById("film_rating_test")!!
        // Count must remain 1!
        assertEquals(1, filmAfterSecond.ratingsCount)
        assertEquals(3.0, filmAfterSecond.ratingAverage, 0.01)

        // Third click: User 2 rates 5 stars
        val res3 = filmRepository.submitRating("film_rating_test", "user_2", 5)
        assertTrue(res3.isSuccess)
        val filmAfterUser2 = filmRepository.getFilmById("film_rating_test")!!
        // Count becomes 2!
        assertEquals(2, filmAfterUser2.ratingsCount)
        assertEquals(4.0, filmAfterUser2.ratingAverage, 0.01)
    }
}
