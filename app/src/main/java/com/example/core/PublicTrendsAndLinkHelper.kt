package com.example.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class LiveTrendSignal(
    val title: String,
    val traffic: String,
    val relatedNews: String
)

data class LiveTrendFeedResult(
    val isLiveAvailable: Boolean,
    val sourceLabel: String,
    val statusNotice: String,
    val signals: List<LiveTrendSignal>
)

data class PublicLinkMetadata(
    val url: String,
    val platform: String,
    val isPublicMetadataFetched: Boolean,
    val title: String,
    val author: String,
    val description: String,
    val statusNotice: String
)

object PublicTrendsAndLinkHelper {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private fun regionToGeoCode(region: String): String = when (region) {
        "United States" -> "US"
        "United Kingdom" -> "GB"
        "Canada" -> "CA"
        "Australia" -> "AU"
        else -> "US"
    }

    suspend fun fetchGoogleTrendsRss(region: String): LiveTrendFeedResult = withContext(Dispatchers.IO) {
        val geo = regionToGeoCode(region)
        val url = "https://trends.google.com/trending/rss?geo=$geo"
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 15) WarriorStudio/1.0")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext LiveTrendFeedResult(
                        isLiveAvailable = false,
                        sourceLabel = "Google Trends RSS ($geo)",
                        statusNotice = "Live trend feed returned HTTP ${response.code}. Showing AI-synthesized trend intelligence.",
                        signals = emptyList()
                    )
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext LiveTrendFeedResult(
                        isLiveAvailable = false,
                        sourceLabel = "Google Trends RSS ($geo)",
                        statusNotice = "Live trend feed returned empty data. Showing AI-synthesized trend intelligence.",
                        signals = emptyList()
                    )
                }
                val parsed = parseTrendsRssXml(body)
                if (parsed.isEmpty()) {
                    LiveTrendFeedResult(
                        isLiveAvailable = false,
                        sourceLabel = "Google Trends RSS ($geo)",
                        statusNotice = "No live RSS items parsed for $geo. Showing AI-synthesized trend intelligence.",
                        signals = emptyList()
                    )
                } else {
                    LiveTrendFeedResult(
                        isLiveAvailable = true,
                        sourceLabel = "Google Trends Daily RSS ($geo)",
                        statusNotice = "Live search signals loaded from Google Trends RSS ($geo).",
                        signals = parsed.take(12)
                    )
                }
            }
        } catch (e: Exception) {
            LiveTrendFeedResult(
                isLiveAvailable = false,
                sourceLabel = "Google Trends RSS ($geo)",
                statusNotice = "Live trend feed unavailable (${e.localizedMessage ?: "network restriction"}). Using AI-synthesized niche trend analysis.",
                signals = emptyList()
            )
        }
    }

    private fun parseTrendsRssXml(xml: String): List<LiveTrendSignal> {
        val results = mutableListOf<LiveTrendSignal>()
        try {
            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))
            var eventType = parser.eventType
            var insideItem = false
            var currentTag = ""
            var title = ""
            var traffic = ""
            var newsTitle = ""
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        currentTag = parser.name.orEmpty()
                        if (currentTag == "item") {
                            insideItem = true
                            title = ""
                            traffic = ""
                            newsTitle = ""
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (insideItem) {
                            val text = parser.text.orEmpty().trim()
                            if (text.isNotEmpty()) {
                                when {
                                    currentTag == "title" && title.isEmpty() -> title = text
                                    currentTag.endsWith("approx_traffic") -> traffic = text
                                    currentTag.endsWith("news_item_title") && newsTitle.isEmpty() -> newsTitle = text
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "item" && insideItem) {
                            if (title.isNotBlank()) {
                                results.add(
                                    LiveTrendSignal(
                                        title = title,
                                        traffic = traffic.ifBlank { "Trending" },
                                        relatedNews = newsTitle
                                    )
                                )
                            }
                            insideItem = false
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
        } catch (_: Exception) {
        }
        return results
    }

    suspend fun fetchPublicLinkMetadata(rawUrl: String): PublicLinkMetadata = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        val platform = detectPlatform(url)
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return@withContext PublicLinkMetadata(
                url = url,
                platform = platform,
                isPublicMetadataFetched = false,
                title = "",
                author = "",
                description = "",
                statusNotice = "Enter a valid public https:// link to fetch available public metadata."
            )
        }

        // Try legitimate public oEmbed endpoints first for YouTube or TikTok
        val encoded = URLEncoder.encode(url, "UTF-8")
        val oEmbedUrl = when {
            "youtube.com" in url.lowercase() || "youtu.be" in url.lowercase() ->
                "https://www.youtube.com/oembed?url=$encoded&format=json"
            "tiktok.com" in url.lowercase() ->
                "https://www.tiktok.com/oembed?url=$encoded"
            else -> null
        }

        if (oEmbedUrl != null) {
            try {
                val req = Request.Builder()
                    .url(oEmbedUrl)
                    .header("User-Agent", "WarriorStudio/1.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val jsonStr = resp.body?.string().orEmpty()
                        val json = JSONObject(jsonStr)
                        val title = json.optString("title", "")
                        val author = json.optString("author_name", "")
                        if (title.isNotBlank() || author.isNotBlank()) {
                            return@withContext PublicLinkMetadata(
                                url = url,
                                platform = platform,
                                isPublicMetadataFetched = true,
                                title = title,
                                author = author,
                                description = "Public oEmbed metadata retrieved from $platform.",
                                statusNotice = "Public oEmbed metadata retrieved from $platform."
                            )
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        // Fallback: safe public HTML OpenGraph meta read (never bypasses logins/paywalls)
        try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "WarriorStudio/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext PublicLinkMetadata(
                        url = url,
                        platform = platform,
                        isPublicMetadataFetched = false,
                        title = "",
                        author = "",
                        description = "",
                        statusNotice = "$platform public metadata unavailable (HTTP ${resp.code}). AI will analyze the URL structure and your provided context without bypassing platform restrictions."
                    )
                }
                val html = resp.body?.string().orEmpty().take(120_000)
                val ogTitle = extractMetaContent(html, "og:title")
                val ogDesc = extractMetaContent(html, "og:description")
                if (ogTitle.isNotBlank() || ogDesc.isNotBlank()) {
                    return@withContext PublicLinkMetadata(
                        url = url,
                        platform = platform,
                        isPublicMetadataFetched = true,
                        title = ogTitle,
                        author = "",
                        description = ogDesc,
                        statusNotice = "Public OpenGraph metadata retrieved."
                    )
                }
            }
        } catch (_: Exception) {
        }

        PublicLinkMetadata(
            url = url,
            platform = platform,
            isPublicMetadataFetched = false,
            title = "",
            author = "",
            description = "",
            statusNotice = "Live public metadata is restricted by $platform. Paste caption/hook notes below for deeper AI analysis."
        )
    }

    private fun extractMetaContent(html: String, propertyName: String): String {
        val regex = Regex(
            """<meta[^>]+(?:property|name)=["']$propertyName["'][^>]+content=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        return regex.find(html)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }

    fun detectPlatform(url: String): String {
        val lower = url.lowercase()
        return when {
            "tiktok.com" in lower -> "TikTok"
            "instagram.com" in lower -> "Instagram"
            "youtube.com" in lower || "youtu.be" in lower -> "YouTube Shorts"
            "facebook.com" in lower || "fb.watch" in lower -> "Facebook"
            "pinterest.com" in lower || "pin.it" in lower -> "Pinterest"
            else -> "Short-Form Video"
        }
    }
}
