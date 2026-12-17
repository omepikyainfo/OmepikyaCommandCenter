package com.omepikya.commandcenter.launcher;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ScreenTimeActivityTest {

    @Test
    public void formatsMinutesBelowOneHour() {
        assertEquals("42 min", ScreenTimeActivity.formatDuration(42L * 60L * 1000L));
    }

    @Test
    public void formatsWholeHours() {
        assertEquals("2 hr", ScreenTimeActivity.formatDuration(120L * 60L * 1000L));
    }

    @Test
    public void formatsHoursAndMinutes() {
        assertEquals("1 hr 5 min", ScreenTimeActivity.formatDuration(65L * 60L * 1000L));
    }

    @Test
    public void formatsSubMinuteDurations() {
        assertEquals("Less than 1 min", ScreenTimeActivity.formatDuration(59_999L));
    }

    @Test
    public void clampsNegativeDurationsToZero() {
        assertEquals("Less than 1 min", ScreenTimeActivity.formatDuration(-1L));
    }
}
