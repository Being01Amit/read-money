package me.amitportfolio.readmoney.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class TabWidthsTest {
    private val names = listOf(30f, 66f, 42f, 50f)

    @Test fun spareRoomIsSharedEqually() = assertEquals(listOf(48f, 84f, 60f, 68f), tabWidths(names, 260f, 48f))

    @Test fun aShortNameKeepsRoomToTapAndTheOthersShareTheRest() {
        val widths = tabWidths(names, 216f, 48f)
        assertEquals(216f, widths.sum(), 0.01f)
        assertEquals(48f, widths[0], 0f)
        assertEquals(48f, widths[2], 0f)
        assertEquals(68f, widths[1], 0.01f)
    }

    @Test fun withTooLittleRoomAllAreEqual() = assertEquals(listOf(40f, 40f, 40f, 40f), tabWidths(names, 160f, 48f))
}
