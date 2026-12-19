package com.example.data

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetAddress
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val TAG = "WebSearchService"
private const val MAX_RESPONSE_BYTES = 260_000
private const val MAX_PAGE_TEXT_CHARS = 2200

class WebSearchService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private val urlRegex = Regex("""https://[^\s<>"'\)\]]+""")
    private val htmlTagRegex = Regex("""<[^>]+>""")
    private val scriptStyleRegex = Regex("""<(script|style|noscript)[^>]*>.*?</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val whitespaceRegex = Regex("""\s+""")

    fun extractFirstHttpsUrl(text: String): String? = urlRegex.find(text)?.value?.trimEnd('.', ',', '،', '؛', ':')

    fun isSafePublicHttpsUrl(rawUrl: String): Boolean {
        val uri = try {
            URI(rawUrl.trim())
        } catch (_: Exception) {
            return false
        }
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase() ?: return false
        if (host.isBlank() || host == "localhost" || host.endsWith(".local")) return false
        return try {
            val addr = InetAddress.getByName(host)
            !addr.isLoopbackAddress && !addr.isSiteLocalAddress && !addr.isLinkLocalAddress && !addr.isAnyLocalAddress
        } catch (_: Exception) {
            // Allow DNS resolution failures to surface naturally as fetch errors later if needed.
            !host.startsWith("127.") && !host.startsWith("10.") && !host.startsWith("192.168.")
        }
    }

    suspend fun searchLive(query: String, directUrl: String? = null): List<WebSource> = coroutineScope {
        val cleanedQuery = query.replace(urlRegex, "").trim().ifBlank { query.trim() }
        val hasArabic = cleanedQuery.any { it in '\u0600'..'\u06FF' }

        val urlJob = directUrl?.takeIf { it.isNotBlank() }?.let { url ->
            async { fetchUrlContent(url) }
        }
        val wikiPrimaryJob = async { searchWikipedia(cleanedQuery, if (hasArabic) "ar" else "en", limit = 3) }
        val wikiSecondaryJob = async {
            if (hasArabic) searchWikipedia(cleanedQuery, "en", limit = 2) else emptyList()
        }
        val ddgJob = async { searchDuckDuckGo(cleanedQuery) }

        val results = mutableListOf<WebSource>()
        urlJob?.await()?.let { results.add(it) }
        results.addAll(wikiPrimaryJob.await())
        results.addAll(wikiSecondaryJob.await())
        results.addAll(ddgJob.await())

        results.distinctBy { it.url }.take(6)
    }

    suspend fun fetchUrlContent(rawUrl: String): WebSource? = withContext(Dispatchers.IO) {
        if (!isSafePublicHttpsUrl(rawUrl)) {
            Log.w(TAG, "Blocked unsafe URL: $rawUrl")
            return@withContext null
        }
        try {
            val request = Request.Builder()
                .url(rawUrl.trim())
                .header("User-Agent", "MadarAI/1.0 (Android Knowledge Verifier)")
                .header("Accept", "text/html,text/plain;q=0.9,*/*;q=0.5")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body ?: return@withContext null
                val source = body.source()
                source.request(MAX_RESPONSE_BYTES.toLong())
                val rawBytes = source.buffer.snapshot(minOf(source.buffer.size.toInt(), MAX_RESPONSE_BYTES)).utf8()

                val titleMatch = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    .find(rawBytes)?.groupValues?.getOrNull(1)
                val title = decodeHtmlEntities(stripHtml(titleMatch.orEmpty())).ifBlank {
                    URI(rawUrl).host ?: "رابط مباشر"
                }.take(120)

                val cleaned = decodeHtmlEntities(stripHtml(rawBytes)).take(MAX_PAGE_TEXT_CHARS)
                if (cleaned.length < 30) return@withContext null

                WebSource(
                    title = title,
                    snippet = cleaned,
                    url = rawUrl.trim(),
                    origin = "رابط مباشر"
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed fetching direct URL: $rawUrl", e)
            null
        }
    }

    private suspend fun searchWikipedia(query: String, lang: String, limit: Int): List<WebSource> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()
            try {
                val encoded = URLEncoder.encode(query.take(160), "UTF-8")
                val url = "https://$lang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&srlimit=$limit&format=json&utf8=1"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "MadarAI/1.0 (Android Knowledge Verifier)")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val jsonText = response.body?.string() ?: return@withContext emptyList()
                    val searchArray = JSONObject(jsonText)
                        .optJSONObject("query")
                        ?.optJSONArray("search") ?: return@withContext emptyList()

                    buildList {
                        for (i in 0 until searchArray.length()) {
                            val item = searchArray.optJSONObject(i) ?: continue
                            val title = item.optString("title").trim()
                            val snippet = decodeHtmlEntities(stripHtml(item.optString("snippet"))).trim()
                            if (title.isBlank() || snippet.isBlank()) continue
                            val articleUrl = "https://$lang.wikipedia.org/wiki/" +
                                URLEncoder.encode(title.replace(" ", "_"), "UTF-8").replace("+", "%20")
                            add(
                                WebSource(
                                    title = title,
                                    snippet = snippet,
                                    url = articleUrl,
                                    origin = if (lang == "ar") "ويكيبيديا العربية" else "Wikipedia EN"
                                )
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Wikipedia ($lang) lookup failed for '$query'", e)
                emptyList()
            }
        }

    private suspend fun searchDuckDuckGo(query: String): List<WebSource> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()
            try {
                val encoded = URLEncoder.encode(query.take(160), "UTF-8")
                val url = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "MadarAI/1.0 (Android Knowledge Verifier)")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val jsonText = response.body?.string() ?: return@withContext emptyList()
                    val root = JSONObject(jsonText)
                    val out = mutableListOf<WebSource>()

                    val abstractText = root.optString("AbstractText").trim()
                    val abstractUrl = root.optString("AbstractURL").trim()
                    val heading = root.optString("Heading").trim()
                    if (abstractText.isNotBlank() && abstractUrl.startsWith("https://")) {
                        out.add(
                            WebSource(
                                title = heading.ifBlank { "DuckDuckGo" },
                                snippet = abstractText.take(600),
                                url = abstractUrl,
                                origin = "DuckDuckGo"
                            )
                        )
                    }

                    val topics = root.optJSONArray("RelatedTopics")
                    if (topics != null) {
                        for (i in 0 until topics.length()) {
                            if (out.size >= 2) break
                            val topic = topics.optJSONObject(i) ?: continue
                            val text = topic.optString("Text").trim()
                            val firstUrl = topic.optString("FirstURL").trim()
                            if (text.isNotBlank() && firstUrl.startsWith("https://")) {
                                out.add(
                                    WebSource(
                                        title = text.substringBefore(" - ").take(90),
                                        snippet = text.take(400),
                                        url = firstUrl,
                                        origin = "DuckDuckGo"
                                    )
                                )
                            }
                        }
                    }
                    out
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "DuckDuckGo lookup failed for '$query'", e)
                emptyList()
            }
        }

    private fun stripHtml(raw: String): String =
        raw.replace(scriptStyleRegex, " ")
            .replace(htmlTagRegex, " ")
            .replace(whitespaceRegex, " ")
            .trim()

    private fun decodeHtmlEntities(text: String): String =
        text.replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace("&#x27;", "'")
}
