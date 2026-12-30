package io.github.mangi.eta.ui.app

import android.content.Context
import android.app.Application
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [27], application = Application::class)
class ChatDraftStoreTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        prefs().edit().clear().commit()
    }

    @After
    fun tearDown() {
        prefs().edit().clear().commit()
    }

    @Test
    fun draftIsPersistedPerConversationAndClearedWhenEmptied() {
        ChatDraftStore.save(context, "conversation-a", "还没发出去的文字")
        ChatDraftStore.save(context, "conversation-b", "另一段草稿")

        assertEquals("还没发出去的文字", ChatDraftStore.load(context, "conversation-a"))
        assertEquals("另一段草稿", ChatDraftStore.load(context, "conversation-b"))

        ChatDraftStore.clear(context, "conversation-a")
        assertEquals("", ChatDraftStore.load(context, "conversation-a"))
        assertEquals("另一段草稿", ChatDraftStore.load(context, "conversation-b"))
        assertFalse(prefs().contains("conversation-a"))
    }

    @Test
    fun newConversationDraftUsesDedicatedKeyAndBlankKeysAreIgnored() {
        ChatDraftStore.save(context, ChatDraftStore.NEW_CONVERSATION_KEY, "新会话草稿")
        ChatDraftStore.save(context, "", "不应写入")
        ChatDraftStore.save(context, "   ", "不应写入")

        assertEquals("新会话草稿", ChatDraftStore.load(context, ChatDraftStore.NEW_CONVERSATION_KEY))
        assertEquals("", ChatDraftStore.load(context, ""))
        assertEquals(1, prefs().all.size)
        assertTrue(prefs().contains(ChatDraftStore.NEW_CONVERSATION_KEY))
    }

    @Test
    fun oldDraftIsEvictedWhenStoreExceedsLimit() {
        repeat(ChatDraftStore.MAX_DRAFTS) { index ->
            ChatDraftStore.save(context, "conversation-$index", "draft-$index")
        }
        ChatDraftStore.save(context, "conversation-latest", "latest")

        assertEquals(ChatDraftStore.MAX_DRAFTS, prefs().all.size)
        assertEquals("latest", ChatDraftStore.load(context, "conversation-latest"))
        assertEquals("", ChatDraftStore.load(context, "conversation-0"))
    }

    private fun prefs() = context.getSharedPreferences(ChatDraftStore.FILE_NAME, Context.MODE_PRIVATE)
}
