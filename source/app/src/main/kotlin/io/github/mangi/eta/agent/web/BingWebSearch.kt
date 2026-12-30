package io.github.mangi.eta.agent.web

import java.nio.ByteBuffer
import java.util.Base64
import java.util.Locale
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.Jsoup

/** A single public fallback, only after the builtin primary has a transport failure. */
internal fun builtinSearchWithNetworkFallback(
    primary: () -> SearchPage,
    fallback: () -> SearchPage,
    ensureActive: () -> Unit,
): SearchPage = try {
    primary()
} catch (failure: WebRequestException) {
    if (failure.code !in setOf("WEB_TIMEOUT", "WEB_NETWORK_ERROR")) throw failure
    ensureActive()
    fallback().copy(fallbackFrom = PublicWebSearch.PROVIDER)
}

/** Organic HTML results only. A challenge or unrecognized page is never an empty success. */
internal object BingWebSearch {
    const val PROVIDER = "bing_html"
    private const val ENDPOINT = "https://www.bing.com/search"
    private const val MAX_BLOCKS = 100
    private const val MAX_RESULT_CHARS = 24_000

    fun searchUrl(query: String, maxResults: Int): String {
        // Share the builtin query, encoding and result-count validation.
        PublicWebSearch.searchUrl(query, maxResults)
        val url = requireNotNull(ENDPOINT.toHttpUrlOrNull()).newBuilder()
            .addQueryParameter("q", query.trim())
            .addQueryParameter("count", maxResults.toString())
            .build().toString()
        if (url.length > PublicWebSearch.MAX_URL_CHARS) fail("INVALID_ARGUMENT", "查询编码后的网址超过长度限制")
        return url
    }

    fun parse(
        html: String,
        finalUrl: String,
        maxResults: Int,
        ensureActive: () -> Unit = {},
    ): SearchPage {
        if (maxResults !in 1..10) fail("INVALID_ARGUMENT", "max_results 必须为 1 到 10")
        ensureActive()
        if (html.length > PublicWebSearch.MAX_HTML_CHARS) fail("SEARCH_RESPONSE_TOO_LARGE", "搜索页面超过解析大小限制")
        val base = finalUrl.toHttpUrlOrNull()?.takeIf { isBingHost(it.host) }
            ?: fail("SEARCH_PARSE_FAILED", "搜索响应没有来自预期的搜索站点")
        val document = Jsoup.parse(html, base.toString())
        ensureActive()
        val challengePath = base.encodedPath.lowercase(Locale.ROOT)
        if ("captcha" in challengePath || document.selectFirst(
                "#b_captcha, #captcha, .b_captcha, #challenge-form, #challenge-running",
            ) != null || document.select("form[action], iframe[src]").any {
                val target = it.attr(if (it.tagName() == "form") "action" else "src").lowercase(Locale.ROOT)
                "captcha" in target || "/challenge" in target
            }
        ) fail("SEARCH_CHALLENGE", "搜索站点要求人工验证，未取得搜索结果")
        val headings = (listOf(document.title()) + document.select("h1, .error-title").map { it.text() })
            .map { it.trim().lowercase(Locale.ROOT) }
        if (headings.any { it in setOf("too many requests", "429 too many requests", "rate limit exceeded") }) {
            fail("SEARCH_RATE_LIMITED", "搜索站点暂时限制请求，请稍后重试")
        }
        val blocks = document.select("#b_results > li.b_algo")
        val reasons = linkedSetOf<String>()
        if (blocks.size > MAX_BLOCKS) reasons += "scan_limit"
        val results = mutableListOf<SearchResult>()
        val seen = hashSetOf<String>()
        var skipped = 0
        var chars = 0
        for (block in blocks.take(MAX_BLOCKS)) {
            ensureActive()
            // Mobile Bing also wraps h2 in the result link instead of placing
            // the link inside h2. Keep selection tied to the organic heading.
            val anchor = block.selectFirst("h2 a[href]")
                ?: block.selectFirst(".b_algoheader > a[href]:has(> h2)")
            val url = anchor?.attr("href")?.let { resultUrl(it, base) }
            val rawTitle = (anchor?.selectFirst("h2")?.text() ?: anchor?.text()).orEmpty().trim()
            if (url == null || rawTitle.isBlank()) {
                skipped++
                reasons += "invalid_result"
                continue
            }
            if (!seen.add(url)) continue
            if (results.size >= maxResults) {
                reasons += "result_limit"
                continue
            }
            val rawSnippet = block.selectFirst(".b_caption p, .b_snippet, p")?.text().orEmpty().trim()
            val title = takeCompleteCharacters(rawTitle, 512)
            val snippet = takeCompleteCharacters(rawSnippet, 1_200)
            if (title.length != rawTitle.length || snippet.length != rawSnippet.length) reasons += "text_limit"
            val cost = title.length + snippet.length + url.length
            if (chars + cost > MAX_RESULT_CHARS) {
                reasons += "output_limit"
                continue
            }
            results += SearchResult(title, url, snippet)
            chars += cost
        }
        if (results.isEmpty()) {
            val notice = document.selectFirst("#b_results .b_no")?.text().orEmpty().trim()
            val normalized = notice.lowercase(Locale.ROOT)
            val explicitEmpty = normalized.startsWith("there are no results for") ||
                normalized.startsWith("no results found for") ||
                (notice.startsWith("没有与") && "相关的结果" in notice) ||
                (notice.startsWith("找不到与") && "相关" in notice)
            if (blocks.isNotEmpty() || !explicitEmpty) fail("SEARCH_PARSE_FAILED", "未识别到搜索结果或明确的无结果提示，页面结构可能已变化")
        }
        ensureActive()
        return SearchPage(PROVIDER, base.toString(), results, reasons.isNotEmpty(),
            limitReasons = reasons.toList(), skippedResults = skipped)
    }

    private fun resultUrl(href: String, base: HttpUrl): String? {
        if (href.isBlank() || href.length > PublicWebSearch.MAX_URL_CHARS || href.any { it.isISOControl() }) return null
        val resolved = base.resolve(href) ?: return null
        val candidate = if (isBingHost(resolved.host) && resolved.encodedPath.trimEnd('/') == "/ck/a") {
            val encoded = resolved.queryParameter("u") ?: return null
            val target = if (encoded.startsWith("a1")) {
                runCatching {
                    val bytes = Base64.getUrlDecoder().decode(encoded.substring(2))
                    Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
                }.getOrNull() ?: return null
            } else encoded
            if (target.length > PublicWebSearch.MAX_URL_CHARS || target.any { it.isISOControl() }) return null
            target.toHttpUrlOrNull() ?: return null
        } else resolved
        if (candidate.username.isNotEmpty() || candidate.password.isNotEmpty()) return null
        if (isBingHost(candidate.host) && (candidate.encodedPath.startsWith("/ck/") ||
                candidate.encodedPath.startsWith("/aclick") || candidate.encodedPath.trimEnd('/') == "/search")) return null
        return candidate.toString().takeIf { it.length <= PublicWebSearch.MAX_URL_CHARS }
    }

    private fun isBingHost(host: String) = host == "bing.com" || host.endsWith(".bing.com")
    private fun fail(code: String, message: String): Nothing = throw WebSearchException(code, message)
}
