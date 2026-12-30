package io.github.mangi.eta.agent.phone

import android.content.ContentProviderOperation
import android.content.ContentProviderResult
import android.content.ContentValues
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [27, 36])
class NativeDownloadsCompatibilityTest {
    private class Downloads(private val titles: List<String>) : PhoneProviderAccess {
        override val callerPackage = "root"
        var selection: String? = null
        var selectionArgs: Array<String>? = null
        override fun query(uri: Uri, columns: Array<String>, selection: String?, args: Array<String>?, sort: String?): MatrixCursor {
            this.selection = selection
            selectionArgs = args
            require("LIKE" !in selection.orEmpty() && "ESCAPE" !in selection.orEmpty())
            require("mime_type" !in columns && "total_size" !in columns && "local_uri" !in columns)
            return MatrixCursor(columns).also { cursor ->
                if (selection != "_id < ?") titles.forEachIndexed { index, title ->
                    cursor.addRow(columns.map<String, Any?> { column -> when (column) {
                        "_id" -> index + 1
                        "title" -> title
                        "description" -> ""
                        "mimetype" -> "text/plain"
                        "total_bytes" -> 123
                        "_data" -> "/storage/emulated/0/Download/test.txt"
                        else -> 0
                    } }.toTypedArray())
                }
            }
        }
        override fun insert(uri: Uri, values: ContentValues): Uri? = error("unexpected write")
        override fun delete(uri: Uri, selection: String?, args: Array<String>?): Int = error("unexpected write")
        override fun call(uri: Uri, method: String, arg: String?, extras: Bundle): Bundle? = error("unexpected call")
        override fun applyBatch(authority: String, operations: ArrayList<ContentProviderOperation>): Array<ContentProviderResult> = error("unexpected write")
    }

    @Test fun keywordFilteringUsesBoundedSourceOffsetsAndPreservesOutputFields() {
        val provider = Downloads(listOf("other", "wanted A", "other", "wanted B"))
        val queries = NativePersonalQueries(provider, 0)
        val args = JSONObject().put("query", "wanted").put("limit", 1)
        val first = queries.execute("search_downloads", args)
        assertTrue(first.getBoolean("ok"))
        assertEquals(1, first.getInt("count"))
        assertEquals(3, first.getInt("next_offset"))
        val row = first.getJSONArray("items").getJSONObject(0)
        assertEquals("text/plain", row.getString("mime_type"))
        assertEquals("123", row.getString("total_size"))
        assertTrue(row.getString("local_uri").startsWith("file:///"))
        val second = queries.execute("search_downloads", args.put("offset", first.getInt("next_offset")))
        assertEquals("4", second.getJSONArray("items").getJSONObject(0).getString("_id"))
        assertFalse(second.getBoolean("has_more"))
    }

    @Test fun scanLimitDoesNotHideUnvisitedMatchesOrClaimTheSearchIsComplete() {
        val queries = NativePersonalQueries(Downloads(List(1000) { "other" } + "wanted"), 0)
        val args = JSONObject().put("query", "wanted").put("limit", 1)
        val first = queries.execute("search_downloads", args)
        assertEquals(0, first.getInt("count"))
        assertTrue(first.getBoolean("has_more"))
        assertTrue(first.getBoolean("truncated"))
        assertEquals(1000, first.getInt("next_offset"))
        val next = queries.execute("search_downloads", args.put("offset", 1000))
        assertEquals(1, next.getInt("count"))
        assertFalse(next.getBoolean("has_more"))
    }

    @Test fun percentAndUnderscoreRemainLiteralAndProbeNeverReadsRows() {
        val provider = Downloads(listOf("100%_Download"))
        val queries = NativePersonalQueries(provider, 0)
        assertEquals(1, queries.execute("search_downloads", JSONObject().put("query", "%_dOwn")).getInt("count"))
        assertTrue(queries.probe("search_downloads"))
        assertEquals("_id < ?", provider.selection)
        assertArrayEquals(arrayOf("0"), provider.selectionArgs)
    }
}
