package com.omepikya.commandcenter.launcher;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FocusSessionFormatterTest {

    @Test
    public void formatsFullMinutes() {
        assertEquals("25:00", FocusSessionFormatter.formatRemaining(25L * 60L * 1000L));
    }

    @Test
    public void roundsPartialSecondsUp() {
        assertEquals("01:01", FocusSessionFormatter.formatRemaining(60_001L));
    }

    @Test
    public void clampsNegativeTimeToZero() {
        assertEquals("00:00", FocusSessionFormatter.formatRemaining(-1L));
    }

    @Test
    public void acceptsOnlyPositiveDurationsUpToThreeHours() {
        assertTrue(FocusSessionFormatter.isAllowedDuration(25));
        assertTrue(FocusSessionFormatter.isAllowedDuration(180));
        assertFalse(FocusSessionFormatter.isAllowedDuration(0));
        assertFalse(FocusSessionFormatter.isAllowedDuration(181));
    }
}
