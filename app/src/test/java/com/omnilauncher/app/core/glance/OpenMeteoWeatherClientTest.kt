package com.omnilauncher.app.core.glance

import com.omnilauncher.app.core.platform.ActionResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenMeteoWeatherClientTest {

    @Test
    fun returnsUnavailableWhenLocationIsNotConfigured() = runTest {
        OpenMeteoWeatherClient.clearCache()
        val res = OpenMeteoWeatherClient.fetchCurrentWeather(location = null)
        assertTrue(res is ActionResult.Unavailable)
    }

    @Test
    fun parsesForecastJsonAccurately() {
        val sampleJson = """
            {
              "current": {
                "temperature_2m": 29.4,
                "is_day": 1,
                "weather_code": 2,
                "wind_speed_10m": 14.2
              }
            }
        """.trimIndent()
        val snap = OpenMeteoWeatherClient.parseForecastJson(sampleJson, "Surat, Gujarat, India", 123456789L)
        assertEquals(29, snap.tempC)
        assertEquals("Partly Cloudy", snap.condition)
        assertEquals(14, snap.windKmh)
        assertTrue(snap.isDay)
        assertTrue(snap.isLive)
        assertEquals("Surat, Gujarat, India", snap.cityLabel)
        assertEquals(123456789L, snap.lastUpdatedMillis)
    }

    @Test
    fun parsesGeocodingResultsAccurately() {
        val sampleGeo = """
            {
              "results": [
                {
                  "name": "Vadodara",
                  "admin1": "Gujarat",
                  "country": "India",
                  "latitude": 22.3072,
                  "longitude": 73.1812
                }
              ]
            }
        """.trimIndent()
        val cities = OpenMeteoWeatherClient.parseGeocodingJson(sampleGeo)
        assertEquals(1, cities.size)
        assertEquals("Vadodara, Gujarat, India", cities.first().displayLabel)
    }

    @Test
    fun roundsForecastTemperatureAndWindAccurately() {
        val sampleJson = """
            {
              "current": {
                "temperature_2m": 29.6,
                "is_day": 0,
                "weather_code": 0,
                "wind_speed_10m": 14.8
              }
            }
        """.trimIndent()
        val snap = OpenMeteoWeatherClient.parseForecastJson(sampleJson, "Karjan", 123456789L)
        assertEquals(30, snap.tempC)
        assertEquals(15, snap.windKmh)
        assertEquals("Clear", snap.condition)
    }
}
