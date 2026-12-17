package com.omepikya.commandcenter.launcher;

import org.junit.Test;

import java.util.Calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FocusScheduleCalculatorTest {

    @Test
    public void acceptsValidWeeklyScheduleValues() {
        assertTrue(FocusScheduleCalculator.isValid(0b0011111, 9, 0, 25));
        assertTrue(FocusScheduleCalculator.isValid(0b1000000, 23, 59, 180));
    }

    @Test
    public void rejectsEmptyDaysAndOutOfRangeValues() {
        assertFalse(FocusScheduleCalculator.isValid(0, 9, 0, 25));
        assertFalse(FocusScheduleCalculator.isValid(128, 9, 0, 25));
        assertFalse(FocusScheduleCalculator.isValid(1, 24, 0, 25));
        assertFalse(FocusScheduleCalculator.isValid(1, 9, 60, 25));
        assertFalse(FocusScheduleCalculator.isValid(1, 9, 0, 181));
    }

    @Test
    public void picksTodayWhenSelectedTimeIsStillAhead() {
        Calendar now = date(2026, Calendar.DECEMBER, 14, 8, 0);
        Calendar expected = date(2026, Calendar.DECEMBER, 14, 9, 0);

        long actual = FocusScheduleCalculator.nextTriggerMillis(
                now.getTimeInMillis(), 0b0000001, 9, 0
        );
        assertEquals(expected.getTimeInMillis(), actual);
    }

    @Test
    public void skipsTodayWhenSelectedTimeHasPassed() {
        Calendar now = date(2026, Calendar.DECEMBER, 14, 10, 0);
        Calendar expected = date(2026, Calendar.DECEMBER, 16, 9, 0);

        long actual = FocusScheduleCalculator.nextTriggerMillis(
                now.getTimeInMillis(), 0b0000101, 9, 0
        );
        assertEquals(expected.getTimeInMillis(), actual);
    }

    @Test
    public void exactCurrentMinuteMovesToNextSelectedWeekday() {
        Calendar now = date(2026, Calendar.DECEMBER, 14, 9, 0);
        Calendar expected = date(2026, Calendar.DECEMBER, 21, 9, 0);

        long actual = FocusScheduleCalculator.nextTriggerMillis(
                now.getTimeInMillis(), 0b0000001, 9, 0
        );
        assertEquals(expected.getTimeInMillis(), actual);
    }

    private Calendar date(int year, int month, int day, int hour, int minute) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(year, month, day, hour, minute, 0);
        return calendar;
    }
}
