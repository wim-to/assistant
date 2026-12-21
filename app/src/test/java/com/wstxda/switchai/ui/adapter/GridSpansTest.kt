package com.wstxda.switchai.ui.adapter

import org.junit.Assert.assertEquals
import org.junit.Test

class GridSpansTest {

    private fun spans(vararg wide: Boolean) = AssistantSelectorAdapter.gridSpans(wide.toList()).toList()

    @Test
    fun `plain apps share a row and one left over takes the whole row`() {
        assertEquals(listOf(1, 1, 2), spans(false, false, false))
    }

    @Test
    fun `an app before a wide one doesn't leave a gap`() {
        assertEquals(listOf(2, 2, 1, 1), spans(false, true, false, false))
    }
}
