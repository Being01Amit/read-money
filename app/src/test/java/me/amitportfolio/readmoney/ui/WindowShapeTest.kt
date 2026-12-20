package me.amitportfolio.readmoney.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/** The edges of the design's window sizes. */
class WindowShapeTest {
    private fun at(width: Int, height: Int = 900) = WindowShape(width.dp, height.dp).run { listOf(hasRail, hasTwoPanes, showsFilters, usesDialogs) }

    @Test fun eachWidthHasItsLayout() {
        assertEquals(listOf(false, false, false, false), at(599))
        assertEquals(listOf(true, false, false, true), at(600))
        assertEquals(listOf(true, false, false, true), at(839))
        assertEquals(listOf(true, true, false, true), at(840))
        assertEquals(listOf(true, true, false, true), at(1199))
        assertEquals(listOf(true, true, true, true), at(1200))
    }

    @Test fun aLowWindowHasItsTabsAtTheSide() {
        assertEquals(true, WindowShape(560.dp, 479.dp).hasRail)
        assertEquals(false, WindowShape(560.dp, 480.dp).hasRail)
        assertEquals(false, WindowShape(832.dp, 384.dp).hasFormDialogs)
    }
}
