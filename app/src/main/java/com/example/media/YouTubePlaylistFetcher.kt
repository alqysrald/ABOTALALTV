package com.example.media

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.concurrent.TimeUnit

data class YouTubePlaylistVideo(
    val videoId: String,
    val title: String,
    val description: String = "",
    val thumbnailUrl: String = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
    val url: String = "https://www.youtube.com/watch?v=$videoId",
    val position: Int = 0
)

data class YouTubePlaylistFetchResult(
    val playlistId: String,
    val playlistTitle: String = "",
    val videos: List<YouTubePlaylistVideo> = emptyList(),
    val error: String? = null
)

object YouTubePlaylistFetcher {
    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private const val DESKTOP_UA =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    fun extractPlaylistId(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null
        val listMatch = Regex("[?&]list=([A-Za-z0-9_-]{8,})").find(trimmed)
        if (listMatch != null) return listMatch.groupValues[1]
        if (Regex("^(PL|UU|OLAK|FL|LL|RD)[A-Za-z0-9_-]{8,}$").matches(trimmed)) {
            return trimmed
        }
        return null
    }

    fun extractVideoId(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null
        if (Regex("^[A-Za-z0-9_-]{11}$").matches(trimmed)) return trimmed
        val patterns = listOf(
            Regex("(?:youtu\\.be/|youtube\\.com/embed/|youtube\\.com/shorts/|youtube\\.com/live/|youtube-nocookie\\.com/embed/)([A-Za-z0-9_-]{11})"),
            Regex("[?&]v=([A-Za-z0-9_-]{11})")
        )
        for (p in patterns) {
            val m = p.find(trimmed)
            if (m != null) return m.groupValues[1]
        }
        return null
    }

    suspend fun fetchPlaylist(rawUrl: String): YouTubePlaylistFetchResult = withContext(Dispatchers.IO) {
        val playlistId = extractPlaylistId(rawUrl)
            ?: return@withContext YouTubePlaylistFetchResult(
                playlistId = "",
                error = "رابط قائمة تشغيل YouTube غير صالح. تأكد من وجود list= في الرابط."
            )

        val merged = LinkedHashMap<String, YouTubePlaylistVideo>()
        var playlistTitle = ""
        var rssError: String? = null
        var htmlError: String? = null

        // Strategy 1: Parse full playlist HTML (ytInitialData) for full list ordering (>15 videos)
        try {
            val html = httpGet("https://www.youtube.com/playlist?list=$playlistId&hl=ar")
            val parsedHtml = parsePlaylistHtml(html)
            if (parsedHtml.first.isNotBlank()) playlistTitle = parsedHtml.first
            parsedHtml.second.forEach { vid ->
                merged.putIfAbsent(vid.videoId, vid)
            }
        } catch (e: Exception) {
            htmlError = e.localizedMessage ?: "تعذر قراءة صفحة القائمة"
        }

        // Strategy 2: Official YouTube RSS feed (fast, reliable XML fallback for latest 15 videos)
        try {
            val rssXml = httpGet("https://www.youtube.com/feeds/videos.xml?playlist_id=$playlistId")
            val parsedRss = parseRssXml(rssXml)
            if (playlistTitle.isBlank() && parsedRss.first.isNotBlank()) playlistTitle = parsedRss.first
            parsedRss.second.forEach { vid ->
                val existing = merged[vid.videoId]
                if (existing == null) {
                    merged[vid.videoId] = vid
                } else if (existing.description.isBlank() && vid.description.isNotBlank()) {
                    merged[vid.videoId] = existing.copy(description = vid.description)
                }
            }
        } catch (e: Exception) {
            rssError = e.localizedMessage ?: "تعذر قراءة تغذية RSS"
        }

        val finalVideos = merged.values.mapIndexed { idx, v -> v.copy(position = idx + 1) }
        if (finalVideos.isEmpty()) {
            val detail = listOfNotNull(htmlError, rssError).joinToString(" | ")
            return@withContext YouTubePlaylistFetchResult(
                playlistId = playlistId,
                playlistTitle = playlistTitle,
                error = if (detail.isNotBlank()) "تعذر جلب فيديوهات القائمة: $detail"
                else "لم يتم العثور على فيديوهات في هذه القائمة (تأكد أنها عامة وليست خاصة)."
            )
        }
        YouTubePlaylistFetchResult(
            playlistId = playlistId,
            playlistTitle = playlistTitle,
            videos = finalVideos
        )
    }

