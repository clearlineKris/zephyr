package dev.hermeskotlin.android.umbral

import android.app.Application
import dev.hermeskotlin.core.settings.QuickCapture
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class StarsteelStoreTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private fun name() = "house-test-${UUID.randomUUID()}.db"

    @Test fun moreThanThirtyCapturesSurviveReopeningTheDatabase() = runBlocking {
        val name = name()
        StarsteelStore(context, name).use { store ->
            repeat(65) { store.add("Note $it", "KMX", "Seed", "2026-12-04", false) }
            assertEquals(65, store.entries.value.size)
        }
        StarsteelStore(context, name).use { reopened ->
            assertEquals((0..64).map { "Note $it" }.toSet(), reopened.entries.value.map { it.text }.toSet())
            assertTrue(reopened.entries.value.all { it.realm == "KMX" && it.day == "2026-12-04" })
        }
    }

    @Test fun completingOneTaskPreservesOtherTasksAndTheirDates() = runBlocking {
        val name = name()
        var first = ""
        StarsteelStore(context, name).use { store ->
            first = store.add("First", "WTHK", "Move", "2026-12-04", true)
            store.add("Next week", "P95", "Form", "2026-12-11", true)
            store.setDone(first, true)
        }
        StarsteelStore(context, name).use { store ->
            assertTrue(store.entries.value.single { it.id == first }.done)
            val other = store.entries.value.single { it.id != first }
            assertFalse(other.done)
            assertEquals("2026-12-11", other.day)
        }
    }

    @Test fun importingOldCapturesTwiceDoesNotDuplicateOrDiscardLocalNotes() = runBlocking {
        StarsteelStore(context, name()).use { store ->
            store.add("Local", "68L", "Core", LocalDate.now().toString(), false)
            val captures = listOf(QuickCapture("one", "Earlier", "P95", 1796342400000L))
            store.importCaptures(captures)
            store.importCaptures(captures)
            assertEquals(setOf("Local", "Earlier"), store.entries.value.map { it.text }.toSet())
            assertEquals("P95", store.entries.value.single { it.text == "Earlier" }.realm)
        }
    }
}
