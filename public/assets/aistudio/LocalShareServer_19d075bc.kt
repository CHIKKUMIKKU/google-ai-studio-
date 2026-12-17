package com.example.fastdownloader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.URLEncoder
import java.security.SecureRandom

data class ShareProgressState(
    val shareUrl: String = "",
    val fileName: String = "",
    val totalBytes: Long = 0L,
    val bytesTransferred: Long = 0L,
    val activeClients: Int = 0,
    val hasStarted: Boolean = false,
    val completed: Boolean = false,
    val lanAvailable: Boolean = true
) {
    val progressPct: Int
        get() = if (totalBytes > 0L) ((bytesTransferred * 100L) / totalBytes).toInt().coerceIn(0, 100) else 0
}

object QrShareUtils {
    fun findLanIpv4(context: Context): String? {
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            if (cm != null) {
                val active = cm.activeNetwork
                val caps = active?.let { cm.getNetworkCapabilities(it) }
                if (caps != null && (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) {
                    val lp = cm.getLinkProperties(active)
                    val addr = lp?.linkAddresses
                        ?.map { it.address }
                        ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress && it.isSiteLocalAddress }
                    if (addr != null) return addr.hostAddress
                }
            }
        }

        val preferredIfaces = listOf("wlan0", "ap0", "swlan0", "wlan1", "eth0")
        return runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .sortedBy { iface ->
                    val idx = preferredIfaces.indexOfFirst { iface.name.startsWith(it, ignoreCase = true) }
                    if (idx >= 0) idx else 99
                }
            for (iface in ifaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val host = addr.hostAddress ?: continue
                        if (host.startsWith("192.168.") || host.startsWith("10.") || is172Private(host)) {
                            return host
                        }
                    }
                }
            }
            null
        }.getOrNull()
    }

    private fun is172Private(ip: String): Boolean {
        val parts = ip.split('.')
        if (parts.size != 4 || parts[0] != "172") return false
        val second = parts[1].toIntOrNull() ?: return false
        return second in 16..31
    }

    fun generateQrBitmap(content: String, sizePx: Int = 768): Bitmap {
        val hints = mapOf(
            EncodeHintType.MARGIN to 2
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
    }

    fun randomToken(length: Int = 16): String {
        val chars = "abcdefghjkmnpqrstuvwxyz23456789"
        val rng = SecureRandom()
        return buildString(length) {
            repeat(length) { append(chars[rng.nextInt(chars.length)]) }
        }
    }
}

