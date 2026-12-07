package com.duang777.phantomloc.data

import com.duang777.phantomloc.geo.Wgs84
import com.duang777.phantomloc.geo.offset
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryLogTest {
    private val base = Wgs84(30.0, 120.0)

    private fun place(name: String, position: Wgs84) = Place(id = name, name = name, position = position)

    @Test
    fun `newest entry comes first`() {
        val log = HistoryLog.record(HistoryLog.record(emptyList(), place("a", base)), place("b", base.offset(0.0, 500.0)))
        assertEquals(listOf("b", "a"), log.map { it.name })
    }

    @Test
    fun `revisiting the same spot moves it to the top instead of duplicating`() {
        val a = place("a", base)
        val b = place("b", base.offset(0.0, 500.0))
        val again = place("a2", base.offset(90.0, 0.5))
        val log = HistoryLog.record(HistoryLog.record(HistoryLog.record(emptyList(), a), b), again)
        assertEquals(listOf("a2", "b"), log.map { it.name })
    }

    @Test
    fun `history keeps only the last fifty distinct points`() {
        var log = emptyList<Place>()
        for (i in 0 until 60) log = HistoryLog.record(log, place("p$i", base.offset(0.0, 100.0 * i)))
        assertEquals(50, log.size)
        assertEquals("p59", log.first().name)
        assertEquals("p10", log.last().name)
    }
}
