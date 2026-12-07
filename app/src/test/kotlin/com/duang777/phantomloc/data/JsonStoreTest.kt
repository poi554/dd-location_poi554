package com.duang777.phantomloc.data

import com.duang777.phantomloc.geo.Wgs84
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JsonStoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.Unconfined)

    private fun placesStore(name: String = "places.json") =
        JsonStore(tmp.root.resolve(name), ListSerializer(Place.serializer()), emptyList(), scope)

    @Test
    fun `updates survive a restart`() {
        val first = placesStore()
        first.update { listOf(Place("1", "天安门", Wgs84(39.9073, 116.3912), "北京")) }

        val second = placesStore()
        assertEquals(listOf(Place("1", "天安门", Wgs84(39.9073, 116.3912), "北京")), second.value)
    }

    @Test
    fun `a corrupt file falls back to the default`() {
        tmp.root.resolve("places.json").writeText("{ not json")
        assertEquals(emptyList<Place>(), placesStore().value)
    }

    @Test
    fun `settings default to the documented values`() {
        val s = Settings()
        assertEquals(200, s.updateIntervalMs)
        assertEquals(5f, s.accuracyMeters, 0f)
        assertEquals(true, s.autoStartJoystick)
    }

    @Test
    fun `unknown keys from a newer version are ignored`() {
        tmp.root.resolve("s.json").writeText("""{"walkMps":2.0,"futureField":1}""")
        val store = JsonStore(tmp.root.resolve("s.json"), Settings.serializer(), Settings(), scope)
        assertEquals(2.0f, store.value.walkMps, 0f)
    }
}
