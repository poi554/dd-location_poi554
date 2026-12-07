package com.duang777.phantomloc.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoordinateInputTest {
    @Test
    fun `plain wgs84 pair is taken as is`() {
        assertEquals(Wgs84(39.9087, 116.3975), parseCoordinate("39.9087,116.3975", CoordSystem.WGS84))
    }

    @Test
    fun `gcj02 pair is converted to wgs84`() {
        val wgs = parseCoordinate("39.9087,116.3975", CoordSystem.GCJ02)
        assertNotNull(wgs)
        // 北京 GCJ-02 → WGS-84 向西南偏移几百米。
        assertTrue(wgs!!.lat < 39.9087 && wgs.lng < 116.3975)
        val back = wgs.toGcj02()
        assertTrue(Wgs84(39.9087, 116.3975).distanceTo(Wgs84(back.lat, back.lng)) < 0.5)
    }

    @Test
    fun `chinese comma, spaces and full-width separators are accepted`() {
        val expected = Wgs84(39.9087, 116.3975)
        assertEquals(expected, parseCoordinate("39.9087，116.3975", CoordSystem.WGS84))
        assertEquals(expected, parseCoordinate("  39.9087 116.3975 ", CoordSystem.WGS84))
        assertEquals(expected, parseCoordinate("39.9087, 116.3975", CoordSystem.WGS84))
    }

    @Test
    fun `longitude first pairs from map pickers are swapped`() {
        assertEquals(Wgs84(39.9087, 116.3975), parseCoordinate("116.3975,39.9087", CoordSystem.WGS84))
    }

    @Test
    fun `negative coordinates are valid`() {
        assertEquals(Wgs84(-33.8688, 151.2093), parseCoordinate("-33.8688,151.2093", CoordSystem.WGS84))
    }

    @Test
    fun `garbage and out of range input is rejected`() {
        assertNull(parseCoordinate("", CoordSystem.WGS84))
        assertNull(parseCoordinate("39.9087", CoordSystem.WGS84))
        assertNull(parseCoordinate("a,b", CoordSystem.WGS84))
        assertNull(parseCoordinate("39.9,116.3,5", CoordSystem.WGS84))
        assertNull(parseCoordinate("95,200", CoordSystem.WGS84))
        assertNull(parseCoordinate("NaN,116", CoordSystem.WGS84))
    }
}
