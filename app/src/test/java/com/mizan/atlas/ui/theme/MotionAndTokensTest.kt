package com.mizan.atlas.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionAndTokensTest {
    @Test
    fun motionDurationsAreOrdered() {
        assertTrue(Motion.FAST_MS < Motion.STANDARD_MS)
        assertTrue(Motion.STANDARD_MS < Motion.EMPHASIZED_MS)
    }

    @Test
    fun severityColorClampsOutOfRangeLevels() {
        assertEquals(AtlasColors.Severity0, AtlasColors.severityColor(-1))
        assertEquals(AtlasColors.Severity4, AtlasColors.severityColor(9))
    }
}
