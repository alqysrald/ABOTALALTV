package com.abotalaltv.viewer

import com.abotalaltv.viewer.model.ServerPingResponse
import com.abotalaltv.viewer.network.ServerDiscovery
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerUnitTest {

    @Test
    fun `normalizeServerUrl formats raw ip, host with port, and http urls properly`() {
        assertEquals("http://192.168.43.1:8080", ServerDiscovery.normalizeServerUrl("192.168.43.1"))
        assertEquals("http://192.168.1.50:9090", ServerDiscovery.normalizeServerUrl("192.168.1.50:9090/"))
        assertEquals("http://192.168.43.1:8080", ServerDiscovery.normalizeServerUrl("http://192.168.43.1/"))
        assertEquals("https://lounge.local:8443", ServerDiscovery.normalizeServerUrl("https://lounge.local:8443"))
        assertEquals("", ServerDiscovery.normalizeServerUrl("   "))
    }

    @Test
    fun `server ping response serializes cleanly`() {
        val json = Json { ignoreUnknownKeys = true }
        val payload = ServerPingResponse(
            app = "ABOTALAL_TV",
            loungeName = "استراحة ابوطلال",
            ip = "192.168.43.1",
            port = 8080,
            loungeUrl = "http://192.168.43.1:8080"
        )
        val encoded = json.encodeToString(payload)
        assertTrue(encoded.contains("ABOTALAL_TV"))
        val decoded = json.decodeFromString<ServerPingResponse>(encoded)
        assertEquals(payload, decoded)
    }

    @Test
    fun `resolveFallbackImagePath prefers type specific image and falls back to global`() {
        val fallbacks = com.abotalaltv.viewer.model.FallbackImagesConfig(
            globalFallbackPath = "posters/global.png",
            defaultMoviePosterPath = "posters/movie.png",
            defaultEpisodeThumbPath = "posters/ep.png",
            defaultAppIconPath = "posters/app.png"
        )
        assertEquals("posters/movie.png", com.abotalaltv.viewer.ui.components.resolveFallbackImagePath(fallbacks, "MOVIES"))
        assertEquals("posters/ep.png", com.abotalaltv.viewer.ui.components.resolveFallbackImagePath(fallbacks, "EPISODE"))
        assertEquals("posters/app.png", com.abotalaltv.viewer.ui.components.resolveFallbackImagePath(fallbacks, "APP"))
        assertEquals("posters/global.png", com.abotalaltv.viewer.ui.components.resolveFallbackImagePath(fallbacks, "SERIES"))
        assertEquals("posters/global.png", com.abotalaltv.viewer.ui.components.resolveFallbackImagePath(fallbacks, "UNKNOWN"))
    }

    @Test
    fun `canShowViewerDownloadButton enforces global and per-item rules`() {
        // No local file -> hidden
        assertEquals(false to false, com.abotalaltv.viewer.ui.components.canShowViewerDownloadButton(true, "FREE", true, "FREE", false))
        // Global disabled -> hidden
        assertEquals(false to false, com.abotalaltv.viewer.ui.components.canShowViewerDownloadButton(false, "FREE", true, "FREE", true))
        assertEquals(false to false, com.abotalaltv.viewer.ui.components.canShowViewerDownloadButton(true, "DISABLED", true, "FREE", true))
        // Item disabled -> hidden
        assertEquals(false to false, com.abotalaltv.viewer.ui.components.canShowViewerDownloadButton(true, "FREE", false, "FREE", true))
        assertEquals(false to false, com.abotalaltv.viewer.ui.components.canShowViewerDownloadButton(true, "FREE", true, "DISABLED", true))
        // Inherit global PAID
        assertEquals(true to true, com.abotalaltv.viewer.ui.components.canShowViewerDownloadButton(true, "PAID", true, "INHERIT", true))
        // Override global PAID with FREE
        assertEquals(true to false, com.abotalaltv.viewer.ui.components.canShowViewerDownloadButton(true, "PAID", true, "FREE", true))
        // Override global FREE with PAID
        assertEquals(true to true, com.abotalaltv.viewer.ui.components.canShowViewerDownloadButton(true, "FREE", true, "PAID", true))
    }

    @Test
    fun `studio overlay config serializes roundtrip cleanly`() {
        val json = Json { ignoreUnknownKeys = true }
        val cfg = com.abotalaltv.viewer.model.LiveStudioOverlayConfig(
            studioTitle = "استوديو ابوطلال",
            isLiveOnAir = true,
            tickerEnabled = true,
            tickerBadgeText = "عاجل",
            tickerItems = listOf("خبر 1", "خبر 2"),
            logoAnimation = "ROTATE_SLOW",
            lowerThirdEnabled = true
        )
        val encoded = json.encodeToString(cfg)
        val decoded = json.decodeFromString<com.abotalaltv.viewer.model.LiveStudioOverlayConfig>(encoded)
        assertEquals(cfg, decoded)
    }
}
