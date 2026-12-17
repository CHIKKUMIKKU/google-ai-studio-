package com.example.fastdownloader

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class WebSubtitleTrack(
    val url: String,
    val languageCode: String,
    val languageName: String,
    val format: String = "SRT"
)

data class SubtitleCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String
)

object SubtitleManager {
    val supportedTargetLanguages: List<Pair<String, String>> = listOf(
        "en" to "English",
        "hi" to "Hindi",
        "es" to "Spanish",
        "fr" to "French",
        "de" to "German",
        "pt" to "Portuguese",
        "ru" to "Russian",
        "ja" to "Japanese",
        "ko" to "Korean",
        "zh-CN" to "Chinese",
        "ar" to "Arabic",
        "it" to "Italian",
        "tr" to "Turkish",
        "id" to "Indonesian",
        "ta" to "Tamil",
        "te" to "Telugu",
        "bn" to "Bengali",
        "ur" to "Urdu"
    )

    private val isoMap = mapOf(
        "en" to "English", "eng" to "English", "en-us" to "English (US)", "en-gb" to "English (UK)",
        "hi" to "Hindi", "hin" to "Hindi",
        "es" to "Spanish", "spa" to "Spanish", "es-419" to "Spanish (Latin America)",
        "fr" to "French", "fra" to "French", "fre" to "French",
        "de" to "German", "deu" to "German", "ger" to "German",
        "pt" to "Portuguese", "por" to "Portuguese", "pt-br" to "Portuguese (Brazil)",
        "ru" to "Russian", "rus" to "Russian",
        "ja" to "Japanese", "jpn" to "Japanese", "jp" to "Japanese",
        "ko" to "Korean", "kor" to "Korean", "kr" to "Korean",
        "zh" to "Chinese", "zho" to "Chinese", "chi" to "Chinese", "zh-cn" to "Chinese (Simplified)", "zh-tw" to "Chinese (Traditional)",
        "ar" to "Arabic", "ara" to "Arabic",
        "it" to "Italian", "ita" to "Italian",
        "tr" to "Turkish", "tur" to "Turkish",
        "id" to "Indonesian", "ind" to "Indonesian",
        "ms" to "Malay", "msa" to "Malay",
        "vi" to "Vietnamese", "vie" to "Vietnamese",
        "th" to "Thai", "tha" to "Thai",
        "ta" to "Tamil", "tam" to "Tamil",
        "te" to "Telugu", "tel" to "Telugu",
        "bn" to "Bengali", "ben" to "Bengali",
        "mr" to "Marathi", "mar" to "Marathi",
        "pa" to "Punjabi", "pan" to "Punjabi",
        "ur" to "Urdu", "urd" to "Urdu",
        "nl" to "Dutch", "nld" to "Dutch", "dut" to "Dutch",
        "pl" to "Polish", "pol" to "Polish",
        "uk" to "Ukrainian", "ukr" to "Ukrainian",
        "sv" to "Swedish", "swe" to "Swedish",
        "fa" to "Persian", "fas" to "Persian"
    )

    private val genericTrackPattern = Regex("^(track|subtitle|sub|caption|cc)[\\s_-]*\\d*$", RegexOption.IGNORE_CASE)

    fun resolveLanguageName(rawCodeOrLabel: String?, url: String? = null): Pair<String, String> {
        val cleanedRaw = rawCodeOrLabel?.trim().orEmpty()
        val lowerRaw = cleanedRaw.lowercase(Locale.ROOT).replace('_', '-')

        // 1. Direct ISO map hit on code or label
        if (lowerRaw.isNotEmpty() && !genericTrackPattern.matches(lowerRaw)) {
            isoMap[lowerRaw]?.let { return lowerRaw to it }
            val baseCode = lowerRaw.substringBefore('-')
            isoMap[baseCode]?.let {
                val region = lowerRaw.substringAfter('-', "")
                val name = if (region.length == 2) "$it (${region.uppercase(Locale.ROOT)})" else it
                return lowerRaw to name
            }
            // If raw is already a human language word (not "Track 1" or "und")
            if (lowerRaw != "und" && lowerRaw != "unknown" && cleanedRaw.length >= 3 && !cleanedRaw.all { it.isDigit() }) {
                val nice = cleanedRaw.replaceFirstChar { it.uppercase() }
                val matchedCode = isoMap.entries.firstOrNull { it.value.equals(cleanedRaw, ignoreCase = true) }?.key
                    ?: lowerRaw.take(5)
                return matchedCode to nice
            }
        }

        // 2. Inspect URL query params & filename tokens (e.g. sub.en.vtt, captions_hi.srt, ?lang=es)
        if (!url.isNullOrBlank()) {
            val uri = runCatching { Uri.parse(url) }.getOrNull()
            val qLang = listOf("lang", "language", "srclang", "cc", "sub", "locale")
                .firstNotNullOfOrNull { key -> runCatching { uri?.getQueryParameter(key) }.getOrNull()?.takeIf { it.isNotBlank() } }
            if (!qLang.isNullOrBlank()) {
                val ql = qLang.trim().lowercase(Locale.ROOT).replace('_', '-')
                isoMap[ql]?.let { return ql to it }
                isoMap[ql.substringBefore('-')]?.let { return ql to it }
            }

            val lastSeg = url.substringBefore('?').substringAfterLast('/').lowercase(Locale.ROOT)
            val tokens = lastSeg.split('.', '_', '-', ' ').filter { it.isNotBlank() && it !in setOf("srt", "vtt", "sub", "subs", "subtitle", "subtitles", "caption", "captions", "cc", "auto") }
            for (tok in tokens.reversed()) {
                isoMap[tok]?.let { return tok to it }
                isoMap.entries.firstOrNull { it.value.equals(tok, ignoreCase = true) }?.let {
                    return it.key to it.value
                }
            }
        }

        // 3. Fallback via Android Locale if 2-letter code looks valid
        if (lowerRaw.length in 2..3 && lowerRaw != "und") {
            val locName = runCatching { Locale(lowerRaw).getDisplayLanguage(Locale.ENGLISH) }.getOrNull()
            if (!locName.isNullOrBlank() && !locName.equals(lowerRaw, ignoreCase = true)) {
                return lowerRaw to locName.replaceFirstChar { it.uppercase() }
            }
        }

        return "auto" to "Subtitles (Auto)"
    }

