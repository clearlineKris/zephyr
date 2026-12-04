package dev.hermeskotlin.ui.voice

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class WatchAccentsTest {

    @Test
    fun cyanGoesToTheWatchAsItsOwnTheme() {
        val cyan = watchAccent("Cyan")
        assertEquals(0xFF00D4E6.toInt(), cyan.fill)
        assertEquals(0xFF00D4E6.toInt(), cyan.text)
        assertEquals(0xFF03060A.toInt(), cyan.onFill)
        // The soft tint must be opaque on the watch.
        assertEquals(0xFF00D4E6.toInt(), cyan.dim)
    }

    @Test
    fun aPresetSendsItsDarkColors() {
        val teal = watchAccent("Teal")
        assertEquals(0xFF00E6B8.toInt(), teal.fill)
        assertEquals(0xFF00E6B8.toInt(), teal.text)
        assertEquals(0xFF03060A.toInt(), teal.onFill)
        assertEquals(0xFF00E6B8.toInt(), teal.dim)
    }

    @Test
    fun anUnknownPresetIsCyanAndEachPresetHasItsOwnRevision() {
        assertEquals(watchAccent("Cyan"), watchAccent("Mauve"))
        assertEquals(watchAccent("Cyan"), watchAccent("Blue"))
        val revisions = listOf("Cyan", "Teal", "DeepCyan", "NeonTeal").map { watchAccent(it).revision }
        assertEquals(revisions.size, revisions.toSet().size)
        assertNotEquals(watchAccent("Cyan").revision, watchAccent("Teal").revision)
    }
}
