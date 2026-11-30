package com.example.cineai.util

import java.util.Locale

object NumberFormatUtils {
    /**
     * Formats counts into compact human-readable strings:
     * - < 1,000: "950"
     * - 1,000 -> "1K", 5,000 -> "5K", 12,400 -> "12.4K"
     * - 1,000,000 -> "1M", 2,500,000 -> "2.5M"
     */
    fun formatCompactCount(count: Long): String {
        return when {
            count >= 1_000_000_000L -> {
                val b = count / 1_000_000_000.0
                String.format(Locale.US, "%.1fB", b).replace(".0B", "B")
            }
            count >= 1_000_000L -> {
                val m = count / 1_000_000.0
                String.format(Locale.US, "%.1fM", m).replace(".0M", "M")
            }
            count >= 1_000L -> {
                val k = count / 1_000.0
                String.format(Locale.US, "%.1fK", k).replace(".0K", "K")
            }
            count < 0L -> "0"
            else -> count.toString()
        }
    }
}
