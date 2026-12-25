package eu.kanade.tachiyomi.data.watch

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

// KMK -->
class WatchPageCursorTest {
    private val cursor = WatchPageCursor()

    @Test
    fun `an all 3D page advances even without a visible tile`() {
        val hidden = listOf(JfItem("a", video3DFormat = "MVC"), JfItem("b", name = "Avatar 3D"))
        assertTrue(cursor.accept(JfItems(hidden, 3)).isEmpty())
        assertEquals(2, cursor.offset)
        assertTrue(cursor.hasMore)
        val last = JfItem("c")
        assertEquals(listOf(last), cursor.accept(JfItems(listOf(last), 3)))
        assertFalse(cursor.hasMore)
    }

    @Test
    fun `duplicates within and across pages consume server positions once per row`() {
        val first = JfItem("a")
        val second = JfItem("b")
        assertEquals(listOf(first), cursor.accept(JfItems(listOf(first, first), 4)))
        assertEquals(listOf(second), cursor.accept(JfItems(listOf(first, second), 4)))
        assertEquals(4, cursor.offset)
        assertFalse(cursor.hasMore)
    }

    @Test
    fun `an empty page stops even if the reported total is too high`() {
        cursor.accept(JfItems(emptyList(), 150))
        assertFalse(cursor.hasMore)
    }
}
// KMK <--
