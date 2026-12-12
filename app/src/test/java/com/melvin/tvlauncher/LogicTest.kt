package com.melvin.tvlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {

    @Test fun seedPrefersKnownStreamingApps() {
        val installed = listOf("a.b", "com.netflix.ninja", "c.d", "com.google.android.youtube.tv")
        assertEquals(listOf("com.google.android.youtube.tv", "com.netflix.ninja"), Logic.seedFavorites(installed))
    }

    @Test fun seedFallsBackToFirstFive() {
        val installed = (1..8).map { "app.$it" }
        assertEquals((1..5).map { "app.$it" }, Logic.seedFavorites(installed))
    }

    @Test fun seedEmpty() = assertEquals(emptyList<String>(), Logic.seedFavorites(emptyList()))

    @Test fun toggleAddsAndRemoves() {
        assertEquals(listOf("a", "b"), Logic.toggle(listOf("a"), "b"))
        assertEquals(listOf("a"), Logic.toggle(listOf("a", "b"), "b"))
    }

    @Test fun moveLeftRightAndClamp() {
        val l = listOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), Logic.move(l, "b", -1))
        assertEquals(listOf("a", "c", "b"), Logic.move(l, "b", 1))
        assertEquals(l, Logic.move(l, "a", -1))
        assertEquals(l, Logic.move(l, "c", 1))
        assertEquals(l, Logic.move(l, "zzz", 1))
        assertEquals(listOf("only"), Logic.move(listOf("only"), "only", 1))
    }

    @Test fun encodeDecodeRoundTrip() {
        val l = listOf("com.a", "com.b")
        assertEquals(l, Logic.decodeList(Logic.encodeList(l)))
        assertEquals(emptyList<String>(), Logic.decodeList(null))
        assertEquals(emptyList<String>(), Logic.decodeList(""))
        assertEquals(listOf("x"), Logic.decodeList("x||x| "))
    }

    @Test fun weatherWords() {
        assertEquals("Clear", Logic.describeWeather(0))
        assertEquals("Rain", Logic.describeWeather(63))
        assertEquals("Snow", Logic.describeWeather(73))
        assertEquals("Storms", Logic.describeWeather(95))
        assertEquals("", Logic.describeWeather(1234))
    }

    @Test fun parsePlace() {
        val json = """{"results":[{"name":"Chicago","latitude":41.85,"longitude":-87.65,"admin1":"Illinois"}]}"""
        val p = Logic.parsePlace(json)!!
        assertEquals("Chicago, Illinois", p.name)
        assertEquals(41.85, p.lat, 0.001)
        assertNull(Logic.parsePlace("""{"generationtime_ms":0.5}"""))
        assertNull(Logic.parsePlace("""{"results":[]}"""))
    }

    @Test fun parseCurrent() {
        val c = Logic.parseCurrent("""{"current":{"temperature_2m":33.6,"weather_code":2}}""")!!
        assertEquals(34, c.temp)
        assertEquals(2, c.code)
        assertNull(Logic.parseCurrent("""{"error":true}"""))
        assertTrue(Logic.parseCurrent("""{"current":{"temperature_2m":-4.4}}""")!!.code == -1)
    }
}