class LocalShareServer(
    private val context: Context,
    private val uriStr: String,
    private val fileName: String,
    private val mimeType: String,
    private val totalBytes: Long,
    private val lanIp: String?
) : NanoHTTPD(0) {
    val token: String = QrShareUtils.randomToken(16)
    private val safeName = fileName.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").ifBlank { "snagly_video.mp4" }
    private val expectedPath = "/d/$token/$safeName"

    private val _state = MutableStateFlow(
        ShareProgressState(
            fileName = fileName,
            totalBytes = totalBytes,
            lanAvailable = lanIp != null
        )
    )
    val state: StateFlow<ShareProgressState> = _state.asStateFlow()

    @Volatile
    private var maxOffsetReached = 0L

    @Volatile
    private var lastActivityMs = System.currentTimeMillis()

    fun startServer(): String {
        start(SOCKET_READ_TIMEOUT, false)
        val url = if (lanIp != null) "http://$lanIp:$listeningPort$expectedPath" else ""
        _state.value = _state.value.copy(shareUrl = url, lanAvailable = lanIp != null)
        lastActivityMs = System.currentTimeMillis()
        return url
    }

    fun idleMillis(): Long = System.currentTimeMillis() - lastActivityMs

    private fun openStream(): InputStream? {
        val parsed = Uri.parse(uriStr)
        return if (parsed.scheme == "file" && parsed.path != null) {
            File(parsed.path!!).inputStream()
        } else {
            context.contentResolver.openInputStream(parsed)
        }
    }

    private fun skipFully(input: InputStream, bytesToSkip: Long) {
        var remaining = bytesToSkip
        val buf = ByteArray(16 * 1024)
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val r = input.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
                if (r <= 0) break
                remaining -= r
            }
        }
    }

    override fun serve(session: IHTTPSession): Response {
        val reqUri = session.uri.orEmpty()
        if (reqUri != expectedPath && !reqUri.startsWith("/d/$token/")) {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")
        }

        if (totalBytes <= 0L) {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "File unavailable")
        }

        lastActivityMs = System.currentTimeMillis()
        val encodedName = URLEncoder.encode(safeName, "UTF-8").replace("+", "%20")

        var startByte = 0L
        var endByte = totalBytes - 1L
        var isRange = false

        val rangeHeader = session.headers["range"]
        if (!rangeHeader.isNullOrBlank() && rangeHeader.startsWith("bytes=", ignoreCase = true)) {
            val spec = rangeHeader.substringAfter("=").substringBefore(",").trim()
            val dash = spec.indexOf('-')
            if (dash >= 0) {
                val sPart = spec.substring(0, dash).trim()
                val ePart = spec.substring(dash + 1).trim()
                if (sPart.isEmpty() && ePart.isNotEmpty()) {
                    val suffix = ePart.toLongOrNull() ?: 0L
                    startByte = (totalBytes - suffix).coerceAtLeast(0L)
                } else {
                    startByte = sPart.toLongOrNull() ?: 0L
                    if (ePart.isNotEmpty()) {
                        endByte = ePart.toLongOrNull()?.coerceAtMost(totalBytes - 1L) ?: (totalBytes - 1L)
                    }
                }
                isRange = true
            }
        }

        if (startByte < 0L || startByte >= totalBytes || endByte < startByte) {
            val r = newFixedLengthResponse(Response.Status.RANGE_NOT_SATISFIABLE, MIME_PLAINTEXT, "")
            r.addHeader("Content-Range", "bytes */$totalBytes")
            return r
        }

        if (session.method == Method.HEAD) {
            val headRes = newFixedLengthResponse(Response.Status.OK, mimeType, "")
            headRes.addHeader("Accept-Ranges", "bytes")
            headRes.addHeader("Content-Length", totalBytes.toString())
            headRes.addHeader("Content-Disposition", "attachment; filename=\"$safeName\"; filename*=UTF-8''$encodedName")
            return headRes
        }

        val contentLen = endByte - startByte + 1L
        val rawStream = openStream()
            ?: return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Stream error")

        if (startByte > 0L) {
            skipFully(rawStream, startByte)
        }

        synchronized(this) {
            _state.value = _state.value.copy(
                hasStarted = true,
                activeClients = _state.value.activeClients + 1
            )
        }

        val trackedStream = object : FilterInputStream(rawStream) {
            private var cursor = startByte
            private var remaining = contentLen
            private var closed = false

            private fun recordAdvance(count: Int) {
                if (count <= 0) return
                cursor += count
                remaining -= count
                lastActivityMs = System.currentTimeMillis()
                if (cursor > maxOffsetReached) {
                    maxOffsetReached = cursor
                    val done = maxOffsetReached >= totalBytes
                    _state.value = _state.value.copy(
                        bytesTransferred = maxOffsetReached.coerceAtMost(totalBytes),
                        completed = done
                    )
                }
            }

            override fun read(): Int {
                if (remaining <= 0L) return -1
                val b = super.read()
                if (b != -1) recordAdvance(1)
                return b
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (remaining <= 0L) return -1
                val toRead = minOf(len.toLong(), remaining).toInt()
                val n = super.read(b, off, toRead)
                if (n > 0) recordAdvance(n)
                return n
            }

            override fun close() {
                if (!closed) {
                    closed = true
                    synchronized(this@LocalShareServer) {
                        val nextClients = (_state.value.activeClients - 1).coerceAtLeast(0)
                        val done = maxOffsetReached >= totalBytes
                        _state.value = _state.value.copy(
                            activeClients = nextClients,
                            completed = done
                        )
                    }
                }
                super.close()
            }
        }

        val status = if (isRange) Response.Status.PARTIAL_CONTENT else Response.Status.OK
        val response = newFixedLengthResponse(status, mimeType, trackedStream, contentLen)
        response.addHeader("Accept-Ranges", "bytes")
        response.addHeader("Content-Length", contentLen.toString())
        if (isRange) {
            response.addHeader("Content-Range", "bytes $startByte-$endByte/$totalBytes")
        }
        response.addHeader("Content-Disposition", "attachment; filename=\"$safeName\"; filename*=UTF-8''$encodedName")
        response.addHeader("Cache-Control", "no-store")
        return response
    }
}
