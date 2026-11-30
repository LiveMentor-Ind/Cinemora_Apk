package com.example.cineai.player

import com.example.cineai.data.model.VideoSourceType

object VideoResolver {

    /**
     * Resolves raw film video URLs into playable media streams.
     * Supports Google Drive, Firebase Storage, HLS, MP4, and external CDNs.
     */
    fun resolvePlaybackUrl(rawUrl: String, sourceType: VideoSourceType): String {
        if (rawUrl.isBlank()) return ""

        return when (sourceType) {
            VideoSourceType.GOOGLE_DRIVE -> extractGoogleDriveDirectStream(rawUrl)
            VideoSourceType.FIREBASE -> rawUrl // Handled directly via https download URL
            VideoSourceType.EXTERNAL -> extractGoogleDriveDirectStream(rawUrl) // Fallback check if user entered GDrive as external
            VideoSourceType.FUTURE_PROVIDER -> rawUrl
        }
    }

    /**
     * Converts any Google Drive sharing link to a direct media stream endpoint.
     * Handles /file/d/{id}, /open?id={id}, /uc?id={id}, /preview, docs.google.com, etc.
     */
    fun extractGoogleDriveDirectStream(url: String): String {
        val trimmed = url.trim()
        val fileId = extractGoogleDriveFileId(trimmed)
        return if (fileId != null && fileId.isNotBlank()) {
            "https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=t"
        } else {
            trimmed
        }
    }

    /**
     * Converts any Google Drive link to the official Google Drive Preview Embed player.
     * This bypasses virus scan warnings and file-size download limits, playing all videos smoothly.
     */
    fun getGoogleDrivePreviewUrl(url: String): String {
        val fileId = extractGoogleDriveFileId(url)
        return if (fileId != null && fileId.isNotBlank()) {
            "https://drive.google.com/file/d/$fileId/preview"
        } else {
            url.trim()
        }
    }

    /**
     * Extracts raw Google Drive file ID from various link formats.
     */
    fun extractGoogleDriveFileId(url: String): String? {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return null

        // Isolated ID format (25-50 characters)
        if (trimmed.matches("""^[a-zA-Z0-9_-]{25,50}$""".toRegex())) {
            return trimmed
        }

        if (!trimmed.contains("google.com", ignoreCase = true) && !trimmed.contains("drive.", ignoreCase = true)) {
            return null
        }

        // Format 1: .../file/d/{id}... or .../d/{id}...
        if (trimmed.contains("/file/d/")) {
            val after = trimmed.substringAfter("/file/d/")
            val id = after.substringBefore("/").substringBefore("?").substringBefore("&").substringBefore("#")
            if (id.isNotBlank()) return id
        } else if (trimmed.contains("/d/")) {
            val after = trimmed.substringAfter("/d/")
            val id = after.substringBefore("/").substringBefore("?").substringBefore("&").substringBefore("#")
            if (id.isNotBlank()) return id
        }

        // Format 2: ...?id={id}... or ...&id={id}... or docid={id}
        if (trimmed.contains("id=")) {
            val after = trimmed.substringAfter("id=")
            val id = after.substringBefore("&").substringBefore("?").substringBefore("#")
            if (id.isNotBlank() && id.matches("""^[a-zA-Z0-9_-]{20,60}$""".toRegex())) {
                return id
            }
        }
        val idRegex = """.*[?&](?:id|docid)=([a-zA-Z0-9_-]+).*""".toRegex()
        val idMatch = idRegex.matchEntire(trimmed)
        if (idMatch != null) {
            return idMatch.groupValues[1]
        }

        return null
    }

    fun isGoogleDriveUrl(url: String): Boolean {
        return extractGoogleDriveFileId(url) != null
    }

    /**
     * Resolves raw image/poster URLs into direct loadable CDN endpoints.
     * If the URL is a Google Drive sharing link, it resolves it to a high-resolution CDN thumbnail endpoint.
     * Otherwise returns the original URL.
     */
    fun resolveImageUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        val fileId = extractGoogleDriveFileId(trimmed)
        return if (fileId != null && fileId.isNotBlank()) {
            "https://drive.google.com/thumbnail?id=$fileId&sz=w1200"
        } else {
            trimmed
        }
    }
}
