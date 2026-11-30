package com.example.cineai.util

import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class AntiAbuseGuardTest {

    @Before
    fun setup() {
        AntiAbuseGuard.reset()
        AntiAbuseGuard.isEnabled = true
    }

    @After
    fun tearDown() {
        AntiAbuseGuard.reset()
        AntiAbuseGuard.isEnabled = true
    }

    @Test
    fun canToggleLike_blocksRapidBursts() {
        val user = "user_1"
        val film = "film_1"

        assertTrue("First like should be allowed", AntiAbuseGuard.canToggleLike(user, film))
        assertFalse("Immediate burst like should be blocked", AntiAbuseGuard.canToggleLike(user, film))
    }

    @Test
    fun canSubmitRating_blocksRapidBursts() {
        val user = "user_1"
        val film = "film_1"

        assertTrue("First rating should be allowed", AntiAbuseGuard.canSubmitRating(user, film))
        assertFalse("Immediate burst rating should be blocked", AntiAbuseGuard.canSubmitRating(user, film))
    }

    @Test
    fun canAddComment_blocksSpamming() {
        val user = "user_1"

        assertTrue("First comment should be allowed", AntiAbuseGuard.canAddComment(user))
        assertFalse("Immediate consecutive comment should be blocked", AntiAbuseGuard.canAddComment(user))
    }

    @Test
    fun isEnabledFalse_bypassesAllChecks() {
        AntiAbuseGuard.isEnabled = false
        val user = "user_test"
        val film = "film_test"

        assertTrue(AntiAbuseGuard.canToggleLike(user, film))
        assertTrue(AntiAbuseGuard.canToggleLike(user, film))
        assertTrue(AntiAbuseGuard.canSubmitRating(user, film))
        assertTrue(AntiAbuseGuard.canSubmitRating(user, film))
        assertTrue(AntiAbuseGuard.canAddComment(user))
        assertTrue(AntiAbuseGuard.canAddComment(user))
    }

    @Test
    fun canPostAfter24Hours_enforcesWaitingPeriodForNewAccounts() {
        val now = System.currentTimeMillis()
        val brandNewAccountTime = now - (2 * 60 * 60 * 1000L) // 2 hours old
        val maturedAccountTime = now - (25 * 60 * 60 * 1000L) // 25 hours old

        assertFalse("Account younger than 24h should be blocked from posting", AntiAbuseGuard.canPostAfter24Hours(brandNewAccountTime, isAdmin = false))
        assertTrue("Account older than 24h should be allowed to post", AntiAbuseGuard.canPostAfter24Hours(maturedAccountTime, isAdmin = false))
        assertTrue("Admin account is exempt from 24h waiting period", AntiAbuseGuard.canPostAfter24Hours(brandNewAccountTime, isAdmin = true))
    }
}
