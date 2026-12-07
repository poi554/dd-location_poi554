package com.duang777.phantomloc.sim

import com.duang777.phantomloc.geo.Wgs84
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SimControllerTest {
    private val p = Wgs84(30.0, 120.0)
    private val q = Wgs84(30.001, 120.001)
    private var launches = 0

    @Before
    fun setUp() {
        SimController.stop()
        SimController.clearFailure()
        launches = 0
        SimController.install { launches++ }
    }

    @After
    fun tearDown() {
        SimController.stop()
        SimController.install { }
    }

    private fun running() = SimController.state.value as SimState.Running

    @Test
    fun `startHold enters hold at the point and launches the service once`() {
        SimController.startHold(p)
        assertEquals(p, running().position)
        assertTrue(running().mode is SimMode.Hold)
        assertNotNull(SimController.startedAtMillis.value)

        SimController.startHold(q)
        assertEquals(q, running().position)
        assertEquals(1, launches)
    }

    @Test
    fun `stop returns to idle and clears the joystick`() {
        SimController.startHold(p)
        SimController.setJoystick(JoystickInput(90f, 1f))
        SimController.stop()
        assertEquals(SimState.Idle, SimController.state.value)
        assertEquals(JoystickInput.NONE, SimController.joystick.value)
        assertNull(SimController.startedAtMillis.value)
    }

    @Test
    fun `tick applies the joystick to a held position`() {
        SimController.startHold(p, SpeedMode.RUN)
        SimController.setJoystick(JoystickInput(0f, 1f))
        SimController.tick(1.0)
        assertTrue(running().position.lat > p.lat)
        assertEquals(SpeedMode.RUN.mps, running().speedMps, 1e-4f)
    }

    @Test
    fun `teleport moves a held position and is ignored while idle`() {
        SimController.teleport(q)
        assertEquals(SimState.Idle, SimController.state.value)

        SimController.startHold(p)
        SimController.teleport(q)
        assertEquals(q, running().position)
    }

    @Test
    fun `teleport during a route turns it into a hold`() {
        SimController.startRoute(RoutePlan(listOf(p, q), speedMps = 5f, loop = false))
        SimController.teleport(Wgs84(31.0, 121.0))
        assertTrue(running().mode is SimMode.Hold)
        assertEquals(Wgs84(31.0, 121.0), running().position)
    }

    @Test
    fun `pause stops progress and resume continues`() {
        SimController.startRoute(RoutePlan(listOf(p, Wgs84(30.01, 120.0)), speedMps = 10f, loop = false))
        SimController.tick(1.0)
        SimController.pauseRoute()
        val frozen = running()
        SimController.tick(5.0)
        assertEquals(frozen.position, running().position)
        assertEquals(0f, running().speedMps, 0f)

        SimController.toggleRoutePause()
        SimController.tick(1.0)
        assertTrue((running().mode as SimMode.Route).traveledMeters > 10.0)
    }

    @Test
    fun `changing speed mode updates the hold speed`() {
        SimController.startHold(p)
        SimController.setSpeedMode(SpeedMode.BIKE, speedMps = 7.5f)
        assertEquals(SpeedMode.BIKE, SimController.speedMode.value)
        assertEquals(7.5f, (running().mode as SimMode.Hold).maxSpeedMps, 0f)
    }

    @Test
    fun `a failure stops the simulation and is exposed`() {
        SimController.startHold(p)
        SimController.reportFailure(SimFailure.NOT_MOCK_APP)
        assertEquals(SimState.Idle, SimController.state.value)
        assertEquals(SimFailure.NOT_MOCK_APP, SimController.failure.value)
        SimController.clearFailure()
        assertNull(SimController.failure.value)
    }
}
