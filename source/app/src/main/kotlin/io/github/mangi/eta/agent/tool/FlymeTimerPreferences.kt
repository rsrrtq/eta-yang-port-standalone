package io.github.mangi.eta.agent.tool

import android.util.Xml
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser

/** Flyme Clock 7.4.0 TimerObj's default SharedPreferences, verified against its APK. */
internal object FlymeTimerPreferences {
    const val MAX_XML_BYTES = 128 * 1024
    private const val ID = 100100
    private const val SUFFIX = "_100100"
    private val keys = setOf("timer_id", "timer_start_time", "timer_time_left", "timer_original_timet",
        "timer_setup_timet", "timer_state", "timer_label", "delete_after_use", "loop").map { it + SUFFIX }.toSet()
    private val declaration = Regex("<!\\s*(?:DOCTYPE|ENTITY)", RegexOption.IGNORE_CASE)

    fun read(xml: String, elapsedRealtimeMs: Long): JSONObject = try {
        require(xml.toByteArray(Charsets.UTF_8).size <= MAX_XML_BYTES)
        require(!declaration.containsMatchIn(xml))
        val values = parse(xml)
        val present = values.keys.intersect(keys)
        if (present.isEmpty()) success(JSONArray())
        else {
            require(present == keys)
            fun integer(name: String): Long {
                val entry = requireNotNull(values[name + SUFFIX])
                require(entry.first == if (name == "timer_id" || name == "timer_state") "int" else "long")
                return requireNotNull(entry.second.toLongOrNull())
            }
            fun boolean(name: String): Boolean {
                val entry = requireNotNull(values[name + SUFFIX])
                require(entry.first == "boolean" && entry.second in setOf("true", "false"))
                return entry.second == "true"
            }
            require(integer("timer_id") == ID.toLong())
            val state = integer("timer_state")
            val start = integer("timer_start_time")
            val savedRemaining = integer("timer_time_left")
            val total = integer("timer_original_timet")
            val duration = integer("timer_setup_timet")
            val label = requireNotNull(values["timer_label$SUFFIX"]).also { require(it.first == "string") }.second
            val deleteAfterUse = boolean("delete_after_use")
            val loop = boolean("loop")
            require(start >= 0 && total > 0 && duration > 0 && total >= duration && elapsedRealtimeMs >= 0)
            require(savedRemaining <= total)
            when (state) {
                4L, 5L, 6L -> success(JSONArray())
                1L, 2L, 3L -> {
                    if (state != 2L && elapsedRealtimeMs < start) {
                        failure("CLOCK_TIMER_CLOCK_RESET", "计时器单调时钟与当前启动周期不一致，无法可靠计算剩余时间")
                    } else {
                        require(state != 2L || savedRemaining >= 0)
                        val remaining = when (state) {
                            2L -> savedRemaining
                            3L -> 0L
                            else -> (total - (elapsedRealtimeMs - start)).coerceAtLeast(0L)
                        }
                        val item = JSONObject().put("_id", ID).put("state", state)
                            .put("status", when (state) { 1L -> "running"; 2L -> "paused"; else -> "times_up" })
                            .put("description", label).put("duration_ms", duration)
                            .put("accumulated_duration_ms", total).put("remaining_ms", remaining)
                            .put("start_elapsed_realtime_ms", start).put("time_basis", "elapsed_realtime")
                            .put("loop", loop).put("delete_after_use", deleteAfterUse)
                        success(JSONArray().put(item))
                    }
                }
                else -> failure("CLOCK_TIMER_STATE_UNSUPPORTED", "当前计时器状态不在已验证的 Flyme 7.4.0 状态范围内")
            }
        }
    } catch (_: Exception) {
        failure("CLOCK_TIMER_PREFERENCES_INVALID", "计时器偏好结构不完整或数据无效，无法判断活动计时器")
    }

    private fun success(items: JSONArray) = JSONObject().put("ok", true).put("tool", "list_active_timers")
        .put("source", "meizu_flyme_alarmclock_7.4.0_preferences").put("items", items)
        .put("count", items.length()).put("truncated", false)

    private fun failure(code: String, message: String) = JSONObject().put("ok", false).put("code", code).put("message", message)

    private fun parse(xml: String): Map<String, Pair<String, String>> {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
            setInput(xml.reader())
        }
        require(parser.nextTag() == XmlPullParser.START_TAG && parser.name == "map" && parser.attributeCount == 0)
        val values = mutableMapOf<String, Pair<String, String>>()
        var entries = 0
        while (parser.nextTag() == XmlPullParser.START_TAG) {
            require(++entries <= 4096 && parser.depth == 2)
            val tag = parser.name
            val name = requireNotNull(parser.getAttributeValue(null, "name"))
            require(name !in values)
            // A different timer slot would mean this version's fixed-slot schema no longer applies.
            require(!Regex("(?:timer_(?:id|start_time|time_left|original_timet|setup_timet|state|label)|delete_after_use|loop)_\\d+").matches(name) || name in keys)
            if (name in keys) {
                val value = if (tag == "string") {
                    require(parser.attributeCount == 1)
                    parser.nextText()
                } else {
                    require(tag in setOf("int", "long", "boolean") && parser.attributeCount == 2)
                    val value = requireNotNull(parser.getAttributeValue(null, "value"))
                    require(parser.nextText().isEmpty())
                    value
                }
                values[name] = tag to value
            } else {
                // Unrelated clock preferences may include sets; inspect their structure, never return values.
                while (true) {
                    val event = parser.next()
                    require(event != XmlPullParser.END_DOCUMENT && event != XmlPullParser.DOCDECL && parser.depth <= 8)
                    if (event == XmlPullParser.END_TAG && parser.depth == 2) break
                }
                values[name] = "ignored" to ""
            }
        }
        require(parser.eventType == XmlPullParser.END_TAG && parser.depth == 1 && parser.name == "map")
        // Android SharedPreferences writes a trailing line break after </map>.
        // nextTag() cannot be used here: it throws when the next event is END_DOCUMENT.
        while (true) {
            when (parser.next()) {
                XmlPullParser.END_DOCUMENT -> break
                XmlPullParser.TEXT -> require(parser.text.all { it == ' ' || it == '\t' || it == '\r' || it == '\n' })
                XmlPullParser.COMMENT, XmlPullParser.PROCESSING_INSTRUCTION -> Unit
                else -> error("Unexpected content after preferences root")
            }
        }
        return values
    }
}
