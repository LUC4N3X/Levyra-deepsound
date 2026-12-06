package com.luc4n3x.levyra.ui.library

import org.junit.Assert.assertEquals
import org.junit.Test

class AtelierMastheadCollapseTest {
    @Test
    fun mastheadFollowsTheFirstItemOnly() {
        assertEquals(0, atelierMastheadCollapse(null, 0, 900))
        assertEquals(0, atelierMastheadCollapse(0, 0, 900))
        assertEquals(350, atelierMastheadCollapse(0, -350, 900))
        assertEquals(900, atelierMastheadCollapse(0, -1400, 900))
    }

    @Test
    fun mastheadStaysCollapsedWhileScrollingBackUpMidList() {
        assertEquals(900, atelierMastheadCollapse(12, -40, 900))
        assertEquals(900, atelierMastheadCollapse(2, 0, 900))
    }

    @Test
    fun ignoresUnmeasuredMasthead() {
        assertEquals(0, atelierMastheadCollapse(5, 0, 0))
    }
}
