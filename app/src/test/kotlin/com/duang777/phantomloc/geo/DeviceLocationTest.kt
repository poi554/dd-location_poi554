package com.duang777.phantomloc.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceLocationTest {
    private fun fix(
        mock: Boolean = false, measured: Long = 19_800, request: Long = 19_900,
        lat: Double = 31.23, lng: Double = 121.47, accuracy: Float = 18f,
    ) = validFix(lat, lng, accuracy, mock, measured, 20_000, request)

    @Test fun keepsWgs84UntilMapRendering() {
        val fix = requireNotNull(fix())
        assertEquals(Wgs84(31.23, 121.47), fix.position)
        assertEquals(18f, fix.accuracy)
    }

    @Test fun rejectsMockWithGoodAccuracy() {
        assertNull(fix(mock = true, accuracy = 1f))
    }

    @Test fun rejectsStaleOrFutureResults() {
        assertNull(fix(measured = 0))
        assertNull(fix(measured = 9_999, request = 9_000))
        assertNull(fix(measured = 20_001))
        assertNull(fix(measured = 17_899))
        assertNotNull(fix(measured = 17_900))
    }

    @Test fun rejectsInvalidCoordinatesAndAccuracy() {
        assertNull(fix(lat = Double.NaN))
        assertNull(fix(lng = Double.POSITIVE_INFINITY))
        assertNull(fix(lat = 90.001))
        assertNull(fix(lng = -181.0))
        assertNull(fix(accuracy = Float.NaN))
        assertNull(fix(accuracy = 0f))
        assertNull(fix(accuracy = -1f))
    }
}
