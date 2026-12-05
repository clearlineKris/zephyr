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

    @Test fun v1UpgradePreservesRecordIdsContentAndCompletion() = runBlocking {
        val file = name()
        context.openOrCreateDatabase(file, 0, null).use { db ->
            db.execSQL("CREATE TABLE entries (id TEXT PRIMARY KEY,text TEXT NOT NULL,realm TEXT NOT NULL,stage TEXT NOT NULL,day TEXT NOT NULL,task INTEGER NOT NULL,done INTEGER NOT NULL,created_at INTEGER NOT NULL)")
            db.execSQL("INSERT INTO entries VALUES ('original-id','Saved before upgrade','67V','Go','2026-12-04',1,1,100)")
            db.version = 1
        }
        StarsteelStore(context, file).use { store ->
            val old = store.entries.value.single()
            assertEquals("original-id", old.id)
            assertEquals("Saved before upgrade", old.text)
            assertEquals("P95", old.realm)
            assertEquals("67V", old.subsection)
            assertTrue(old.done)
            assertEquals(null, old.category)
            assertEquals("Go", old.stage)
        }
    }

    @Test fun categoryOwnershipDateLensAndPinOrderStayIndependent() = runBlocking {
        val file = name()
        var first = ""; var second = ""
        StarsteelStore(context, file).use { store ->
            first = store.add("Time subject in a creative realm", "P95", "Core", "2026-12-04", false, "Time", "FMT")
            second = store.add("Unclassified dated note", "KMX", "Seed", "2026-12-05", false)
            store.pin(first, true); store.pin(second, true); store.movePin(second, -1)
            store.update(store.entries.value.single { it.id == first }.copy(stage = "Go", day = "2026-12-06"))
            store.saveDraft("quick-entry", "Unsent after process exit")
        }
        StarsteelStore(context, file).use { store ->
            val entry = store.entries.value.single { it.id == first }
            assertEquals("P95", entry.realm); assertEquals("Time", entry.category); assertEquals("Go", entry.stage)
            assertEquals("2026-12-06", entry.day)
            assertEquals(null, store.entries.value.single { it.id == second }.category)
            assertEquals(listOf(second, first), store.entries.value.sortedBy { it.pinOrder }.map { it.id })
            assertEquals("Unsent after process exit", store.draft("quick-entry"))
        }
    }

    @Test fun inboxIsDefaultAndFacetChangesAreScopedToTheirProfileOrThread() = runBlocking {
        val file = name()
        StarsteelStore(context, file).use { store ->
            store.add("Capture first", "", "Seed", "2026-12-04", false)
            assertTrue(store.entries.value.single().inbox)
            store.saveIdentity("https://example.test", "one", dev.hermeskotlin.core.bots.FacetIdentity(dev.hermeskotlin.core.bots.FacetCut.Hex, 0x315FFF))
            store.saveIdentity("https://example.test", "two", dev.hermeskotlin.core.bots.FacetIdentity(dev.hermeskotlin.core.bots.FacetCut.Kite, 0x315FFF))
            store.saveIdentity("https://example.test", "thread/a", dev.hermeskotlin.core.bots.FacetIdentity(dev.hermeskotlin.core.bots.FacetCut.Hex, 0xCC6B95))
        }
        StarsteelStore(context, file).use { store ->
            val faces = store.identities.value
            assertEquals(dev.hermeskotlin.core.bots.FacetCut.Kite, faces["https://example.test|two"]?.cut)
            assertEquals(0x315FFF, faces["https://example.test|one"]?.color)
            assertEquals(0xCC6B95, faces["https://example.test|thread/a"]?.color)
        }
    }
}
