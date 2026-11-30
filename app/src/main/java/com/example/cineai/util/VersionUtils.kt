package com.example.cineai.util

object VersionUtils {

    /**
     * Compares the target broadcast version against the current app version.
     * Returns true ONLY if targetVersion is strictly newer than currentVersion.
     *
     * Examples:
     * - current: "1.1", target: "1.2" -> true (update needed)
     * - current: "1.1", target: "v1.1" -> false (already on this version)
     * - current: "1.2", target: "1.1" -> false (already updated past this version)
     * - current: "1.1", target: "1.1.0" -> false (equivalent)
     */
    fun isUpdateNeeded(currentVersion: String, targetVersion: String): Boolean {
        if (targetVersion.isBlank()) return false
        val cleanCurrent = currentVersion.trim().removePrefix("v").removePrefix("V").trim()
        val cleanTarget = targetVersion.trim().removePrefix("v").removePrefix("V").trim()

        if (cleanCurrent.equals(cleanTarget, ignoreCase = true)) return false

        val currentParts = cleanCurrent.split(".").mapNotNull { segment ->
            segment.takeWhile { it.isDigit() }.toIntOrNull()
        }
        val targetParts = cleanTarget.split(".").mapNotNull { segment ->
            segment.takeWhile { it.isDigit() }.toIntOrNull()
        }

        if (currentParts.isEmpty() && targetParts.isEmpty()) return false

        val maxLen = maxOf(currentParts.size, targetParts.size)
        for (i in 0 until maxLen) {
            val curr = currentParts.getOrElse(i) { 0 }
            val tgt = targetParts.getOrElse(i) { 0 }
            if (tgt > curr) return true
            if (tgt < curr) return false
        }
        return false
    }
}
