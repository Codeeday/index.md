package com.example.data

import android.util.Log
import com.example.data.catalog.SecurityArticle
import com.example.data.catalog.SecurityCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class SecurityNewsRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()
) {
    private val feedSources = listOf(
        FeedSource("CISA Advisories", "https://www.cisa.gov/cybersecurity-advisories/all.xml", "Advisory", 35),
        FeedSource("The Hacker News", "https://feeds.feedburner.com/TheHackersNews", "Threat News", 30)
    )

    suspend fun fetchArticles(): NewsFetchResult = withContext(Dispatchers.IO) {
        val liveArticles = mutableListOf<SecurityArticle>()
        for (source in feedSources) {
            try {
                val request = Request.Builder()
                    .url(source.url)
                    .header("User-Agent", "ShieldPulse-Android/1.0")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val xml = response.body?.string().orEmpty()
                        if (xml.isNotBlank()) {
                            liveArticles.addAll(parseRssXml(xml, source))
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w("SecurityNewsRepo", "Failed fetching ${source.name}: ${e.message}")
            }
        }

        val combined = if (liveArticles.isNotEmpty()) {
            (liveArticles.distinctBy { it.id }.take(10) + SecurityCatalog.fallbackBriefings)
                .distinctBy { it.id }
        } else {
            SecurityCatalog.fallbackBriefings
        }

        NewsFetchResult(
            articles = combined,
            isLiveFeedActive = liveArticles.isNotEmpty()
        )
    }

    private fun parseRssXml(xml: String, source: FeedSource): List<SecurityArticle> {
        val articles = mutableListOf<SecurityArticle>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var eventType = parser.eventType
        var insideItem = false
        var title = ""
        var link = ""
        var description = ""
        var pubDate = ""

        while (eventType != XmlPullParser.END_DOCUMENT && articles.size < 6) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name?.lowercase().orEmpty()
                    if (tag == "item" || tag == "entry") {
                        insideItem = true
                        title = ""
                        link = ""
                        description = ""
                        pubDate = ""
                    } else if (insideItem) {
                        when (tag) {
                            "title" -> title = parser.nextText().trim()
                            "link" -> {
                                val href = parser.getAttributeValue(null, "href")
                                link = if (!href.isNullOrBlank()) href else parser.nextText().trim()
                            }
                            "description", "summary" -> description = stripHtml(parser.nextText()).trim()
                            "pubdate", "updated", "published" -> pubDate = parser.nextText().trim().take(16)
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name?.lowercase().orEmpty()
                    if ((tag == "item" || tag == "entry") && insideItem) {
                        insideItem = false
                        if (title.isNotBlank()) {
                            val cleanSummary = if (description.length > 180) {
                                description.take(177).trimEnd() + "..."
                            } else if (description.isBlank()) {
                                "Tap to review this security advisory and earn ${source.points} points."
                            } else {
                                description
                            }
                            val fullBody = buildString {
                                append(if (description.isNotBlank()) description else title)
                                append("\n\nSource: ")
                                append(source.name)
                                if (pubDate.isNotBlank()) {
                                    append(" • Published ")
                                    append(pubDate)
                                }
                                append("\n\nSecurity Takeaway: Check if your devices, browsers, or accounts rely on affected software and verify automatic updates are enabled.")
                            }
                            articles.add(
                                SecurityArticle(
                                    id = "rss_${shortHash(link.ifBlank { title })}",
                                    title = title,
                                    summary = cleanSummary,
                                    body = fullBody,
                                    source = source.name,
                                    publishedLabel = pubDate.ifBlank { "Live Feed" },
                                    readMinutes = 3,
                                    bonusPoints = source.points,
                                    category = source.category,
                                    url = link.ifBlank { source.url }
                                )
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return articles
    }

    private fun stripHtml(raw: String): String {
        return raw
            .replace(Regex("<[^>]*>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("\\s+"), " ")
    }

    private fun shortHash(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.take(6).joinToString("") { "%02x".format(it) }
    }

    private data class FeedSource(
        val name: String,
        val url: String,
        val category: String,
        val points: Int
    )
}

data class NewsFetchResult(
    val articles: List<SecurityArticle>,
    val isLiveFeedActive: Boolean
)
