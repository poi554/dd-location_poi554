package com.duang777.phantomloc.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoMathTest {
    private val origin = Wgs84(30.0, 120.0)

    @Test
    fun `one degree of latitude is 111195 meters`() {
        val d = Wgs84(0.0, 0.0).distanceTo(Wgs84(1.0, 0.0))
        assertEquals(111_194.93, d, 0.5)
    }

    @Test
    fun `distance is symmetric and zero for the same point`() {
        val other = Wgs84(31.2, 121.4)
        assertEquals(origin.distanceTo(other), other.distanceTo(origin), 1e-6)
        assertEquals(0.0, origin.distanceTo(origin), 0.0)
    }

    @Test
    fun `bearing follows the compass`() {
        val o = Wgs84(0.0, 0.0)
        assertEquals(0.0, o.bearingTo(Wgs84(1.0, 0.0)), 1e-6)
        assertEquals(90.0, o.bearingTo(Wgs84(0.0, 1.0)), 1e-6)
        assertEquals(180.0, o.bearingTo(Wgs84(-1.0, 0.0)), 1e-6)
        assertEquals(270.0, o.bearingTo(Wgs84(0.0, -1.0)), 1e-6)
    }

    @Test
    fun `offset moves the requested distance in the requested direction`() {
        for (bearing in listOf(0.0, 45.0, 90.0, 135.0, 180.0, 225.0, 270.0, 315.0)) {
            val moved = origin.offset(bearing, 250.0)
            assertEquals("bearing $bearing", 250.0, origin.distanceTo(moved), 1e-4)
            assertEquals("bearing $bearing", bearing, origin.bearingTo(moved), 1e-3)
        }
    }

    @Test
    fun `offset north increases latitude and offset east increases longitude`() {
        assertTrue(origin.offset(0.0, 100.0).lat > origin.lat)
        assertTrue(origin.offset(90.0, 100.0).lng > origin.lng)
    }

    @Test
    fun `offset across the antimeridian wraps longitude`() {
        val moved = Wgs84(0.0, 179.9999).offset(90.0, 100.0)
        assertTrue(moved.lng < -179.0)
    }

    @Test
    fun `route path measures segments and loops back to the start`() {
        val a = origin
        val b = a.offset(0.0, 100.0)
        val c = b.offset(90.0, 50.0)

        val open = RoutePath(listOf(a, b, c), loop = false)
        assertEquals(150.0, open.totalMeters, 1e-3)

        val closed = RoutePath(listOf(a, b, c), loop = true)
        assertEquals(150.0 + c.distanceTo(a), closed.totalMeters, 1e-3)
    }

    @Test
    fun `route path interpolates inside a segment and reports its bearing`() {
        val a = origin
        val b = a.offset(0.0, 100.0)
        val c = b.offset(90.0, 50.0)
        val path = RoutePath(listOf(a, b, c), loop = false)

        val first = path.pointAt(40.0)
        assertEquals(40.0, a.distanceTo(first.position), 0.05)
        assertEquals(0f, first.bearingDeg, 0.01f)

        val second = path.pointAt(125.0)
        assertEquals(25.0, b.distanceTo(second.position), 0.05)
        assertEquals(90f, second.bearingDeg, 0.1f)
    }

    @Test
    fun `route path clamps distances outside the route`() {
        val b = origin.offset(0.0, 100.0)
        val path = RoutePath(listOf(origin, b), loop = false)
        assertEquals(origin, path.pointAt(-5.0).position)
        assertEquals(0.0, b.distanceTo(path.pointAt(1_000.0).position), 1e-6)
    }

    @Test
    fun `route path survives duplicate consecutive points`() {
        val b = origin.offset(0.0, 100.0)
        val path = RoutePath(listOf(origin, origin, b, b), loop = false)
        assertEquals(100.0, path.totalMeters, 1e-3)
        assertEquals(50.0, origin.distanceTo(path.pointAt(50.0).position), 0.05)
        assertEquals(0.0, b.distanceTo(path.pointAt(100.0).position), 1e-6)
    }

    @Test
    fun `jitter stays within the radius and actually moves the point`() {
        val random = kotlin.random.Random(42)
        val offsets = List(500) { origin.distanceTo(origin.jittered(random, 0.5)) }
        assertTrue(offsets.all { it <= 0.5 + 1e-6 })
        assertTrue(offsets.max() > 0.4)
        assertTrue(offsets.average() > 0.2)
    }
}
