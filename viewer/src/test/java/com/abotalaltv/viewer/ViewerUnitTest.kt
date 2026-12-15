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
}
