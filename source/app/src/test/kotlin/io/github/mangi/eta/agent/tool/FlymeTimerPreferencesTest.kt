package io.github.mangi.eta.agent.tool

import android.app.Application
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [27], application = Application::class)
class FlymeTimerPreferencesTest {
    private fun xml(state: Int = 1, start: Long = 10_000, remaining: Long = 50_000,
        total: Long = 60_000, duration: Long = 60_000, id: Int = 100100): String = """
        <?xml version='1.0' encoding='utf-8' standalone='yes' ?>
        <map>
          <int name="timer_id_100100" value="$id" />
          <long name="timer_start_time_100100" value="$start" />
          <long name="timer_time_left_100100" value="$remaining" />
          <long name="timer_original_timet_100100" value="$total" />
          <long name="timer_setup_timet_100100" value="$duration" />
          <int name="timer_state_100100" value="$state" />
          <string name="timer_label_100100">synthetic &amp; timer</string>
          <boolean name="delete_after_use_100100" value="true" />
          <boolean name="loop_100100" value="false" />
        </map>
    """.trimIndent()

    private fun read(body: String = xml(), now: Long = 25_000) = FlymeTimerPreferences.read(body, now)
    private fun item(body: String = xml(), now: Long = 25_000): JSONObject {
        val result = read(body, now)
        assertTrue(result.toString(), result.getBoolean("ok"))
        assertEquals("meizu_flyme_alarmclock_7.4.0_preferences", result.getString("source"))
        assertEquals(1, result.getInt("count"))
        assertFalse(result.getBoolean("truncated"))
        return result.getJSONArray("items").getJSONObject(0)
    }
    private fun invalid(body: String, code: String = "CLOCK_TIMER_PREFERENCES_INVALID", now: Long = 25_000) {
        val result = read(body, now)
        assertFalse(result.toString(), result.getBoolean("ok"))
        assertEquals(code, result.getString("code"))
        assertFalse(result.has("items"))
    }

    @Test fun runningTimerUsesElapsedRealtimeAndExplicitMillisecondFields() {
        val timer = item()
        assertEquals("running", timer.getString("status"))
        assertEquals(45_000L, timer.getLong("remaining_ms"))
        assertEquals(60_000L, timer.getLong("duration_ms"))
        assertEquals(10_000L, timer.getLong("start_elapsed_realtime_ms"))
        assertEquals("elapsed_realtime", timer.getString("time_basis"))
        assertEquals("synthetic & timer", timer.getString("description"))
        assertFalse(timer.has("alert_time"))
    }
    @Test fun acceptsAndroidSharedPreferencesXmlDeclarationAndTrailingWhitespace() {
        val stored = xml().replace("\n", "\r\n") + "\r\n\t  "
        assertEquals(45_000L, item(stored).getLong("remaining_ms"))
        assertEquals(45_000L, item(stored + "<!-- Android XML trailing comment -->").getLong("remaining_ms"))
        invalid(stored + "unexpected")
    }
    @Test fun pausedTimerKeepsSavedRemainingInsteadOfCountingElapsedTime() {
        val timer = item(xml(state = 2, remaining = 12_345), now = 999_999)
        assertEquals("paused", timer.getString("status"))
        assertEquals(12_345L, timer.getLong("remaining_ms"))
    }
    @Test fun timesUpIsActiveWithZeroRemaining() {
        val timer = item(xml(state = 3, remaining = -1000), now = 72_000)
        assertEquals("times_up", timer.getString("status"))
        assertEquals(0L, timer.getLong("remaining_ms"))
    }
    @Test fun runningTimerPastDeadlineClampsRemainingToZero() {
        assertEquals(0L, item(now = 100_000).getLong("remaining_ms"))
    }
    @Test fun loopKeepsSingleCycleAndAccumulatedDurationsSeparate() {
        val body = xml(total = 120_000).replace("name=\"loop_100100\" value=\"false\"", "name=\"loop_100100\" value=\"true\"")
        val timer = item(body)
        assertTrue(timer.getBoolean("loop"))
        assertEquals(60_000L, timer.getLong("duration_ms"))
        assertEquals(120_000L, timer.getLong("accumulated_duration_ms"))
    }
    @Test fun absentTimerWithUnrelatedPreferencesIsAnHonestEmptySuccess() {
        for (body in listOf("<map />", "<map><string name='city'>ignored</string><set name='other'><string>ignored</string></set><boolean name='timer_loop' value='false'/></map>")) {
            val result = read(body)
            assertTrue(result.toString(), result.getBoolean("ok"))
            assertEquals(0, result.getInt("count"))
        }
    }
    @Test fun stoppedResetAndDeletedStatesAreNotActive() {
        for (state in listOf(4, 5, 6)) {
            val result = read(xml(state = state))
            assertTrue(result.toString(), result.getBoolean("ok"))
            assertEquals(0, result.getInt("count"))
        }
    }
    @Test fun unknownStatesDoNotMasqueradeAsEmptySuccess() {
        for (state in listOf(-1, 0, 7, 100)) invalid(xml(state = state), "CLOCK_TIMER_STATE_UNSUPPORTED")
    }
    @Test fun missingRequiredKeysAndOrphanedFieldsAreRejected() {
        invalid(xml().replace(Regex("<long name=\"timer_start_time_100100\"[^>]*/>"), ""))
        invalid("<map><int name='timer_state_100100' value='1'/></map>")
    }
    @Test fun wrongTypesIdentifiersAndNumbersAreRejected() {
        invalid(xml(id = 100101))
        invalid(xml().replace("<int name=\"timer_state_100100\"", "<long name=\"timer_state_100100\""))
        invalid(xml().replace("value=\"60000\"", "value=\"not-a-number\""))
        invalid(xml().replace("value=\"true\"", "value=\"yes\""))
        invalid(xml(start = -1))
        invalid(xml(state = 2, remaining = -1))
        invalid(xml(remaining = 60_001))
        invalid(xml(duration = 0))
        invalid(xml().replace("value=\"60000\"", "value=\"9223372036854775808\""))
    }
    @Test fun differentTimerSlotAndDuplicateKeysAreRejected() {
        invalid("<map><int name='timer_id_100101' value='100101'/></map>")
        invalid(xml().replace("</map>", "<int name='timer_id_100100' value='100100'/></map>"))
    }
    @Test fun clockResetIsNotReportedAsAValidRemainingTime() {
        invalid(xml(), "CLOCK_TIMER_CLOCK_RESET", now = 100)
    }
    @Test fun malformedXmlAndTrailingDocumentsAreRejected() {
        invalid("")
        invalid("<map>")
        invalid("<wrong />")
        invalid("<map>unexpected text</map>")
        invalid("<map/> <map/>")
        invalid(xml().replace("synthetic &amp; timer", "<unexpected />"))
    }
    @Test fun doctypeAndEntityDeclarationsAreRejectedWithoutResolution() {
        invalid("<!DOCTYPE map [<!ENTITY x 'text'>]><map><string name='unrelated'>&x;</string></map>")
        invalid("<!DOCTYPE map SYSTEM 'file:///never-read'><map/>")
    }
    @Test fun oversizedXmlAndExcessivelyDeepPreferencesAreRejected() {
        invalid("<map><string name='other'>" + "x".repeat(FlymeTimerPreferences.MAX_XML_BYTES) + "</string></map>")
        invalid("<map><set name='other'>" + "<set>".repeat(8) + "</set>".repeat(8) + "</set></map>")
    }
}
