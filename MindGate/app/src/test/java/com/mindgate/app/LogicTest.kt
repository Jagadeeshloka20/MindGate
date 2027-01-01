package com.mindgate.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    @Test
    fun delayGrowsAndCaps() {
        assertEquals(10, Logic.delaySeconds(10, 5, 1))
        assertEquals(20, Logic.delaySeconds(10, 5, 3))
        assertEquals(120, Logic.delaySeconds(10, 30, 50))
    }

    @Test
    fun quietHoursWrapMidnight() {
        assertTrue(Logic.inQuietHours(23 * 60 + 30, 23 * 60, 6 * 60))
        assertTrue(Logic.inQuietHours(2 * 60, 23 * 60, 6 * 60))
        assertFalse(Logic.inQuietHours(12 * 60, 23 * 60, 6 * 60))
        assertFalse(Logic.inQuietHours(100, 500, 500))
    }

    @Test
    fun streakStopsAtFirstMiss() {
        assertEquals(2, Logic.streak(listOf(true, true, false, true)))
        assertEquals(0, Logic.streak(emptyList()))
    }

    @Test
    fun brainStateGetsWorse() {
        assertEquals("Fresh", Logic.brainState(0).second)
        assertEquals("Brain rot", Logic.brainState(500).second)
    }
}
