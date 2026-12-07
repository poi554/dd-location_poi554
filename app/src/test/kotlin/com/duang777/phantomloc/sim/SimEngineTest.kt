package com.duang777.phantomloc.sim

import com.duang777.phantomloc.geo.Wgs84
import com.duang777.phantomloc.geo.bearingTo
import com.duang777.phantomloc.geo.distanceTo
import com.duang777.phantomloc.geo.offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SimEngineTest {
    private val a = Wgs84(30.0, 120.0)
    private val b = a.offset(0.0, 100.0)
    private val c = b.offset(90.0, 100.0)

    private fun advance(state: SimState, seconds: Int, dt: Double = 1.0, input: JoystickInput = JoystickInput.NONE): SimState {
        var s = state
        repeat(seconds) { s = SimEngine.step(s, input, dt) }
        return s
    }

    private fun running(state: SimState) = state as SimState.Running
    private fun route(state: SimState) = running(state).mode as SimMode.Route

    // 路线

    @Test
    fun `route starts at the first point heading along the first segment`() {
        val s = running(SimEngine.startRoute(RoutePlan(listOf(a, b, c), speedMps = 10f, loop = false)))
        assertEquals(a, s.position)
        assertEquals(0f, s.bearing, 0.01f)
        assertEquals(10f, s.speedMps, 0f)
    }

    @Test
    fun `route advances along the line at the plan speed`() {
        val start = SimEngine.startRoute(RoutePlan(listOf(a, b, c), speedMps = 10f, loop = false))
        val s = running(advance(start, seconds = 5))
        assertEquals(50.0, route(s).traveledMeters, 1e-6)
        assertEquals(50.0, a.distanceTo(s.position), 0.05)
        assertEquals(0f, s.bearing, 0.01f)
    }

    @Test
    fun `route turns the corner and the bearing follows the next segment`() {
        val start = SimEngine.startRoute(RoutePlan(listOf(a, b, c), speedMps = 10f, loop = false))
        val s = running(advance(start, seconds = 15))
        assertEquals(150.0, route(s).traveledMeters, 1e-6)
        assertEquals(50.0, b.distanceTo(s.position), 0.05)
        assertEquals(90f, s.bearing, 0.1f)
    }

    @Test
    fun `step size does not change where the route ends up`() {
        val plan = RoutePlan(listOf(a, b, c), speedMps = 10f, loop = false)
        val coarse = running(advance(SimEngine.startRoute(plan), seconds = 10, dt = 1.0))
        val fine = running(advance(SimEngine.startRoute(plan), seconds = 100, dt = 0.1))
        assertEquals(0.0, coarse.position.distanceTo(fine.position), 0.01)
    }

    @Test
    fun `non-loop route stops at the last point and stays there`() {
        val start = SimEngine.startRoute(RoutePlan(listOf(a, b, c), speedMps = 10f, loop = false))
        val done = running(advance(start, seconds = 30))
        assertTrue(route(done).finished)
        assertEquals(0.0, c.distanceTo(done.position), 1e-6)
        assertEquals(0f, done.speedMps, 0f)
        assertEquals(200.0, route(done).traveledMeters, 1e-6)

        val later = running(advance(done, seconds = 10))
        assertEquals(done.position, later.position)
        assertEquals(200.0, route(later).traveledMeters, 1e-6)
    }

    @Test
    fun `loop route closes the ring and wraps instead of stopping`() {
        // a→b 共 100 米，首尾相连后一圈是 200 米（去 + 回）。
        val plan = RoutePlan(listOf(a, b), speedMps = 10f, loop = true)
        val start = SimEngine.startRoute(plan)

        val onTheWayBack = running(advance(start, seconds = 15))
        assertEquals(150.0, route(onTheWayBack).traveledMeters, 1e-6)
        assertEquals(50.0, b.distanceTo(onTheWayBack.position), 0.05)
        assertEquals(180f, onTheWayBack.bearing, 0.1f)

        val wrapped = running(advance(start, seconds = 21))
        assertEquals(10.0, route(wrapped).traveledMeters, 1e-6)
        assertEquals(10.0, a.distanceTo(wrapped.position), 0.05)
        assertEquals(10f, wrapped.speedMps, 0f)
        assertTrue(!route(wrapped).finished)
    }

    @Test
    fun `paused route holds position and speed is zero`() {
        val start = running(SimEngine.startRoute(RoutePlan(listOf(a, b, c), speedMps = 10f, loop = false)))
        val moving = running(advance(start, seconds = 3))
        val paused = moving.copy(mode = route(moving).copy(paused = true))

        val after = running(advance(paused, seconds = 10))
        assertEquals(moving.position, after.position)
        assertEquals(30.0, route(after).traveledMeters, 1e-6)
        assertEquals(0f, after.speedMps, 0f)

        val resumed = running(advance(after.copy(mode = route(after).copy(paused = false)), seconds = 2))
        assertEquals(50.0, route(resumed).traveledMeters, 1e-6)
    }

    @Test
    fun `joystick input is ignored while a route is running`() {
        val start = SimEngine.startRoute(RoutePlan(listOf(a, b), speedMps = 10f, loop = false))
        val pushedEast = running(advance(start, seconds = 3, input = JoystickInput(90f, 1f)))
        val untouched = running(advance(start, seconds = 3))
        assertEquals(untouched.position, pushedEast.position)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `route needs at least two points`() {
        RoutePlan(listOf(a), speedMps = 1f, loop = false)
    }

    // 摇杆

    private fun hold(maxSpeed: Float = 6f) =
        SimState.Running(a, bearing = 0f, speedMps = 0f, mode = SimMode.Hold(maxSpeed))

    @Test
    fun `full joystick moves at the hold speed in the pushed direction`() {
        val s = running(SimEngine.step(hold(6f), JoystickInput(90f, 1f), dtSec = 0.5))
        assertEquals(3.0, a.distanceTo(s.position), 1e-3)
        assertEquals(90.0, a.bearingTo(s.position), 1e-3)
        assertEquals(90f, s.bearing, 1e-3f)
        assertEquals(6f, s.speedMps, 1e-4f)
    }

    @Test
    fun `half joystick moves at half speed`() {
        val s = running(SimEngine.step(hold(6f), JoystickInput(0f, 0.5f), dtSec = 1.0))
        assertEquals(3.0, a.distanceTo(s.position), 1e-3)
        assertTrue(s.position.lat > a.lat)
        assertEquals(3f, s.speedMps, 1e-4f)
    }

    @Test
    fun `displacement accumulates over many ticks`() {
        var s: SimState = hold(1.4f)
        repeat(50) { s = SimEngine.step(s, JoystickInput(180f, 1f), dtSec = 0.2) }
        assertEquals(14.0, a.distanceTo(running(s).position), 0.01)
        assertTrue(running(s).position.lat < a.lat)
    }

    @Test
    fun `joystick inside the deadzone does not move and clears the speed`() {
        val moving = hold().copy(speedMps = 4f, bearing = 45f)
        val s = running(SimEngine.step(moving, JoystickInput(90f, 0.02f), dtSec = 1.0))
        assertEquals(a, s.position)
        assertEquals(0f, s.speedMps, 0f)
        assertEquals(45f, s.bearing, 0f)
    }

    @Test
    fun `released joystick keeps the last heading`() {
        val pushed = SimEngine.step(hold(), JoystickInput(270f, 1f), dtSec = 1.0)
        val released = running(SimEngine.step(pushed, JoystickInput.NONE, dtSec = 1.0))
        assertEquals(270f, released.bearing, 1e-3f)
        assertEquals(0f, released.speedMps, 0f)
    }

    @Test
    fun `negative angles are normalized`() {
        val s = running(SimEngine.step(hold(), JoystickInput(-90f, 1f), dtSec = 1.0))
        assertEquals(270f, s.bearing, 1e-3f)
        assertTrue(s.position.lng < a.lng)
    }

    @Test
    fun `idle state never changes`() {
        assertSame(SimState.Idle, SimEngine.step(SimState.Idle, JoystickInput(0f, 1f), dtSec = 1.0))
    }
}
