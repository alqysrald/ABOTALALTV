package com.example.network

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import java.net.Inet4Address
import java.net.NetworkInterface

data class NetworkStatusInfo(
    val localIpv4: String,
    val allIpv4Addresses: List<String>,
    val isWifiOrHotspotUp: Boolean,
    val transportLabel: String
)

data class DeviceMemoryInfo(
    val usedRamMb: Long,
    val totalRamMb: Long,
    val availableRamMb: Long,
    val appHeapUsedMb: Long,
    val appHeapMaxMb: Long
)

class NetworkInfoProvider(private val context: Context) {

    fun getNetworkStatus(): NetworkStatusInfo {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val hasWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val hasEthernet = caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true

        val candidates = mutableListOf<Pair<Int, String>>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                val name = iface.name.lowercase()
                val priority = when {
                    name.startsWith("wlan") || name.startsWith("ap") || name.startsWith("swlan") -> 1
                    name.startsWith("eth") -> 2
                    name.startsWith("rndis") || name.startsWith("usb") -> 3
                    name.startsWith("rmnet") || name.startsWith("ccmni") -> 5
                    else -> 4
                }
                for (addr in iface.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        candidates.add(priority to ip)
                    }
                }
            }
        }

        val sorted = candidates.sortedBy { it.first }.map { it.second }.distinct()
        val bestIp = sorted.firstOrNull { !it.startsWith("10.0.2.") } ?: sorted.firstOrNull() ?: "127.0.0.1"
        val wifiOrLanUp = hasWifi || hasEthernet || sorted.any {
            it.startsWith("192.168.") || it.startsWith("10.") || it.startsWith("172.")
        }

        val transportLabel = when {
            hasWifi -> "Wi-Fi متصل ($bestIp)"
            hasEthernet -> "شبكة محلية سلكية ($bestIp)"
            sorted.any { it.startsWith("192.168.") } -> "نقطة اتصال / شبكة محلية ($bestIp)"
            else -> "غير متصل بشبكة Wi-Fi محلية"
        }

        return NetworkStatusInfo(
            localIpv4 = bestIp,
            allIpv4Addresses = sorted,
            isWifiOrHotspotUp = wifiOrLanUp,
            transportLabel = transportLabel
        )
    }

    fun getMemoryInfo(): DeviceMemoryInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        val totalMb = mi.totalMem / (1024L * 1024L)
        val availMb = mi.availMem / (1024L * 1024L)
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)
        val runtime = Runtime.getRuntime()
        val heapUsed = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)
        val heapMax = runtime.maxMemory() / (1024L * 1024L)
        return DeviceMemoryInfo(
            usedRamMb = usedMb,
            totalRamMb = totalMb,
            availableRamMb = availMb,
            appHeapUsedMb = heapUsed,
            appHeapMaxMb = heapMax
        )
    }

    fun getDeviceHardwareSummary(): Map<String, String> = linkedMapOf(
        "الشركة المصنعة" to Build.MANUFACTURER,
        "الطراز" to Build.MODEL,
        "نظام Android" to "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        "المعمارية" to (Build.SUPPORTED_ABIS.firstOrNull() ?: "غير معروف"),
        "العتاد" to Build.HARDWARE
    )
}
