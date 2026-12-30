package io.github.mangi.eta.agent.web

import java.util.Base64
import org.junit.Assert.*
import org.junit.Test

class BuiltinSearchFallbackTest {
    private val finalUrl = "https://cn.bing.com/search?q=android"
    private val target = "https://example.org/guide?x=1"

    private fun fixture(name: String): String = checkNotNull(javaClass.getResourceAsStream("/web/bing-fallback/$name"))
        .bufferedReader(Charsets.UTF_8).use { it.readText() }

    private fun organic(): String = fixture("organic.html").replace(
        "__BING_TARGET__", "a1" + Base64.getUrlEncoder().withoutPadding().encodeToString(target.toByteArray(Charsets.UTF_8)),
    )

    @Test fun readsOriginalUrlsAndSnippetsAndSkipsAdsCredentialsAndDuplicates() {
        val page = BingWebSearch.parse(organic(), finalUrl, 5)
        assertEquals("bing_html", page.provider)
        assertEquals(listOf("https://developer.android.com/about/versions/oreo/", target), page.results.map { it.url })
        assertEquals("Original developer documentation.", page.results.first().snippet)
        assertEquals(1, page.skippedResults)
    }

    @Test fun enforcesResultLimitAndRejectsMalformedRedirectTargets() {
        val limited = BingWebSearch.parse(organic(), finalUrl, 1)
        assertEquals(1, limited.results.size)
        assertTrue("result_limit" in limited.limitReasons)
        val malformed = organic().replace("a1" + Base64.getUrlEncoder().withoutPadding().encodeToString(target.toByteArray(Charsets.UTF_8)), "a1%%%")
        assertEquals(1, BingWebSearch.parse(malformed, finalUrl, 5).results.size)
    }

    @Test fun readsMobileBingHeadingWrappedInOriginalResultLink() {
        val page = BingWebSearch.parse(
            fixture("mobile-wrapped-heading.html"),
            "https://cn.bing.com/search?q=Android%20developer%20documentation&count=1",
            1,
        )
        assertEquals(1, page.results.size)
        assertEquals("https://developer.android.google.cn/?hl=zh-cn", page.results.single().url)
        assertEquals("Android 移动应用开发者工具 - Android Developers", page.results.single().title)
        assertTrue(page.results.single().snippet.startsWith("Discover the latest app development tools"))
        assertEquals(0, page.skippedResults)
        assertTrue("result_limit" in page.limitReasons)
    }

    @Test fun challengeAndErrorAndUnknownEmptyPagesNeverBecomeEmptySuccess() {
        assertEquals("SEARCH_CHALLENGE", assertThrows(WebSearchException::class.java) {
            BingWebSearch.parse(fixture("challenge.html"), finalUrl, 5)
        }.code)
        for (html in listOf(fixture("error.html"), "<html><title>Bing</title></html>")) {
            assertEquals("SEARCH_PARSE_FAILED", assertThrows(WebSearchException::class.java) {
                BingWebSearch.parse(html, finalUrl, 5)
            }.code)
        }
        assertEquals(0, BingWebSearch.parse(fixture("empty.html"), finalUrl, 5).results.size)
        assertThrows(WebSearchException::class.java) { BingWebSearch.parse(organic(), "https://example.org/", 5) }
    }

    @Test fun fallsBackOnlyForTransportFailuresAndRecordsThePrimaryProvider() {
        for (code in listOf("WEB_TIMEOUT", "WEB_NETWORK_ERROR")) {
            var calls = 0
            val page = builtinSearchWithNetworkFallback(
                primary = { throw WebRequestException(code, "failed") },
                fallback = { calls++; BingWebSearch.parse(organic(), finalUrl, 5) },
                ensureActive = {},
            )
            assertEquals(1, calls)
            assertEquals("bing_html", page.provider)
            assertEquals("duckduckgo_html", page.fallbackFrom)
        }
        for (code in listOf("WEB_CANCELLED", "SEARCH_CHALLENGE", "SEARCH_RATE_LIMITED", "WEB_HTTP_ERROR", "WEB_ACCESS_DENIED")) {
            var calls = 0
            assertThrows(WebRequestException::class.java) {
                builtinSearchWithNetworkFallback(
                    primary = { throw WebRequestException(code, "failed") },
                    fallback = { calls++; error("unexpected fallback") },
                    ensureActive = {},
                )
            }
            assertEquals(0, calls)
        }
    }

    @Test fun successfulPrimaryAndCancellationDoNotStartFallbackAndFallbackFailureStaysFailure() {
        val primary = SearchPage("duckduckgo_html", "https://html.duckduckgo.com/html/", emptyList(), false)
        assertSame(primary, builtinSearchWithNetworkFallback({ primary }, { error("unexpected fallback") }, {}))
        assertEquals("WEB_CANCELLED", assertThrows(WebRequestException::class.java) {
            builtinSearchWithNetworkFallback(
                { throw WebRequestException("WEB_TIMEOUT", "failed") },
                { error("unexpected fallback") },
                { throw WebRequestException("WEB_CANCELLED", "cancelled") },
            )
        }.code)
        assertEquals("WEB_TIMEOUT", assertThrows(WebRequestException::class.java) {
            builtinSearchWithNetworkFallback(
                { throw WebRequestException("WEB_NETWORK_ERROR", "failed") },
                { throw WebRequestException("WEB_TIMEOUT", "fallback failed") },
                {},
            )
        }.code)
    }

    @Test fun sharesBuiltinArgumentLimits() {
        assertTrue(BingWebSearch.searchUrl("android 8.1", 2).contains("q=android%208.1"))
        assertThrows(WebSearchException::class.java) { BingWebSearch.searchUrl(" ", 5) }
        assertThrows(WebSearchException::class.java) { BingWebSearch.searchUrl("android", 11) }
    }
}
