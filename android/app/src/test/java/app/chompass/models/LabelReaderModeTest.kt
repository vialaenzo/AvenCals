package app.chompass.models

import org.junit.Assert.assertEquals
import org.junit.Test

class LabelReaderModeTest {
    @Test
    fun default_isOnThePhone() {
        assertEquals(LabelReaderMode.LOCAL, LabelReaderMode.Default)
        assertEquals(LabelReaderMode.LOCAL, LabelReaderMode.fromStorage(null))
        assertEquals(LabelReaderMode.LOCAL, LabelReaderMode.fromStorage("unknown"))
    }

    @Test
    fun storedValues_roundTrip() {
        LabelReaderMode.entries.forEach { assertEquals(it, LabelReaderMode.fromStorage(it.storageKey)) }
        assertEquals(LabelReaderMode.AI, LabelReaderMode.fromStorage("ai"))
    }
}
