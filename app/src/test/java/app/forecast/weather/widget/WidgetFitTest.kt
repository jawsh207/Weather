package app.forecast.weather.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks that widget text is sized to stay inside the widget, with long wording and large fonts. */
class WidgetFitTest {

    /** Stands in for the phone's font, with Roboto's average letter width and line height. */
    private class FakeRuler(private val fontScale: Float = 1f) : TextRuler {
        override fun width(text: String, size: Int, bold: Boolean) = text.length * size * fontScale * if (bold) 0.5f else 0.48f
        override fun height(size: Int, bold: Boolean) = size * fontScale * 1.33f
    }

    /** The current conditions widget's lines on a Pixel 8, where the bottom one used to be cut in half. */
    private fun current(condition: String) = listOf(
        TextGroup("$condition 39°", 28, bold = true),
        TextGroup("49°/26°", 20),
        TextGroup("Feels like 33° | Dec 29, 3:22 PM", 16),
    )

    private fun assertFits(groups: List<TextGroup>, width: Float, height: Float, ruler: TextRuler) {
        val sizes = fitText(groups, width, height, ruler)
        groups.zip(sizes).forEach { (group, size) ->
            group.texts.forEach { assertTrue("$it at $size", ruler.width(it, size, group.bold) <= width) }
        }
        assertTrue("height at $sizes", stackHeight(groups, sizes, ruler) <= height)
    }

    @Test
    fun shortWordingKeepsItsFullSize() {
        assertEquals(listOf(28, 20, 16), fitText(current("Mostly Clear"), 282f, 103f, FakeRuler()))
    }

    @Test
    fun aLongConditionShrinksWithoutShrinkingTheOtherLines() {
        val sizes = fitText(current("Light Rain and Fog/Mist"), 282f, 103f, FakeRuler())
        assertTrue("condition at ${sizes[0]}", sizes[0] in 18..24)
        assertEquals(listOf(20, 16), sizes.drop(1))
    }

    @Test
    fun longConditionsFitAtEveryFontSize() {
        for (condition in listOf("Clear", "Light Rain and Fog/Mist", "Thunderstorm in Vicinity Heavy Rain")) {
            for (scale in listOf(0.85f, 1f, 1.15f, 1.3f, 1.5f, 1.8f)) {
                assertFits(current(condition), 282f, 103f, FakeRuler(scale))
            }
        }
    }

    @Test
    fun sunAndMoonFitsItsLongestPhase() {
        val groups = listOf(
            TextGroup(listOf("Sunrise 10:51 AM", "Sunset 10:28 PM"), 20, rows = 2),
            TextGroup("Waning crescent · 24%", 20, bold = true),
        )
        assertFits(groups, 142f, 99f, FakeRuler())
        assertFits(groups, 142f, 72f, FakeRuler(1.3f))
    }

    @Test
    fun rainAndUvFitsTheLongestAirCategory() {
        val groups = listOf(
            TextGroup("Rain 100% · UV 10", 22, bold = true),
            TextGroup("Air ${shortAirCategory("Unhealthy for Sensitive Groups")}", 22),
        )
        assertFits(groups, 142f, 99f, FakeRuler())
        assertTrue(fitText(groups, 142f, 99f, FakeRuler())[1] >= 12)
    }

    @Test
    fun groupsStackedOnSeveralRowsCountEachRow() {
        val group = TextGroup(listOf("a", "b"), 10, rows = 2)
        assertEquals(26.6f, stackHeight(listOf(group), listOf(10), FakeRuler()), 0.01f)
    }

    @Test
    fun textStopsShrinkingAtTheSmallestSize() {
        assertEquals(listOf(SMALLEST_TEXT), fitText(listOf(TextGroup("Far too long to fit", 20)), 10f, 5f, FakeRuler()))
    }

    @Test
    fun noTextKeepsItsSize() {
        assertEquals(listOf(12), fitText(listOf(TextGroup(emptyList(), 12)), 50f, 50f, FakeRuler()))
    }

    @Test
    fun longConditionsAreReworded() {
        val expected = mapOf(
            "Light Rain and Fog/Mist" to "Light Rain, Fog",
            "Light Snow and Fog/Mist" to "Light Snow, Fog",
            "Thunderstorm in Vicinity" to "Storms Nearby",
            "Thunderstorm in Vicinity Light Rain" to "Storms Nearby, Light Rain",
            "Thunderstorms and Rain" to "Thunderstorms",
            "Thunderstorm Light Rain and Fog/Mist" to "Thunderstorms, Fog",
            "Mostly Cloudy and Windy" to "Mostly Cloudy, Windy",
            "Light Freezing Rain and Fog/Mist" to "Freezing Rain, Fog",
        )
        expected.forEach { (full, short) -> assertEquals(short, shortCondition(full)) }
    }

    @Test
    fun wordsThatMeanMoreDangerAreKept() {
        assertEquals("Thunderstorms, Heavy Rain, Fog", shortCondition("Thunderstorms and Heavy Rain and Fog/Mist"))
        assertEquals("Thunderstorm, Heavy Rain", shortCondition("Thunderstorm Heavy Rain"))
        assertEquals("Heavy Thunderstorms", shortCondition("Heavy Thunderstorms and Rain"))
        assertEquals("Thunderstorms, Hail", shortCondition("Thunderstorms and Rain and Hail"))
        assertEquals("Thunderstorms, Freezing Rain", shortCondition("Thunderstorms and Freezing Rain"))
        assertEquals("Heavy Freezing Rain", shortCondition("Heavy Freezing Rain"))
    }

    @Test
    fun otherConditionsKeepTheirWording() {
        for (condition in listOf("Clear", "Mostly Cloudy", "Thunderstorm", "Thunderstorms", "Freezing Fog", "Showers in Vicinity", "Unavailable", "")) {
            assertEquals(condition, shortCondition(condition))
        }
    }

    @Test
    fun onlyTheLongestAirCategoryIsShortened() {
        assertEquals("Unhealthy for some", shortAirCategory("Unhealthy for sensitive groups"))
        assertEquals("Very unhealthy", shortAirCategory("Very unhealthy"))
    }
}
