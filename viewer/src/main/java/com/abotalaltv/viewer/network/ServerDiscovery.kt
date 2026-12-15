package com.abotalaltv.viewer.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.abotalaltv.viewer.model.ServerPingResponse
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.concurrent.TimeUnit

data class DiscoveredLoungeServer(
    val baseUrl: String,
    val loungeName: String,
    val subtitle: String = "",
    val discoveredVia: String = "AUTO"
)

object ServerDiscovery {
    private val json = Json { ignoreUnknownKeys = true }

    private val fastClient = OkHttpClient.Builder()
        .connectTimeout(550, TimeUnit.MILLISECONDS)
        .readTimeout(700, TimeUnit.MILLISECONDS)
        .build()

    fun normalizeServerUrl(rawInput: String, defaultPort: Int = 8080): String {
        var cleaned = rawInput.trim().trimEnd('/')
        if (cleaned.isBlank()) return ""
        if (!cleaned.startsWith("http://", ignoreCase = true) && !cleaned.startsWith("https://", ignoreCase = true)) {
            cleaned = "http://$cleaned"
        }
        val afterScheme = cleaned.substringAfter("://")
        val hostPart = afterScheme.substringBefore('/')
        if (!hostPart.contains(':')) {
            val pathPart = afterScheme.substringAfter('/', "")
            val scheme = cleaned.substringBefore("://")
            cleaned = if (pathPart.isBlank()) "$scheme://$hostPart:$defaultPort"
            else "$scheme://$hostPart:$defaultPort/$pathPart"
        }
        return cleaned.trimEnd('/')
    }

