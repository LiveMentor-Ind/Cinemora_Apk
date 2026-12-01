package com.example.cineai.ads

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Resolved VAST 2.0/3.0/4.0 playable video ad with full impression,
 * quartile, skip, and click tracking beacons so programmatic ad networks
 * accurately credit revenue in-app without requiring Google Play Services.
 */
data class ResolvedPlayableAd(
    val id: String,
    val title: String,
    val mediaUrl: String,
    val targetUrl: String = "",
    val skipSeconds: Int = 5,
    val durationSeconds: Int = 15,
    val isVast: Boolean = false,
    val isMidRoll: Boolean = false,
    val impressions: List<String> = emptyList(),
    val trackingStart: List<String> = emptyList(),
    val trackingFirstQuartile: List<String> = emptyList(),
    val trackingMidpoint: List<String> = emptyList(),
    val trackingThirdQuartile: List<String> = emptyList(),
    val trackingComplete: List<String> = emptyList(),
    val trackingSkip: List<String> = emptyList(),
    val clickTrackings: List<String> = emptyList()
)

object VastAdResolver {

    private data class MediaCandidate(
        val url: String,
        val type: String,
        val bitrate: Int
    )

    private data class VastAccumulator(
        var title: String = "Sponsored Ad",
        var clickThrough: String = "",
        var skipSeconds: Int = 5,
        var durationSeconds: Int = 15,
        val impressions: MutableList<String> = mutableListOf(),
        val start: MutableList<String> = mutableListOf(),
        val firstQuartile: MutableList<String> = mutableListOf(),
        val midpoint: MutableList<String> = mutableListOf(),
        val thirdQuartile: MutableList<String> = mutableListOf(),
        val complete: MutableList<String> = mutableListOf(),
        val skip: MutableList<String> = mutableListOf(),
        val clickTrackings: MutableList<String> = mutableListOf(),
        val mediaFiles: MutableList<MediaCandidate> = mutableListOf(),
        var wrapperTagUri: String? = null
    )

    suspend fun resolveVastTag(vastUrl: String, isMidRoll: Boolean = false): ResolvedPlayableAd? =
        withContext(Dispatchers.IO) {
            val trimmed = vastUrl.trim()
            if (!trimmed.startsWith("https://")) return@withContext null
            val acc = VastAccumulator()
            val ok = fetchRecursive(trimmed, depth = 0, acc = acc)
            if (!ok || acc.mediaFiles.isEmpty()) return@withContext null

            val chosen = acc.mediaFiles
                .filter { m ->
                    m.url.startsWith("https://") &&
                        (m.type.contains("mp4") || m.type.contains("webm") || m.url.contains(".mp4", ignoreCase = true))
                }
                .minByOrNull { abs(800 - it.bitrate) }
                ?: return@withContext null

            ResolvedPlayableAd(
                id = "vast_${System.currentTimeMillis()}",
                title = acc.title.ifBlank { "Sponsored Ad" },
                mediaUrl = chosen.url,
                targetUrl = acc.clickThrough,
                skipSeconds = acc.skipSeconds.coerceIn(0, 30),
                durationSeconds = acc.durationSeconds.coerceAtLeast(5),
                isVast = true,
                isMidRoll = isMidRoll,
                impressions = acc.impressions.distinct(),
                trackingStart = acc.start.distinct(),
                trackingFirstQuartile = acc.firstQuartile.distinct(),
                trackingMidpoint = acc.midpoint.distinct(),
                trackingThirdQuartile = acc.thirdQuartile.distinct(),
                trackingComplete = acc.complete.distinct(),
                trackingSkip = acc.skip.distinct(),
                clickTrackings = acc.clickTrackings.distinct()
            )
        }

