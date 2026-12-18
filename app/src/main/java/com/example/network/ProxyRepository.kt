package com.example.network

import android.os.SystemClock
import com.example.model.ProxyNode
import com.example.model.ProxyProtocol
import com.example.model.ProxyScanState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Fetches live free SOCKS5 & HTTP proxy lists from public raw feeds (ProxyScrape + TheSpeedX),
 * concurrently probes TCP socket connect latency on Dispatchers.IO (dropping dead or >2500ms nodes),
 * batch-resolves country, flag emoji, city, and residential ISP tags via http://ip-api.com/batch,
 * and returns servers sorted strictly from lowest to highest ping.
 */
class ProxyRepository {

    private data class RawCandidate(
        val host: String,
        val port: Int,
        val protocol: ProxyProtocol
    )

    private data class GeoMetadata(
        val country: String,
        val countryCode: String,
        val city: String,
        val isp: String,
        val isResidential: Boolean
    )

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .cache(null) // RAM-only zero disk cache
        .build()

    private val ipPortRegex = Regex("""^((?:25[0-5]|2[0-4]\d|1?\d?\d)\.){3}(?:25[0-5]|2[0-4]\d|1?\d?\d):(\d{2,5})$""")

    private val feedSources: List<Pair<ProxyProtocol, String>> = listOf(
        ProxyProtocol.SOCKS5 to "https://api.proxyscrape.com/v2/?request=displayproxies&protocol=socks5&timeout=3000&country=all",
        ProxyProtocol.HTTP to "https://api.proxyscrape.com/v2/?request=displayproxies&protocol=http&timeout=3000&country=all",
        ProxyProtocol.SOCKS5 to "https://raw.githubusercontent.com/TheSpeedX/PROXY-List/master/socks5.txt",
        ProxyProtocol.HTTP to "https://raw.githubusercontent.com/TheSpeedX/PROXY-List/master/http.txt",
        ProxyProtocol.SOCKS5 to "https://raw.githubusercontent.com/monosans/proxy-list/main/proxies/socks5.txt"
    )

    suspend fun fetchAndBenchmarkProxies(
        onProgress: (ProxyScanState) -> Unit
    ): ProxyScanState = withContext(Dispatchers.IO) {
        onProgress(
            ProxyScanState(
                isRefreshing = true,
                statusMessage = "Downloading live SOCKS5 & HTTP feeds..."
            )
        )

        val candidates = fetchRawCandidates()
        if (candidates.isEmpty()) {
            val failed = ProxyScanState(
                isRefreshing = false,
                statusMessage = "Unable to reach public proxy feeds",
                errorMessage = "Could not download proxy lists. Check network connectivity or retry."
            )
            onProgress(failed)
            return@withContext failed
        }

        // Sample a balanced set of up to 240 candidates (prioritizing SOCKS5) for snappy startup scanning
        val socksSample = candidates.filter { it.protocol == ProxyProtocol.SOCKS5 }.shuffled().take(150)
        val httpSample = candidates.filter { it.protocol == ProxyProtocol.HTTP }.shuffled().take(90)
        val testPool = (socksSample + httpSample).distinctBy { "${it.protocol}:${it.host}:${it.port}" }

        onProgress(
            ProxyScanState(
                isRefreshing = true,
                scannedCount = 0,
                totalCandidates = testPool.size,
                statusMessage = "Probing ${testPool.size} proxy relays via TCP sockets..."
            )
        )

        val semaphore = Semaphore(48)
        val scannedCounter = AtomicInteger(0)

        val liveNodes = coroutineScope {
            testPool.map { candidate ->
                async(Dispatchers.IO) {
                    val result = semaphore.withPermit {
                        probeTcpLatency(candidate)
                    }
                    val count = scannedCounter.incrementAndGet()
                    if (count % 20 == 0 || count == testPool.size) {
                        onProgress(
                            ProxyScanState(
                                isRefreshing = true,
                                scannedCount = count,
                                totalCandidates = testPool.size,
                                statusMessage = "Tested $count / ${testPool.size} nodes (dropping >2500ms)..."
                            )
                        )
                    }
                    result
                }
            }.awaitAll().filterNotNull()
        }

        // Sort strictly fastest first and cap geolocation batch to top 100 lowest-latency nodes
        val fastest = liveNodes.sortedBy { it.pingMs }.take(100)

        if (fastest.isEmpty()) {
            val emptyState = ProxyScanState(
                isRefreshing = false,
                scannedCount = testPool.size,
                totalCandidates = testPool.size,
                activeNodes = emptyList(),
                lastUpdatedEpochMs = System.currentTimeMillis(),
                statusMessage = "No responsive relays (<2500ms) found",
                errorMessage = "All scanned nodes timed out. Tap Refresh to pull a fresh batch."
            )
            onProgress(emptyState)
            return@withContext emptyState
        }

        onProgress(
            ProxyScanState(
                isRefreshing = true,
                scannedCount = testPool.size,
                totalCandidates = testPool.size,
                activeNodes = fastest,
                statusMessage = "Resolving geolocation & ISP for ${fastest.size} live relays..."
            )
        )

        val geoMap = batchResolveGeo(fastest.map { it.host }.distinct())
        val enriched = fastest.map { node ->
            val geo = geoMap[node.host]
            if (geo != null) {
                node.copy(
                    country = geo.country,
                    countryCode = geo.countryCode,
                    flagEmoji = countryCodeToFlag(geo.countryCode),
                    city = geo.city,
                    isp = geo.isp,
                    isResidential = geo.isResidential
                )
            } else {
                node
            }
        }.sortedBy { it.pingMs }

        val finalState = ProxyScanState(
            isRefreshing = false,
            scannedCount = testPool.size,
            totalCandidates = testPool.size,
            activeNodes = enriched,
            lastUpdatedEpochMs = System.currentTimeMillis(),
            statusMessage = "${enriched.size} live relays verified (<2500ms)",
            errorMessage = null
        )
        onProgress(finalState)
        finalState
    }