    private fun httpGet(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .header("Accept-Language", "ar,en-US;q=0.9,en;q=0.8")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            return response.body?.string().orEmpty()
        }
    }

    fun parseRssXml(xmlContent: String): Pair<String, List<YouTubePlaylistVideo>> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xmlContent))

        var feedTitle = ""
        val videos = mutableListOf<YouTubePlaylistVideo>()
        var inEntry = false
        var currentTag = ""
        var currentVideoId = ""
        var currentTitle = ""
        var currentDesc = ""
        var currentThumb = ""

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name ?: ""
                    if (currentTag == "entry") {
                        inEntry = true
                        currentVideoId = ""
                        currentTitle = ""
                        currentDesc = ""
                        currentThumb = ""
                    } else if (inEntry && (currentTag == "media:thumbnail" || currentTag == "thumbnail")) {
                        val urlAttr = parser.getAttributeValue(null, "url").orEmpty()
                        if (urlAttr.isNotBlank()) currentThumb = urlAttr
                    }
                }
                XmlPullParser.TEXT -> {
                    val text = parser.text.orEmpty()
                    if (!inEntry) {
                        if (currentTag == "title" && feedTitle.isBlank()) {
                            feedTitle = text.trim()
                        }
                    } else {
                        when (currentTag) {
                            "yt:videoId", "videoId" -> currentVideoId += text
                            "title" -> currentTitle += text
                            "media:description", "description" -> currentDesc += text
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val endTag = parser.name ?: ""
                    if (endTag == "entry" && inEntry) {
                        val vid = currentVideoId.trim()
                        val title = currentTitle.trim().ifBlank { "فيديو YouTube" }
                        if (vid.isNotBlank()) {
                            videos.add(
                                YouTubePlaylistVideo(
                                    videoId = vid,
                                    title = title,
                                    description = currentDesc.trim(),
                                    thumbnailUrl = currentThumb.ifBlank { "https://i.ytimg.com/vi/$vid/hqdefault.jpg" },
                                    url = "https://www.youtube.com/watch?v=$vid",
                                    position = videos.size + 1
                                )
                            )
                        }
                        inEntry = false
                    }
                    currentTag = ""
                }
            }
            event = parser.next()
        }
        return feedTitle to videos
    }

    fun parsePlaylistHtml(html: String): Pair<String, List<YouTubePlaylistVideo>> {
        val marker = "var ytInitialData = "
        var start = html.indexOf(marker)
        val jsonStr = if (start >= 0) {
            start += marker.length
            extractBalancedJson(html, start)
        } else {
            val altMarker = "ytInitialData = "
            val altStart = html.indexOf(altMarker)
            if (altStart >= 0) extractBalancedJson(html, altStart + altMarker.length) else null
        } ?: return "" to emptyList()

        val root = runCatching { json.parseToJsonElement(jsonStr) }.getOrNull() ?: return "" to emptyList()
        var title = ""
        val videos = mutableListOf<YouTubePlaylistVideo>()
        val seen = mutableSetOf<String>()

        fun walk(el: JsonElement) {
            when (el) {
                is JsonObject -> {
                    val meta = el["metadata"]?.jsonObject?.get("playlistMetadataRenderer")?.jsonObject
                    if (meta != null && title.isBlank()) {
                        title = meta["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    }
                    val renderer = el["playlistVideoRenderer"]?.jsonObject
                    if (renderer != null) {
                        val vid = renderer["videoId"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        if (vid.isNotBlank() && seen.add(vid)) {
                            val t = extractRunsText(renderer["title"])
                                .ifBlank { "حلقة ${videos.size + 1}" }
                            val thumb = renderer["thumbnail"]?.jsonObject
                                ?.get("thumbnails")?.jsonArray?.lastOrNull()
                                ?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                                .orEmpty()
                                .ifBlank { "https://i.ytimg.com/vi/$vid/hqdefault.jpg" }
                            videos.add(
                                YouTubePlaylistVideo(
                                    videoId = vid,
                                    title = t,
                                    thumbnailUrl = thumb,
                                    url = "https://www.youtube.com/watch?v=$vid",
                                    position = videos.size + 1
                                )
                            )
                        }
                    }
                    el.values.forEach { walk(it) }
                }
                is JsonArray -> el.forEach { walk(it) }
                else -> Unit
            }
        }
        walk(root)
        return title to videos
    }

    private fun extractRunsText(el: JsonElement?): String {
        val obj = el?.jsonObject ?: return ""
        obj["simpleText"]?.jsonPrimitive?.contentOrNull?.let { if (it.isNotBlank()) return it }
        val runs = obj["runs"]?.jsonArray ?: return ""
        return runs.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }.joinToString("").trim()
    }

    private fun extractBalancedJson(source: String, startIndex: Int): String? {
        var idx = startIndex
        while (idx < source.length && source[idx].isWhitespace()) idx++
        if (idx >= source.length || source[idx] != '{') return null
        var depth = 0
        var inString = false
        var escape = false
        val begin = idx
        while (idx < source.length) {
            val ch = source[idx]
            if (escape) {
                escape = false
            } else if (ch == '\\' && inString) {
                escape = true
            } else if (ch == '"') {
                inString = !inString
            } else if (!inString) {
                if (ch == '{') depth++
                else if (ch == '}') {
                    depth--
                    if (depth == 0) {
                        return source.substring(begin, idx + 1)
                    }
                }
            }
            idx++
        }
        return null
    }
}
