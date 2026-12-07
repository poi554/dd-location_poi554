package com.duang777.phantomloc.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoordinatesTest {
    @Test
    fun `wgs84 to gcj02 matches published reference pairs`() {
        // 上海：eviltransform 项目公开的测试向量。
        val shanghai = Wgs84(31.1774276, 121.5272106).toGcj02()
        assertEquals(31.17530398364597, shanghai.lat, 1e-8)
        assertEquals(121.531541859215, shanghai.lng, 1e-8)

        // 北京：同一算法的独立 Python 实现算出的值。
        val beijing = Wgs84(39.9087, 116.3975).toGcj02()
        assertEquals(39.91010349934476, beijing.lat, 1e-8)
        assertEquals(116.40374357265176, beijing.lng, 1e-8)
    }

    @Test
    fun `gcj02 to wgs84 inverts the reference pairs within half a meter`() {
        val wgs = Gcj02(39.91010349934476, 116.40374357265176).toWgs84()
        assertTrue(wgs.distanceTo(Wgs84(39.9087, 116.3975)) < 0.5)

        val shanghai = Gcj02(31.17530398364597, 121.531541859215).toWgs84()
        assertTrue(shanghai.distanceTo(Wgs84(31.1774276, 121.5272106)) < 0.5)
    }

    @Test
    fun `round trip across mainland china stays under half a meter`() {
        var worst = 0.0
        var lat = 18.5
        while (lat <= 53.0) {
            var lng = 74.0
            while (lng <= 134.5) {
                val original = Wgs84(lat, lng)
                val back = original.toGcj02().toWgs84()
                worst = maxOf(worst, original.distanceTo(back))
                lng += 2.3
            }
            lat += 1.7
        }
        assertTrue("最大往返误差 $worst m", worst < 0.5)
    }

    @Test
    fun `gcj02 round trip through wgs84 also stays under half a meter`() {
        val points = listOf(Gcj02(39.9087, 116.3975), Gcj02(23.1291, 113.2644), Gcj02(30.2741, 120.1551), Gcj02(43.8171, 87.6168))
        for (p in points) {
            val back = p.toWgs84().toGcj02()
            val error = Wgs84(p.lat, p.lng).distanceTo(Wgs84(back.lat, back.lng))
            assertTrue("$p 误差 $error m", error < 0.5)
        }
    }

    @Test
    fun `points outside china are returned unchanged`() {
        val tokyo = Wgs84(35.6586, 139.7454)
        assertEquals(Gcj02(35.6586, 139.7454), tokyo.toGcj02())
        val london = Gcj02(51.5007, -0.1246)
        assertEquals(Wgs84(51.5007, -0.1246), london.toWgs84())
    }

    @Test
    fun `gcj02 offset in beijing is several hundred meters`() {
        val wgs = Wgs84(39.9087, 116.3975)
        val gcj = wgs.toGcj02()
        val d = wgs.distanceTo(Wgs84(gcj.lat, gcj.lng))
        assertTrue("偏移 $d m", d in 400.0..900.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `latitude out of range is rejected`() {
        Wgs84(91.0, 0.0)
    }
}
