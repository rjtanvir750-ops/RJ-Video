package com.vidflix.premium.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.system.measureTimeMillis

data class NetworkSnapshot(
    val isConnected: Boolean,
    val transportType: String,
    val isVpnActive: Boolean,
    val dnsServers: List<String>,
    val linkSpeedMbps: Int,
    val totalRxMb: Long,
    val totalTxMb: Long
)

data class SpeedTestResult(
    val latencyMs: Long,
    val downloadMbps: Double,
    val publicIp: String
)

object NetworkToolsManager {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun getSnapshot(context: Context): NetworkSnapshot {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork
        val caps = if (net != null) cm.getNetworkCapabilities(net) else null
        val linkProps = if (net != null) cm.getLinkProperties(net) else null

        val transport = when {
            caps == null -> "Disconnected"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Other"
        }

        val isVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        val dns = linkProps?.dnsServers?.mapNotNull { it.hostAddress } ?: emptyList()

        val wifiMgr = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        @Suppress("DEPRECATION")
        val linkSpeed = if (transport == "Wi-Fi") wifiMgr?.connectionInfo?.linkSpeed ?: 0 else 0

        val rxMb = TrafficStats.getTotalRxBytes().coerceAtLeast(0L) / (1024 * 1024)
        val txMb = TrafficStats.getTotalTxBytes().coerceAtLeast(0L) / (1024 * 1024)

        return NetworkSnapshot(
            isConnected = caps != null,
            transportType = transport,
            isVpnActive = isVpn,
            dnsServers = dns,
            linkSpeedMbps = linkSpeed,
            totalRxMb = rxMb,
            totalTxMb = txMb
        )
    }

    suspend fun runSpeedAndIpTest(): Result<SpeedTestResult> = withContext(Dispatchers.IO) {
        runCatching {
            var ip = "Unavailable"
            val latency = measureTimeMillis {
                val ipReq = Request.Builder().url("https://api.ipify.org?format=text").build()
                client.newCall(ipReq).execute().use { resp ->
                    if (resp.isSuccessful) ip = resp.body?.string()?.trim() ?: "Unknown"
                }
            }

            // Measure throughput using Cloudflare 5MB test payload
            var bytesRead = 0L
            val dlTimeMs = measureTimeMillis {
                val dlReq = Request.Builder().url("https://speed.cloudflare.com/__down?bytes=5000000").build()
                client.newCall(dlReq).execute().use { resp ->
                    val buf = ByteArray(16 * 1024)
                    val stream = resp.body?.byteStream()
                    if (stream != null) {
                        while (true) {
                            val n = stream.read(buf)
                            if (n <= 0) break
                            bytesRead += n
                        }
                    }
                }
            }.coerceAtLeast(1L)

            val mbps = (bytesRead * 8.0) / (dlTimeMs / 1000.0) / 1_000_000.0
            SpeedTestResult(latencyMs = latency, downloadMbps = mbps, publicIp = ip)
        }
    }
}
