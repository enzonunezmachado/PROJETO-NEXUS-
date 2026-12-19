package com.nexus.app

import com.nexus.app.ui.theme.NexusWindowWidthClass
import com.nexus.app.ui.theme.resolveNexusLayoutMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexusAdaptiveLayoutTest {

    @Test
    fun compactPhone320dp_usesCompactPaddingAnd44dpTouchFloor() {
        val m = resolveNexusLayoutMetrics(widthDp = 320, heightDp = 640)
        assertEquals(NexusWindowWidthClass.COMPACT, m.widthClass)
        assertTrue(m.isUltraCompactPhone)
        assertFalse(m.isLandscape)
        assertFalse(m.isShortLandscape)
        assertEquals(12, m.horizontalPaddingDp)
        assertEquals(1, m.cardGridColumns)
        assertEquals(44, m.minTouchTargetDp)
        assertEquals(112, m.dockBottomClearanceDp)
    }

    @Test
    fun standardPhonePortrait_uses16dpPaddingAnd48dpTouchFloor() {
        val m = resolveNexusLayoutMetrics(widthDp = 390, heightDp = 844)
        assertEquals(NexusWindowWidthClass.COMPACT, m.widthClass)
        assertFalse(m.isUltraCompactPhone)
        assertFalse(m.isLandscape)
        assertEquals(16, m.horizontalPaddingDp)
        assertEquals(1, m.cardGridColumns)
        assertEquals(48, m.minTouchTargetDp)
        assertEquals(8, m.actionSpacingDp)
    }

    @Test
    fun phoneLandscape_detectsShortLandscapeAndReducesDockClearance() {
        val m = resolveNexusLayoutMetrics(widthDp = 844, heightDp = 390)
        assertEquals(NexusWindowWidthClass.EXPANDED, m.widthClass)
        assertTrue(m.isLandscape)
        assertTrue(m.isShortLandscape)
        assertEquals(2, m.cardGridColumns)
        assertEquals(86, m.dockBottomClearanceDp)
        assertEquals(48, m.minTouchTargetDp)
    }

    @Test
    fun foldableUnfolded_usesMediumClassAndTwoColumnsAt680dp() {
        val m = resolveNexusLayoutMetrics(widthDp = 700, heightDp = 840)
        assertEquals(NexusWindowWidthClass.MEDIUM, m.widthClass)
        assertFalse(m.isLandscape)
        assertEquals(20, m.horizontalPaddingDp)
        assertEquals(2, m.cardGridColumns)
        assertTrue(m.useTwoColumnContent)
    }

    @Test
    fun largeTablet_usesExpandedClassAndThreeColumns() {
        val m = resolveNexusLayoutMetrics(widthDp = 1120, heightDp = 800)
        assertEquals(NexusWindowWidthClass.EXPANDED, m.widthClass)
        assertTrue(m.isLandscape)
        assertFalse(m.isShortLandscape)
        assertEquals(24, m.horizontalPaddingDp)
        assertEquals(3, m.cardGridColumns)
        assertEquals(112, m.dockBottomClearanceDp)
    }
}