    private fun fetchRecursive(urlStr: String, depth: Int, acc: VastAccumulator): Boolean {
        if (depth > 3 || !urlStr.startsWith("https://")) return false
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 6000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/xml, text/xml, application/vast+xml, */*")
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) CinemoraPlayer/1.0")
            }
            if (conn.responseCode !in 200..299) return false
            val xmlBody = conn.inputStream.bufferedReader().use { it.readText() }
            if (xmlBody.length > 512 * 1024) return false

            acc.wrapperTagUri = null
            parseXml(xmlBody, acc)

            val nextWrapper = acc.wrapperTagUri?.trim()
            if (!nextWrapper.isNullOrBlank()) {
                fetchRecursive(nextWrapper, depth + 1, acc)
            } else {
                true
            }
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseXml(xmlText: String, acc: VastAccumulator) {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xmlText))

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "AdTitle" -> {
                        val txt = parser.nextText().trim()
                        if (txt.isNotEmpty() && acc.title == "Sponsored Ad") acc.title = txt
                    }
                    "Impression" -> {
                        val txt = parser.nextText().trim()
                        if (txt.startsWith("https://")) acc.impressions.add(txt)
                    }
                    "VASTAdTagURI" -> {
                        val txt = parser.nextText().trim()
                        if (txt.startsWith("https://")) acc.wrapperTagUri = txt
                    }
                    "Duration" -> {
                        val sec = parseVastTimeToSeconds(parser.nextText().trim())
                        if (sec > 0) acc.durationSeconds = sec
                    }
                    "Linear" -> {
                        val skipAttr = parser.getAttributeValue(null, "skipoffset")?.trim()
                        if (!skipAttr.isNullOrEmpty()) {
                            val sec = if (skipAttr.endsWith("%")) {
                                val pct = skipAttr.removeSuffix("%").toFloatOrNull() ?: 0f
                                ((pct / 100f) * acc.durationSeconds).roundToInt()
                            } else {
                                parseVastTimeToSeconds(skipAttr)
                            }
                            if (sec >= 0) acc.skipSeconds = sec.coerceIn(0, 30)
                        }
                    }
                    "Tracking" -> {
                        val ev = parser.getAttributeValue(null, "event")?.trim() ?: ""
                        val url = parser.nextText().trim()
                        if (url.startsWith("https://")) {
                            when (ev) {
                                "start" -> acc.start.add(url)
                                "firstQuartile" -> acc.firstQuartile.add(url)
                                "midpoint" -> acc.midpoint.add(url)
                                "thirdQuartile" -> acc.thirdQuartile.add(url)
                                "complete" -> acc.complete.add(url)
                                "skip" -> acc.skip.add(url)
                            }
                        }
                    }
                    "ClickThrough" -> {
                        val url = parser.nextText().trim()
                        if (url.startsWith("https://") && acc.clickThrough.isEmpty()) {
                            acc.clickThrough = url
                        }
                    }
                    "ClickTracking" -> {
                        val url = parser.nextText().trim()
                        if (url.startsWith("https://")) acc.clickTrackings.add(url)
                    }
                    "MediaFile" -> {
                        val type = parser.getAttributeValue(null, "type")?.lowercase()?.trim() ?: ""
                        val bitrate = parser.getAttributeValue(null, "bitrate")?.toIntOrNull() ?: 0
                        val url = parser.nextText().trim()
                        if (url.startsWith("https://")) {
                            acc.mediaFiles.add(MediaCandidate(url = url, type = type, bitrate = bitrate))
                        }
                    }
                }
            }
            eventType = parser.next()
        }
    }

    private fun parseVastTimeToSeconds(raw: String): Int {
        if (raw.isEmpty()) return 0
        raw.toFloatOrNull()?.let { return it.roundToInt() }
        val parts = raw.split(":").mapNotNull { it.toFloatOrNull() }
        return when (parts.size) {
            3 -> (parts[0] * 3600f + parts[1] * 60f + parts[2]).roundToInt()
            2 -> (parts[0] * 60f + parts[1]).roundToInt()
            else -> 0
        }
    }

    suspend fun fireBeacons(urls: List<String>) {
        if (urls.isEmpty()) return
        withContext(Dispatchers.IO) {
            for (urlStr in urls.distinct()) {
                if (!urlStr.startsWith("https://")) continue
                var conn: HttpURLConnection? = null
                try {
                    conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 4000
                        readTimeout = 4000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) CinemoraPlayer/1.0")
                    }
                    conn.responseCode
                    conn.inputStream?.close()
                } catch (_: Exception) {
                } finally {
                    conn?.disconnect()
                }
            }
        }
    }
}
