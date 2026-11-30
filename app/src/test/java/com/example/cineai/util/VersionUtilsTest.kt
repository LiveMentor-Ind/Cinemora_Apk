package com.example.cineai.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionUtilsTest {

    @Test
    fun isUpdateNeeded_newerTargetVersion_returnsTrue() {
        assertTrue(VersionUtils.isUpdateNeeded("1.1", "1.2"))
        assertTrue(VersionUtils.isUpdateNeeded("1.1", "v1.2.0"))
        assertTrue(VersionUtils.isUpdateNeeded("1.1.0", "1.1.1"))
        assertTrue(VersionUtils.isUpdateNeeded("v1.0", "v2.0"))
    }

    @Test
    fun isUpdateNeeded_sameOrOlderTargetVersion_returnsFalse() {
        // Same version with/without "v" prefix
        assertFalse(VersionUtils.isUpdateNeeded("1.1", "1.1"))
        assertFalse(VersionUtils.isUpdateNeeded("1.1", "v1.1"))
        assertFalse(VersionUtils.isUpdateNeeded("v1.1", "1.1"))
        assertFalse(VersionUtils.isUpdateNeeded("1.1", "1.1.0"))
        assertFalse(VersionUtils.isUpdateNeeded("1.1.0", "1.1"))

        // Already on a newer version (e.g. after updating)
        assertFalse(VersionUtils.isUpdateNeeded("1.2", "1.1"))
        assertFalse(VersionUtils.isUpdateNeeded("v2.0", "1.1.0"))

        // Blank or empty
        assertFalse(VersionUtils.isUpdateNeeded("1.1", ""))
        assertFalse(VersionUtils.isUpdateNeeded("1.1", "   "))
    }
}
