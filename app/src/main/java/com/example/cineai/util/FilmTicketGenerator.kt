package com.example.cineai.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.cineai.R
import com.example.cineai.data.model.Film
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object FilmTicketGenerator {

    suspend fun generateAndShareTicket(
        context: Context,
        film: Film
    ) = withContext(Dispatchers.IO) {
        val width = 1080
        val height = 1620
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Cinematic Midnight Background Gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                intArrayOf(0xFF0D0D18.toInt(), 0xFF131326.toInt(), 0xFF08080E.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // 2. Ticket Outer Border (Cinema Gold)
        val margin = 40f
        val ticketRect = RectF(margin, margin, width - margin, height - margin)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = 0x66D4AF37.toInt()
        }
        canvas.drawRoundRect(ticketRect, 32f, 32f, borderPaint)

        // 3. Ticket Notches (Semicircular cutouts)
        val notchY = 480f
        val notchRadius = 36f
        val notchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF08080C.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawCircle(margin, notchY, notchRadius, notchPaint)
        canvas.drawCircle(width - margin, notchY, notchRadius, notchPaint)

        // Dashed Perforation Line across the notches
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x44D4AF37.toInt()
            strokeWidth = 3f
            pathEffect = DashPathEffect(floatArrayOf(16f, 16f), 0f)
            style = Paint.Style.STROKE
        }
        canvas.drawLine(margin + notchRadius, notchY, width - margin - notchRadius, notchY, dashPaint)

        // 4. Header: Official Cinemora Logo & Title
        try {
            val logoBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.cinemora_logo)
            if (logoBitmap != null) {
                val logoSize = 96f
                val logoRect = RectF(width / 2f - logoSize / 2f, 65f, width / 2f + logoSize / 2f, 65f + logoSize)
                canvas.drawBitmap(logoBitmap, null, logoRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            }
        } catch (_: Exception) {}

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE6C657.toInt()
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.22f
        }
        canvas.drawText("CINEMORA", width / 2f, 200f, headerPaint)

        val ticketSubtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.16f
        }
        canvas.drawText("OFFICIAL FILM PREMIERE TICKET", width / 2f, 238f, ticketSubtitlePaint)

        // Production type badge pill in top stub
        val badgeText = film.productionBadge.uppercase()
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (film.isAiGenerated) 0xFFE6C657.toInt() else 0xFF00E5FF.toInt()
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.12f
        }
        val badgeW = badgeTextPaint.measureText(badgeText) + 36f
        val badgeRect = RectF(width / 2f - badgeW / 2f, 275f, width / 2f + badgeW / 2f, 320f)
        val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (film.isAiGenerated) 0x22E6C657.toInt() else 0x2200E5FF.toInt()
            style = Paint.Style.FILL
        }
        val badgeBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (film.isAiGenerated) 0x66E6C657.toInt() else 0x6600E5FF.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(badgeRect, 22f, 22f, badgeBgPaint)
        canvas.drawRoundRect(badgeRect, 22f, 22f, badgeBorderPaint)
        canvas.drawText(badgeText, width / 2f, 305f, badgeTextPaint)

        val premiereAdmitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFD4AF37.toInt()
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.15f
        }
        canvas.drawText("\u2726 ADMIT ONE \u2022 UNLIMITED STREAMING ACCESS \u2726", width / 2f, 385f, premiereAdmitPaint)

        // 5. Film Poster Visual (Main Ticket Body)
        val posterTop = 525f
        val posterW = 380f
        val posterH = 500f
        val posterRect = RectF(width / 2f - posterW / 2f, posterTop, width / 2f + posterW / 2f, posterTop + posterH)

        var loadedPosterBitmap: Bitmap? = null
        val posterUrl = film.resolvedThumbnailUrl.ifBlank { film.resolvedBannerUrl }
        if (posterUrl.isNotBlank()) {
            try {
                val loader = Coil.imageLoader(context)
                val req = ImageRequest.Builder(context)
                    .data(posterUrl)
                    .allowHardware(false)
                    .build()
                val res = loader.execute(req)
                if (res is SuccessResult) {
                    loadedPosterBitmap = res.drawable.toBitmap()
                }
            } catch (_: Exception) {}
        }

        // Clip Poster with rounded corners
        val posterPath = Path().apply {
            addRoundRect(posterRect, 20f, 20f, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(posterPath)

        if (loadedPosterBitmap != null) {
            val src = Rect(0, 0, loadedPosterBitmap.width, loadedPosterBitmap.height)
            canvas.drawBitmap(loadedPosterBitmap, src, posterRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        } else {
            val fallbackBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    posterRect.left, posterRect.top, posterRect.right, posterRect.bottom,
                    intArrayOf(0xFF241538.toInt(), 0xFF141424.toInt()),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(posterRect, fallbackBg)
            val fallbackTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFD4AF37.toInt()
                textSize = 34f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("CINEMORA", posterRect.centerX(), posterRect.centerY() - 10f, fallbackTextPaint)
            val fallbackSubText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFA0A0B8.toInt()
                textSize = 20f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("PREMIERE RELEASE", posterRect.centerX(), posterRect.centerY() + 30f, fallbackSubText)
        }
        canvas.restore()

        // Poster Border
        val posterBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFD4AF37.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(posterRect, 20f, 20f, posterBorderPaint)

        // 6. Film Title (Bold, Elegant)
        val titleY = posterRect.bottom + 55f
        val cleanTitle = if (film.title.length > 28) film.title.take(26) + "..." else film.title
        val filmTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.05f
        }
        canvas.drawText(cleanTitle, width / 2f, titleY, filmTitlePaint)

        // 7. Director / Creator
        val directorY = titleY + 45f
        val directorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE6C657.toInt()
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.10f
        }
        canvas.drawText("DIRECTED BY ${film.creatorName.uppercase()}", width / 2f, directorY, directorPaint)

        // 8. Badges Pill Row: Genre â€¢ Duration â€¢ Language
        val metaY = directorY + 44f
        val metaText = "${film.genre}   \u2022   ${film.formattedDuration}   \u2022   ${film.language}"
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.06f
        }
        canvas.drawText(metaText, width / 2f, metaY, metaPaint)

        // 9. Callout Card: "THE CINEMA IS WAITING FOR YOU"
        val calloutTop = metaY + 36f
        val calloutRect = RectF(70f, calloutTop, width - 70f, calloutTop + 140f)
        val calloutBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                calloutRect.left, calloutRect.top, calloutRect.right, calloutRect.bottom,
                intArrayOf(0x33D4AF37.toInt(), 0x1A141426.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(calloutRect, 18f, 18f, calloutBg)

        val calloutBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x55D4AF37.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(calloutRect, 18f, 18f, calloutBorder)

        val waitingForYouPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF8E7A2.toInt()
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.16f
        }
        canvas.drawText("\u2726  THE CINEMA IS WAITING FOR YOU  \u2726", width / 2f, calloutTop + 50f, waitingForYouPaint)

        val invitationSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFA0A0B8.toInt()
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Experience original independent cinema created by visionary storytellers.", width / 2f, calloutTop + 95f, invitationSubPaint)

        // 10. CTA Pill: cinemora-web-gamma.vercel.app â€¢ WATCH NOW
        val ctaTop = calloutRect.bottom + 35f
        val ctaPillRect = RectF(width / 2f - 320f, ctaTop, width / 2f + 320f, ctaTop + 65f)
        val ctaPillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF18182B.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(ctaPillRect, 32f, 32f, ctaPillBg)

        val ctaPillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFD4AF37.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRoundRect(ctaPillRect, 32f, 32f, ctaPillBorder)

        val ctaPillText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE6C657.toInt()
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.10f
        }
        canvas.drawText("https://cinemora-web-gamma.vercel.app", ctaPillRect.centerX(), ctaPillRect.centerY() + 7f, ctaPillText)

        // 11. Footer Branding
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE6C657.toInt()
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.12f
        }
        canvas.drawText("CINEMORA \u2022 WHERE YOUR FILM DESERVES A SCREEN", width / 2f, height - 60f, footerPaint)

        // 12. Save Bitmap to Cache & Purge Older Tickets
        val imagesFolder = File(context.cacheDir, "images").apply { mkdirs() }
        imagesFolder.listFiles()?.forEach { file ->
            if (file.name.startsWith("cinemora_film_ticket_")) {
                file.delete()
            }
        }

        val imageFile = File(imagesFolder, "cinemora_film_ticket_${film.id}_${System.currentTimeMillis()}.png")
        FileOutputStream(imageFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        // 13. FileProvider & Intent Action Send
        val contentUri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            imageFile
        )

        val shareMessage = """
            You're Invited! Official Cinemora Premiere Pass
            Film: "${film.title}"
            Directed by: ${film.creatorName}

            The cinema is waiting for you.
            Watch now on Cinemora: https://cinemora-web-gamma.vercel.app
        """.trimIndent()

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            clipData = ClipData.newRawUri("Cinemora Premiere Ticket", contentUri)
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_TEXT, shareMessage)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val chooser = Intent.createChooser(shareIntent, "Share Cinemora Premiere Ticket").apply {
            clipData = ClipData.newRawUri("Cinemora Premiere Ticket", contentUri)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }
}