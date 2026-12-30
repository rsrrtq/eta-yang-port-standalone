package io.github.mangi.eta.agent.phone

import java.io.ByteArrayInputStream
import org.junit.Assert.*
import org.junit.Test

class PhoneBridgeCompatibilityTest {
    class LegacyManager {
        fun acquire(authority: String, user: Int, token: Any) = "$authority:$user"
    }
    class ModernManager {
        fun acquire(authority: String, user: Int, token: Any, tag: String) = "$authority:$user:$tag"
    }
    class RejectingProvider {
        var calls = 0
        fun query(caller: String): String { calls++; throw SecurityException("denied") }
    }
    class LegacyProvider {
        fun call(caller: String, method: String, arg: String?, extras: Any) = listOf(caller, method, arg)
        fun applyBatch(caller: String, operations: ArrayList<String>) = listOf(caller, operations.single())
        fun release(authority: String, token: Any) = authority
    }
    class TaggedProvider {
        fun call(caller: String, tag: String?, authority: String, method: String, arg: String?, extras: Any) = listOf(caller, tag, authority, method, arg)
        fun applyBatch(caller: String, tag: String?, authority: String, operations: ArrayList<String>) = listOf(caller, tag, authority, operations.single())
    }

    @Test fun selectsLegacyAndModernBinderSignatures() {
        val token = Any()
        val candidates = listOf(arrayOf("media", 0, token, "Eta"), arrayOf("media", 0, token))
        assertEquals("media:0", ProviderMethodCompatibility.invoke(LegacyManager::class.java, LegacyManager(), "acquire", candidates))
        assertEquals("media:0:Eta", ProviderMethodCompatibility.invoke(ModernManager::class.java, ModernManager(), "acquire", candidates))
    }

    @Test fun neverRetriesAnInvokedProviderFailure() {
        val provider = RejectingProvider()
        assertThrows(SecurityException::class.java) {
            ProviderMethodCompatibility.invoke(RejectingProvider::class.java, provider, "query", listOf(arrayOf("root"), arrayOf("shell")))
        }
        assertEquals(1, provider.calls)
    }

    @Test fun requestInputStopsAtLimitWithoutReadNBytes() {
        val input = ByteArrayInputStream(ByteArray(150000) { 42 })
        assertEquals(131073, readPhoneInput(input, 131073).size)
        assertEquals(150000 - 131073, input.available())
        assertArrayEquals(byteArrayOf(1, 2, 3), readPhoneInput(ByteArrayInputStream(byteArrayOf(1, 2, 3)), 100))
        assertEquals(0, readPhoneInput(ByteArrayInputStream(byteArrayOf()), 100).size)
    }

    @Test fun oldMediaStoreDoesNotRequestAndroid10Columns() {
        for (tool in listOf("search_media", "search_files", "search_audio", "search_recordings")) {
            val old = NativePersonalQueries.sourceForSdk(tool, 27)
            assertFalse(old.columns.contains("relative_path"))
            assertFalse(old.search.contains("relative_path"))
            assertFalse(old.where.orEmpty().contains("relative_path"))
            assertTrue(old.columns.contains("_data"))
            assertTrue(NativePersonalQueries.sourceForSdk(tool, 29).columns.contains("relative_path"))
        }
        assertFalse(NativePersonalQueries.sourceForSdk("search_downloads", 27).columns.contains("local_uri"))
        assertTrue(NativePersonalQueries.sourceForSdk("search_downloads", 27).columns.containsAll(listOf("mimetype", "total_bytes")))
        assertFalse(NativePersonalQueries.sourceForSdk("search_downloads", 27).columns.contains("mime_type"))
    }

    @Test fun callAndBatchKeepAuthorityAndArgumentsInTheirCorrectSlots() {
        val legacy = LegacyProvider()
        val tagged = TaggedProvider()
        val extras = Any()
        val calls = listOf(arrayOf("root", null, "media", "method", "argument", extras), arrayOf("root", "media", "method", "argument", extras), arrayOf("root", "method", "argument", extras))
        assertEquals(listOf("root", "method", "argument"), ProviderMethodCompatibility.invoke(LegacyProvider::class.java, legacy, "call", calls))
        assertEquals(listOf("root", null, "media", "method", "argument"), ProviderMethodCompatibility.invoke(TaggedProvider::class.java, tagged, "call", calls))
        val operations = arrayListOf("operation")
        val batches = listOf(arrayOf("root", null, "media", operations), arrayOf("root", "media", operations), arrayOf("root", operations))
        assertEquals(listOf("root", "operation"), ProviderMethodCompatibility.invoke(LegacyProvider::class.java, legacy, "applyBatch", batches))
        assertEquals(listOf("root", null, "media", "operation"), ProviderMethodCompatibility.invoke(TaggedProvider::class.java, tagged, "applyBatch", batches))
        assertEquals("media", ProviderMethodCompatibility.invoke(LegacyProvider::class.java, legacy, "release", listOf(arrayOf("media", Any(), 0), arrayOf("media", Any()))))
    }
}