    private suspend fun fetchRawCandidates(): List<RawCandidate> = coroutineScope {
        val lists = feedSources.map { (protocol, url) ->
            async(Dispatchers.IO) {
                runCatching {
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; rv:128.0) Gecko/20100101 Firefox/128.0")
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use emptyList<RawCandidate>()
                        val body = resp.body?.string().orEmpty()
                        parseProxyLines(body, protocol)
                    }
                }.getOrDefault(emptyList())
            }
        }.awaitAll()

        lists.flatten().distinctBy { "${it.protocol}:${it.host}:${it.port}" }
    }

    private fun parseProxyLines(rawBody: String, protocol: ProxyProtocol): List<RawCandidate> {
        val result = ArrayList<RawCandidate>()
        rawBody.lineSequence().forEach { rawLine ->
            val cleaned = rawLine.trim()
                .removePrefix("socks5://")
                .removePrefix("http://")
                .removePrefix("https://")
            if (ipPortRegex.matches(cleaned)) {
                val sep = cleaned.lastIndexOf(':')
                val host = cleaned.substring(0, sep)
                val port = cleaned.substring(sep + 1).toIntOrNull()
                if (port != null && port in 1..65535) {
                    result.add(RawCandidate(host, port, protocol))
                }
            }
        }
        return result
    }

    private fun probeTcpLatency(candidate: RawCandidate): ProxyNode? {
        val socket = Socket()
        return try {
            val startMs = SystemClock.elapsedRealtime()
            socket.connect(InetSocketAddress(candidate.host, candidate.port), MAX_TIMEOUT_MS)
            val elapsed = (SystemClock.elapsedRealtime() - startMs).toInt().coerceAtLeast(1)
            if (elapsed > MAX_TIMEOUT_MS) {
                null
            } else {
                ProxyNode(
                    host = candidate.host,
                    port = candidate.port,
                    protocol = candidate.protocol,
                    pingMs = elapsed
                )
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { socket.close() }
        }
    }

    /**
     * Batch resolves up to 100 IP addresses in one POST call to http://ip-api.com/batch.
     */
    private fun batchResolveGeo(ips: List<String>): Map<String, GeoMetadata> {
        if (ips.isEmpty()) return emptyMap()
        val resultMap = HashMap<String, GeoMetadata>()
        val jsonMediaType = "application/json; charset=utf-8".toMediaType()

        // ip-api.com supports up to 100 entries per batch request
        ips.chunked(100).forEach { chunk ->
            runCatching {
                val jsonPayload = JSONArray()
                chunk.forEach { jsonPayload.put(it) }

                val request = Request.Builder()
                    .url("http://ip-api.com/batch?fields=status,query,country,countryCode,city,isp,org,hosting,mobile")
                    .post(jsonPayload.toString().toRequestBody(jsonMediaType))
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val body = response.body?.string().orEmpty()
                    val array = JSONArray(body)
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        if (obj.optString("status") != "success") continue
                        val queryIp = obj.optString("query")
                        val country = obj.optString("country", "Unknown")
                        val code = obj.optString("countryCode", "").uppercase(Locale.ROOT)
                        val city = obj.optString("city", "")
                        val isp = obj.optString("isp").ifBlank { obj.optString("org", "Public Relay") }
                        val hosting = obj.optBoolean("hosting", true)
                        val mobile = obj.optBoolean("mobile", false)
                        val isResidential = (!hosting || mobile) && !looksLikeDatacenter(isp)
                        if (queryIp.isNotBlank()) {
                            resultMap[queryIp] = GeoMetadata(
                                country = country,
                                countryCode = code,
                                city = city,
                                isp = isp,
                                isResidential = isResidential
                            )
                        }
                    }
                }
            }
        }

        return resultMap
    }

    private fun looksLikeDatacenter(isp: String): Boolean {
        val lower = isp.lowercase(Locale.ROOT)
        val cloudKeywords = listOf(
            "amazon", "aws", "google cloud", "digitalocean", "hetzner",
            "ovh", "linode", "akamai", "vultr", "contabo", "alibaba",
            "tencent", "microsoft", "azure", "oracle", "datacenter", "hosting", "vps", "server"
        )
        return cloudKeywords.any { it in lower }
    }

    private fun countryCodeToFlag(countryCode: String): String {
        if (countryCode.length != 2) return "\uD83C\uDF10"
        val first = Character.codePointAt(countryCode, 0) - 0x41 + 0x1F1E6
        val second = Character.codePointAt(countryCode, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }

    companion object {
        const val MAX_TIMEOUT_MS = 2500
    }
}
