package app.forecast.weather.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Reads the UV value from an EPA record whether the value is a JSON number or numeric text. */
class EpaUvTest {

    @Test
    fun numericTextIsRead() {
        assertEquals(7, EpaUvApi.uvValue(JSONObject("""{"CITY":"BREWER","UV_VALUE":"6.6"}""")))
    }

    @Test
    fun jsonNumberIsRead() {
        assertEquals(3, EpaUvApi.uvValue(JSONObject("""{"DATE":"x","UV_INDEX":2.9}""")))
    }

    @Test
    fun recordWithoutUvIsNull() {
        assertNull(EpaUvApi.uvValue(JSONObject("""{"CITY":"BREWER","STATE":"ME"}""")))
    }
}
