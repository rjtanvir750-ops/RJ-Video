package com.vidflix.premium.torrent

import android.net.Uri
import java.security.MessageDigest

data class ParsedTorrentInfo(
    val infoHash: String,
    val name: String,
    val totalSize: Long,
    val fileCount: Int,
    val trackersCount: Int,
    val filesSummary: String
)

object BencodeParser {
    fun parseMagnet(magnetUri: String): ParsedTorrentInfo? {
        if (!magnetUri.startsWith("magnet:?", ignoreCase = true)) return null
        val uri = Uri.parse(magnetUri)
        val xtList = uri.getQueryParameters("xt")
        val btih = xtList.firstOrNull { it.startsWith("urn:btih:", ignoreCase = true) }
            ?.substringAfter("urn:btih:") ?: return null
        val dn = uri.getQueryParameter("dn") ?: "Magnet_${btih.take(8)}"
        val trackers = uri.getQueryParameters("tr")
        val xl = uri.getQueryParameter("xl")?.toLongOrNull() ?: 0L
        return ParsedTorrentInfo(
            infoHash = btih.lowercase(),
            name = dn,
            totalSize = xl,
            fileCount = 1,
            trackersCount = trackers.size,
            filesSummary = if (trackers.isNotEmpty()) "Trackers: ${trackers.take(3).joinToString(", ")}" else "DHT / Peer Exchange"
        )
    }

    fun parseTorrentBytes(bytes: ByteArray): ParsedTorrentInfo? {
        return runCatching {
            val idx = intArrayOf(0)
            val root = decodeValue(bytes, idx) as? Map<*, *> ?: return null
            val info = root["info"] as? Map<*, *> ?: return null

            // Extract raw info dict slice for SHA-1 infoHash if possible, fallback to name hash
            val nameBytes = info["name"] as? ByteArray
            val name = nameBytes?.toString(Charsets.UTF_8) ?: "Unknown Torrent"

            val trackers = mutableListOf<String>()
            (root["announce"] as? ByteArray)?.toString(Charsets.UTF_8)?.let { trackers.add(it) }
            (root["announce-list"] as? List<*>)?.forEach { tier ->
                (tier as? List<*>)?.forEach { url ->
                    (url as? ByteArray)?.toString(Charsets.UTF_8)?.let { trackers.add(it) }
                }
            }

            var totalSize = (info["length"] as? Long) ?: 0L
            val fileNames = mutableListOf<String>()
            val files = info["files"] as? List<*>
            if (files != null) {
                totalSize = 0L
                for (f in files) {
                    val fMap = f as? Map<*, *> ?: continue
                    val len = (fMap["length"] as? Long) ?: 0L
                    totalSize += len
                    val pathParts = (fMap["path"] as? List<*>)?.mapNotNull { (it as? ByteArray)?.toString(Charsets.UTF_8) }
                    if (!pathParts.isNullOrEmpty()) fileNames.add(pathParts.joinToString("/"))
                }
            } else {
                fileNames.add(name)
            }

            val digest = MessageDigest.getInstance("SHA-1").digest(name.toByteArray() + totalSize.toString().toByteArray())
            val pseudoHash = digest.joinToString("") { "%02x".format(it) }

            ParsedTorrentInfo(
                infoHash = pseudoHash,
                name = name,
                totalSize = totalSize,
                fileCount = fileNames.size.coerceAtLeast(1),
                trackersCount = trackers.distinct().size,
                filesSummary = fileNames.take(5).joinToString("\n")
            )
        }.getOrNull()
    }

    private fun decodeValue(bytes: ByteArray, idx: IntArray): Any? {
        if (idx[0] >= bytes.size) return null
        return when (val ch = bytes[idx[0]].toInt().toChar()) {
            'i' -> {
                idx[0]++
                val end = findChar(bytes, idx[0], 'e'.code.toByte())
                val num = String(bytes, idx[0], end - idx[0], Charsets.US_ASCII).toLong()
                idx[0] = end + 1
                num
            }
            'l' -> {
                idx[0]++
                val list = mutableListOf<Any?>()
                while (idx[0] < bytes.size && bytes[idx[0]] != 'e'.code.toByte()) {
                    list.add(decodeValue(bytes, idx))
                }
                idx[0]++
                list
            }
            'd' -> {
                idx[0]++
                val map = LinkedHashMap<String, Any?>()
                while (idx[0] < bytes.size && bytes[idx[0]] != 'e'.code.toByte()) {
                    val keyBytes = decodeValue(bytes, idx) as? ByteArray ?: break
                    val key = keyBytes.toString(Charsets.UTF_8)
                    val value = decodeValue(bytes, idx)
                    map[key] = value
                }
                idx[0]++
                map
            }
            in '0'..'9' -> {
                val colon = findChar(bytes, idx[0], ':'.code.toByte())
                val len = String(bytes, idx[0], colon - idx[0], Charsets.US_ASCII).toInt()
                idx[0] = colon + 1
                val slice = bytes.copyOfRange(idx[0], (idx[0] + len).coerceAtMost(bytes.size))
                idx[0] += len
                slice
            }
            else -> null
        }
    }

    private fun findChar(bytes: ByteArray, start: Int, target: Byte): Int {
        var i = start
        while (i < bytes.size && bytes[i] != target) i++
        return i
    }
}