    suspend fun verifyServerUrl(rawUrl: String): DiscoveredLoungeServer? = withContext(Dispatchers.IO) {
        val url = normalizeServerUrl(rawUrl)
        if (url.isBlank()) return@withContext null
        runCatching {
            val req = Request.Builder().url("$url/api/v1/ping").get().build()
            fastClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                val ping = json.decodeFromString<ServerPingResponse>(body)
                if (ping.app == "ABOTALAL_TV") {
                    DiscoveredLoungeServer(
                        baseUrl = url,
                        loungeName = ping.loungeName.ifBlank { "ABOTALAL TV" },
                        subtitle = ping.subtitle,
                        discoveredVia = "HTTP"
                    )
                } else null
            }
        }.getOrNull()
    }

    suspend fun autoDiscover(context: Context, savedUrl: String? = null): DiscoveredLoungeServer? = withContext(Dispatchers.IO) {
        // 1. Try previously saved URL first for instant reconnection
        if (!savedUrl.isNullOrBlank()) {
            verifyServerUrl(savedUrl)?.let { return@withContext it.copy(discoveredVia = "SAVED") }
        }

        // 2. Race UDP LAN Broadcast + Android NSD mDNS + Common Hotspot/Gateway IPs
        val udpResult = discoverViaUdpBroadcast()
        if (udpResult != null) return@withContext udpResult

        val nsdResult = discoverViaNsd(context)
        if (nsdResult != null) return@withContext nsdResult

        // 3. Probe common hotspot/gateway hosts + local subnet IPs in parallel
        val candidates = buildCandidateUrls()
        val found = coroutineScope {
            candidates.chunked(32).forEach { chunk ->
                val hits = chunk.map { url ->
                    async { verifyServerUrl(url) }
                }.awaitAll().filterNotNull()
                if (hits.isNotEmpty()) return@coroutineScope hits.first()
            }
            null
        }
        found?.copy(discoveredVia = "SUBNET")
    }

    private suspend fun discoverViaUdpBroadcast(): DiscoveredLoungeServer? = withTimeoutOrNull(1800L) {
        withContext(Dispatchers.IO) {
            runCatching {
                DatagramSocket().use { sock ->
                    sock.broadcast = true
                    sock.soTimeout = 1400
                    val msg = "ABOTALAL_DISCOVER".toByteArray(Charsets.UTF_8)
                    val targets = mutableSetOf("255.255.255.255", "192.168.43.1", "192.168.49.1")
                    getLocalIpv4Prefix()?.let { prefix -> targets.add("$prefix.255") }
                    for (t in targets) {
                        runCatching {
                            val addr = InetAddress.getByName(t)
                            sock.send(DatagramPacket(msg, msg.size, addr, 48910))
                        }
                    }
                    val buf = ByteArray(1024)
                    val pkt = DatagramPacket(buf, buf.size)
                    sock.receive(pkt)
                    val reply = String(pkt.data, 0, pkt.length, Charsets.UTF_8).trim()
                    if (reply.startsWith("ABOTALAL_FOUND|")) {
                        val parts = reply.split('|')
                        val senderIp = pkt.address?.hostAddress.orEmpty()
                        val port = parts.getOrNull(3)?.toIntOrNull() ?: 8080
                        val candidateUrl = if (senderIp.isNotBlank() && senderIp != "0.0.0.0") {
                            "http://$senderIp:$port"
                        } else {
                            normalizeServerUrl(parts.getOrNull(1).orEmpty(), port)
                        }
                        verifyServerUrl(candidateUrl)?.copy(discoveredVia = "UDP")
                    } else null
                }
            }.getOrNull()
        }
    }

    private suspend fun discoverViaNsd(context: Context): DiscoveredLoungeServer? = withTimeoutOrNull(2200L) {
        val deferred = CompletableDeferred<DiscoveredLoungeServer?>()
        val mgr = runCatching { context.getSystemService(Context.NSD_SERVICE) as? NsdManager }.getOrNull()
            ?: return@withTimeoutOrNull null

        var discoveryListener: NsdManager.DiscoveryListener? = null
        discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceType.contains("_abotalaltv", ignoreCase = true) ||
                    serviceInfo.serviceName.contains("ABOTALAL", ignoreCase = true)
                ) {
                    @Suppress("DEPRECATION")
                    runCatching {
                        mgr.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {}
                            override fun onServiceResolved(resolved: NsdServiceInfo) {
                                val host = resolved.host?.hostAddress ?: return
                                val url = "http://$host:${resolved.port}"
                                if (!deferred.isCompleted) {
                                    deferred.complete(
                                        DiscoveredLoungeServer(
                                            baseUrl = url,
                                            loungeName = resolved.serviceName,
                                            discoveredVia = "NSD"
                                        )
                                    )
                                }
                            }
                        })
                    }
                }
            }
            override fun onServiceLost(serviceInfo: NsdServiceInfo) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                if (!deferred.isCompleted) deferred.complete(null)
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }

        runCatching {
            mgr.discoverServices("_abotalaltv._tcp.", NsdManager.PROTOCOL_DNS_SD, discoveryListener)
        }.onFailure {
            return@withTimeoutOrNull null
        }

        val discovered = runCatching { deferred.await() }.getOrNull()
        runCatching { mgr.stopServiceDiscovery(discoveryListener) }
        if (discovered != null) verifyServerUrl(discovered.baseUrl)?.copy(discoveredVia = "NSD") else null
    }

    private fun buildCandidateUrls(): List<String> {
        val urls = linkedSetOf(
            "http://192.168.43.1:8080",
            "http://192.168.49.1:8080",
            "http://192.168.88.10:8080",
            "http://192.168.1.1:8080",
            "http://192.168.0.10:8080",
            "http://10.0.2.2:8080",
            "http://127.0.0.1:8080"
        )
        val prefix = getLocalIpv4Prefix()
        if (prefix != null) {
            listOf(1, 2, 10, 20, 50, 100, 101, 102).forEach { host ->
                urls.add("http://$prefix.$host:8080")
            }
            for (i in 1..254) {
                urls.add("http://$prefix.$i:8080")
            }
        }
        return urls.toList()
    }

    private fun getLocalIpv4Prefix(): String? {
        return runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { addr ->
                    !addr.isLoopbackAddress && addr is Inet4Address && addr.hostAddress?.startsWith("127.") != true
                }?.hostAddress?.substringBeforeLast('.')
        }.getOrNull()
    }
}
