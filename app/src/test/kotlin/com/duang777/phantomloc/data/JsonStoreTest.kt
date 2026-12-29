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
    fun `named favorite survives a restart and ignores repeat taps`() {
        val repo = FavoritesRepo(placesStore())
        val place = Place("a", "  公司  ", Wgs84(31.2, 121.4), "南门", 50)
        repo.add(place)
        repo.add(place.copy(id = "b", name = "重复", position = Wgs84(31.200001, 121.4)))
        assertEquals(listOf(place.copy(name = "公司")), placesStore().value)
    }

    @Test
    fun `renaming legacy coordinates preserves metadata and order`() {
        val original = Place("a", "31.20000, 121.40000", Wgs84(31.2, 121.4), "南门", 50)
        val other = Place("b", "家", Wgs84(30.1, 110.1))
        placesStore().update { listOf(other, original) }
        FavoritesRepo(placesStore()).rename("a", "  家  ")
        assertEquals(listOf(other, original.copy(name = "家")), placesStore().value)
    }

    @Test
    fun `empty names and stale edits do not mutate favorites`() {
        val repo = FavoritesRepo(placesStore())
        val place = Place("a", "图书馆", Wgs84(31.2, 121.4))
        repo.add(place.copy(name = "  "))
        assertEquals(emptyList<Place>(), repo.items.value)
        repo.add(place)
        repo.rename("a", "　 ")
        assertEquals(listOf(place), repo.items.value)
        repo.remove("a")
        repo.rename("a", "新名称")
        assertEquals(emptyList<Place>(), placesStore().value)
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