    suspend fun fetchSubtitleText(url: String, referer: String? = null, userAgent: String? = null): String? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", userAgent?.takeIf { it.isNotBlank() } ?: UserAgentProfile.MOBILE_CHROME.ua)
                if (!referer.isNullOrBlank()) setRequestProperty("Referer", referer)
            }
            val code = conn.responseCode
            val text = if (code in 200..299) conn.inputStream.bufferedReader().readText() else null
            conn.disconnect()
            text?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    /** Handles UTF-8, UTF-16 and ANSI files, and converts ASS/SSA dialogue lines to SRT form. */
    fun decodeSubtitle(bytes: ByteArray): String {
        val first = bytes.firstOrNull()?.toInt()?.and(0xFF)
        val text = if (first == 0xFF || first == 0xFE) {
            String(bytes, Charsets.UTF_16)
        } else {
            val utf = String(bytes, Charsets.UTF_8)
            if (utf.count { it == '\uFFFD' } > 2) String(bytes, charset("windows-1252")) else utf
        }
        if ("Dialogue:" !in text) return text
        return text.lineSequence().filter { it.startsWith("Dialogue:") }.mapNotNull { line ->
            val p = line.removePrefix("Dialogue:").split(",", limit = 10)
            if (p.size < 10) null else {
                val body = p[9].replace(Regex("\\{[^}]*\\}"), "").replace("\\N", "\n").replace("\\n", "\n")
                "${p[1].trim()} --> ${p[2].trim()}\n$body\n"
            }
        }.joinToString("\n")
    }

    fun parseSrtCues(rawInput: String): List<SubtitleCue> {
        val normalized = rawInput
            .replace("\uFEFF", "")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        val lines = normalized.lines()
        val cues = mutableListOf<SubtitleCue>()

        val timeRegex = Regex(
            "(?:(\\d{1,2}):)?(\\d{1,2}):(\\d{2})[.,](\\d{1,3})\\s*-->\\s*(?:(\\d{1,2}):)?(\\d{1,2}):(\\d{2})[.,](\\d{1,3})"
        )

        var i = 0
        var cueCounter = 1
        while (i < lines.size) {
            val line = lines[i].trim()
            if (line.isEmpty() || line.startsWith("WEBVTT") || line.startsWith("NOTE") || line.startsWith("STYLE") || line.startsWith("REGION")) {
                i++
                continue
            }
            val match = timeRegex.find(line)
            if (match != null) {
                val startMs = parseTimestampMs(
                    match.groupValues[1],
                    match.groupValues[2],
                    match.groupValues[3],
                    match.groupValues[4]
                )
                val endMs = parseTimestampMs(
                    match.groupValues[5],
                    match.groupValues[6],
                    match.groupValues[7],
                    match.groupValues[8]
                )
                i++
                val textLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().isNotEmpty()) {
                    val cleanText = lines[i]
                        .replace(Regex("<[^>]+>"), "")
                        .trim()
                    if (cleanText.isNotEmpty()) textLines.add(cleanText)
                    i++
                }
                if (textLines.isNotEmpty()) {
                    cues.add(
                        SubtitleCue(
                            index = cueCounter++,
                            startMs = startMs,
                            endMs = endMs.coerceAtLeast(startMs + 500L),
                            text = textLines.joinToString("\n")
                        )
                    )
                }
            } else {
                i++
            }
        }
        return cues
    }

    private fun parseTimestampMs(hStr: String, mStr: String, sStr: String, msStr: String): Long {
        val h = hStr.toLongOrNull() ?: 0L
        val m = mStr.toLongOrNull() ?: 0L
        val s = sStr.toLongOrNull() ?: 0L
        val ms = msStr.padEnd(3, '0').take(3).toLongOrNull() ?: 0L
        return (h * 3600L + m * 60L + s) * 1000L + ms
    }

    fun formatSrtTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val h = safe / 3_600_000L
        val m = (safe % 3_600_000L) / 60_000L
        val s = (safe % 60_000L) / 1000L
        val rem = safe % 1000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", h, m, s, rem)
    }

    fun buildSrt(cues: List<SubtitleCue>): String {
        return cues.mapIndexed { idx, cue ->
            "${idx + 1}\n${formatSrtTimestamp(cue.startMs)} --> ${formatSrtTimestamp(cue.endMs)}\n${cue.text}"
        }.joinToString("\n\n")
    }

    fun shiftCues(cues: List<SubtitleCue>, offsetMs: Long): List<SubtitleCue> {
        if (offsetMs == 0L) return cues
        return cues.map { cue ->
            val shiftedStart = (cue.startMs + offsetMs).coerceAtLeast(0L)
            val shiftedEnd = (cue.endMs + offsetMs).coerceAtLeast(shiftedStart + 500L)
            cue.copy(startMs = shiftedStart, endMs = shiftedEnd)
        }
    }

    fun activeCueTextAt(cues: List<SubtitleCue>, positionMs: Long): String? {
        if (cues.isEmpty()) return null
        return cues.firstOrNull { positionMs in it.startMs..it.endMs }?.text
    }

    suspend fun translateCues(
        cues: List<SubtitleCue>,
        targetLangCode: String
    ): Pair<List<SubtitleCue>, Boolean> = withContext(Dispatchers.IO) {
        if (cues.isEmpty()) return@withContext emptyList<SubtitleCue>() to false
        val out = cues.toMutableList()
        var translatedAny = false

        val chunkSize = 14
        for (start in cues.indices step chunkSize) {
            val end = (start + chunkSize).coerceAtMost(cues.size)
            val slice = cues.subList(start, end)
            val joined = slice.mapIndexed { idx, c ->
                "@@${idx}@@ ${c.text.replace("\n", " | ")}"
            }.joinToString("\n")

            val translatedBlock = runCatching {
                val q = URLEncoder.encode(joined, "UTF-8")
                val endpoint = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=${URLEncoder.encode(targetLangCode, "UTF-8")}&dt=t&q=$q"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 12_000
                    setRequestProperty("User-Agent", UserAgentProfile.MOBILE_CHROME.ua)
                }
                val body = if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().readText() else null
                conn.disconnect()
                if (body.isNullOrBlank()) null
                else {
                    val root = JSONArray(body)
                    val segments = root.optJSONArray(0) ?: return@runCatching null
                    val sb = StringBuilder()
                    for (j in 0 until segments.length()) {
                        val part = segments.optJSONArray(j)?.optString(0).orEmpty()
                        sb.append(part)
                    }
                    sb.toString()
                }
            }.getOrNull()

            if (!translatedBlock.isNullOrBlank()) {
                translatedAny = true
                val markerRegex = Regex("@@\\s*(\\d+)\\s*@@\\s*(.*?)(?=(?:@@\\s*\\d+\\s*@@)|$)", setOf(RegexOption.DOT_MATCHES_ALL))
                val matches = markerRegex.findAll(translatedBlock).toList()
                if (matches.isNotEmpty()) {
                    for (m in matches) {
                        val localIdx = m.groupValues[1].toIntOrNull() ?: continue
                        val absIdx = start + localIdx
                        if (absIdx in out.indices) {
                            val translatedText = m.groupValues[2].trim().replace(" | ", "\n")
                            if (translatedText.isNotEmpty()) {
                                out[absIdx] = out[absIdx].copy(text = translatedText)
                            }
                        }
                    }
                } else {
                    val lines = translatedBlock.lines().map { it.trim() }.filter { it.isNotEmpty() }
                    slice.indices.forEach { localIdx ->
                        val absIdx = start + localIdx
                        val text = lines.getOrNull(localIdx)?.replace(" | ", "\n")
                        if (!text.isNullOrBlank() && absIdx in out.indices) {
                            out[absIdx] = out[absIdx].copy(text = text)
                        }
                    }
                }
            }
        }
        out.toList() to translatedAny
    }

    fun saveSrtToDownloads(context: Context, title: String, languageName: String, srtContent: String): Uri? {
        val safeTitle = sanitizeMediaTitle(title).replace(Regex("[\\\\/:*?\"<>|]"), "_").take(48).ifBlank { "Video" }
        val safeLang = languageName.replace(Regex("[^A-Za-z0-9_-]+"), "_").trim('_').ifBlank { "Subtitles" }
        val fileName = "${safeTitle}_${safeLang}.srt"
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/x-subrip")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Snagly/Subtitles")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@runCatching null
                resolver.openOutputStream(uri)?.use { it.write(srtContent.toByteArray(Charsets.UTF_8)) }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } else {
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "Snagly/Subtitles"
                ).apply { mkdirs() }
                val file = File(dir, fileName)
                file.writeText(srtContent, Charsets.UTF_8)
                Uri.fromFile(file)
            }
        }.getOrNull()
    }
}
