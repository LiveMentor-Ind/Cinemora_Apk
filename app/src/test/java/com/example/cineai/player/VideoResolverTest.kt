package com.example.cineai.player

import com.example.cineai.data.model.VideoSourceType
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoResolverTest {

    @Test
    fun resolvePlaybackUrl_googleDriveStandardSharingLink_convertsToDirectStream() {
        val raw = "https://drive.google.com/file/d/1AbC-9_xyz/view?usp=sharing"
        val resolved = VideoResolver.resolvePlaybackUrl(raw, VideoSourceType.GOOGLE_DRIVE)
        assertEquals("https://drive.usercontent.google.com/download?id=1AbC-9_xyz&export=download&confirm=t", resolved)
    }

    @Test
    fun resolvePlaybackUrl_googleDriveIdParamLink_convertsToDirectStream() {
        val raw = "https://drive.google.com/open?id=DriveFileId123"
        val resolved = VideoResolver.resolvePlaybackUrl(raw, VideoSourceType.GOOGLE_DRIVE)
        assertEquals("https://drive.usercontent.google.com/download?id=DriveFileId123&export=download&confirm=t", resolved)
    }

    @Test
    fun resolvePlaybackUrl_directCdnLink_preservesUrl() {
        val raw = "https://commondatastreaming.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"
        val resolved = VideoResolver.resolvePlaybackUrl(raw, VideoSourceType.EXTERNAL)
        assertEquals(raw, resolved)
    }

    @Test
    fun resolvePlaybackUrl_firebaseDownloadUrl_preservesUrl() {
        val raw = "https://firebasestorage.googleapis.com/v0/b/cineai.appspot.com/o/films%2Ftest.mp4?alt=media"
        val resolved = VideoResolver.resolvePlaybackUrl(raw, VideoSourceType.FIREBASE)
        assertEquals(raw, resolved)
    }

    @Test
    fun resolvePlaybackUrl_blankUrl_returnsEmptyString() {
        val resolved = VideoResolver.resolvePlaybackUrl("   ", VideoSourceType.EXTERNAL)
        assertEquals("", resolved)
    }

    @Test
    fun resolvePlaybackUrl_externalSourceWithDriveLink_convertsToStream() {
        val raw = "https://drive.google.com/file/d/secret_film_id_999/view"
        val resolved = VideoResolver.resolvePlaybackUrl(raw, VideoSourceType.EXTERNAL)
        assertEquals("https://drive.usercontent.google.com/download?id=secret_film_id_999&export=download&confirm=t", resolved)
    }

    @Test
    fun resolvePlaybackUrl_previewLink_convertsToStream() {
        val raw = "https://drive.google.com/file/d/preview_id_777/preview"
        val resolved = VideoResolver.resolvePlaybackUrl(raw, VideoSourceType.GOOGLE_DRIVE)
        assertEquals("https://drive.usercontent.google.com/download?id=preview_id_777&export=download&confirm=t", resolved)
    }

    @Test
    fun isGoogleDriveUrl_identifiesDriveLinksCorrectly() {
        assert(VideoResolver.isGoogleDriveUrl("https://drive.google.com/file/d/test123/view"))
        assert(!VideoResolver.isGoogleDriveUrl("https://example.com/video.mp4"))
    }

    @Test
    fun getGoogleDrivePreviewUrl_convertsSharingLinkToPreviewEmbed() {
        val raw = "https://drive.google.com/file/d/1BxiMVs0XRA5nFMdKvBdBZjgmUUqptlbs/view?usp=sharing"
        val preview = VideoResolver.getGoogleDrivePreviewUrl(raw)
        assertEquals("https://drive.google.com/file/d/1BxiMVs0XRA5nFMdKvBdBZjgmUUqptlbs/preview", preview)
    }

    @Test
    fun getGoogleDrivePreviewUrl_convertsOpenIdLinkToPreviewEmbed() {
        val raw = "https://drive.google.com/open?id=DriveId99999"
        val preview = VideoResolver.getGoogleDrivePreviewUrl(raw)
        assertEquals("https://drive.google.com/file/d/DriveId99999/preview", preview)
    }

    @Test
    fun resolveImageUrl_googleDriveSharingLink_convertsToThumbnailCdn() {
        val raw = "https://drive.google.com/file/d/1XyZ_ThumbId99/view?usp=sharing"
        val resolved = VideoResolver.resolveImageUrl(raw)
        assertEquals("https://drive.google.com/thumbnail?id=1XyZ_ThumbId99&sz=w1200", resolved)
    }

    @Test
    fun resolveImageUrl_standardWebImage_preservesOriginal() {
        val raw = "https://images.unsplash.com/photo-1579783900882-c0d3dad7b119?w=800"
        val resolved = VideoResolver.resolveImageUrl(raw)
        assertEquals(raw, resolved)
    }

    @Test
    fun resolveImageUrl_blankUrl_returnsEmptyString() {
        val resolved = VideoResolver.resolveImageUrl("   ")
        assertEquals("", resolved)
    }
}
