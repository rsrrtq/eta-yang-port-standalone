package io.github.mangi.eta.ui.app

import android.content.Context

/**
 * Per-conversation input drafts persisted outside Room.
 *
 * The chat input keeps ordinary typing in a local TextFieldState to avoid recomposing
 * the message list on every character. Without this store, switching conversations or
 * losing the process discards that local text. Drafts are removed when the input is
 * cleared or submitted; no message history is modified here.
 */
internal object ChatDraftStore {
    internal const val FILE_NAME = "eta_chat_drafts"
    internal const val MAX_DRAFTS = 500
    const val NEW_CONVERSATION_KEY = "__new__"

    fun load(context: Context, conversationId: String): String {
        if (conversationId.isBlank()) return ""
        return runCatching { prefs(context).getString(conversationId, null) }
            .getOrNull()
            .orEmpty()
    }

    fun save(context: Context, conversationId: String, text: String) {
        if (conversationId.isBlank()) return
        runCatching {
            val prefs = prefs(context)
            if (text.isEmpty()) {
                prefs.edit().remove(conversationId).apply()
                return
            }
            val editor = prefs.edit().putString(conversationId, text)
            val keys = prefs.all.keys.filter { it != conversationId }
            if (keys.size >= MAX_DRAFTS) {
                keys.sorted().take(keys.size - MAX_DRAFTS + 1).forEach(editor::remove)
            }
            editor.apply()
        }
    }

    fun clear(context: Context, conversationId: String) = save(context, conversationId, "")

    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
}
