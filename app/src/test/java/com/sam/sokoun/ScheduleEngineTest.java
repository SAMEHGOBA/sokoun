package com.sam.sokoun;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ScheduleEngineTest {

    private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

    private static ZonedDateTime at(int y, int m, int d, int h, int min) {
        return LocalDateTime.of(y, m, d, h, min).atZone(CAIRO);
    }

    private static Schedule weekdays(int startMin, int endMin) {
        Schedule s = new Schedule("شغل", 0x1F, startMin, endMin); // Mon-Fri
        return s;
    }

    @Test public void insideTheWindow() {
        List<Schedule> list = Collections.singletonList(weekdays(9 * 60, 17 * 60));
        // 2026-12-25 is a Friday
        assertTrue(ScheduleEngine.activeNow(list, at(2026, 12, 25, 10, 0)));
        assertFalse(ScheduleEngine.activeNow(list, at(2026, 12, 25, 18, 0)));
        // Thursday 2026-12-24
        assertTrue(ScheduleEngine.activeNow(list, at(2026, 12, 24, 16, 59)));
        assertFalse(ScheduleEngine.activeNow(list, at(2026, 12, 24, 8, 59)));
    }

    @Test public void disabledScheduleNeverRuns() {
        Schedule s = weekdays(0, 24 * 60 - 1);
        s.enabled = false;
        assertFalse(ScheduleEngine.activeNow(Collections.singletonList(s), at(2026, 12, 24, 12, 0)));
    }

    @Test public void windowCrossingMidnightIsStillRunningAfterMidnight() {
        // Thursday 22:00 -> 02:00
        Schedule s = new Schedule("ليل", 1 << 3, 22 * 60, 2 * 60);
        List<Schedule> list = Collections.singletonList(s);
        assertTrue(ScheduleEngine.activeNow(list, at(2026, 12, 24, 23, 30)));
        // 2026-12-25 01:00 is still inside Thursday's window
        assertTrue(ScheduleEngine.activeNow(list, at(2026, 12, 25, 1, 0)));
        assertFalse(ScheduleEngine.activeNow(list, at(2026, 12, 25, 3, 0)));
    }

    @Test public void equalStartAndEndMeansAllDay() {
        Schedule s = new Schedule("دايم", 0x7F, 0, 0);
        assertEquals(24 * 60, s.durationMinutes());
        assertTrue(ScheduleEngine.activeNow(Collections.singletonList(s), at(2026, 12, 25, 3, 14)));
    }

    @Test public void nextChangeFindsTheEndOfTheRunningWindow() {
        List<Schedule> list = Collections.singletonList(weekdays(9 * 60, 17 * 60));
        ZonedDateTime now = at(2026, 12, 24, 10, 0); // Thursday inside the window
        long next = ScheduleEngine.nextChangeAt(list, now);
        assertEquals(at(2026, 12, 24, 17, 0).toInstant().toEpochMilli(), next);
    }

    @Test public void nextChangeFindsTomorrowsStartAfterTheWindow() {
        // Monday to Thursday only, so Friday really is off
        Schedule monToThu = new Schedule("شغل", 0x0F, 9 * 60, 17 * 60);
        List<Schedule> list = Collections.singletonList(monToThu);
        ZonedDateTime now = at(2026, 12, 24, 18, 0); // Thursday evening
        long next = ScheduleEngine.nextChangeAt(list, now);
        assertEquals(at(2026, 12, 28, 9, 0).toInstant().toEpochMilli(), next);
    }

    @Test public void nextChangeStaysOnFridayWhenFridayIsOn() {
        List<Schedule> list = Collections.singletonList(weekdays(9 * 60, 17 * 60));
        long next = ScheduleEngine.nextChangeAt(list, at(2026, 12, 24, 18, 0));
        assertEquals(at(2026, 12, 25, 9, 0).toInstant().toEpochMilli(), next);
    }

    @Test public void nextStartSkipsDaysThatAreOff() {
        List<Schedule> list = Collections.singletonList(weekdays(9 * 60, 17 * 60));
        long next = ScheduleEngine.nextStartAt(list, at(2026, 12, 25, 12, 0)); // Friday
        assertEquals(at(2026, 12, 28, 9, 0).toInstant().toEpochMilli(), next);
    }

    @Test public void noSchedulesMeansNoBoundary() {
        assertEquals(0L, ScheduleEngine.nextChangeAt(new ArrayList<Schedule>(), at(2026, 12, 25, 12, 0)));
        assertNull(ScheduleEngine.activeRule(new ArrayList<Schedule>(), at(2026, 12, 25, 12, 0)));
    }

    @Test public void theActiveRuleIsTheOneNamed() {
        Schedule a = new Schedule("صباح", 0x7F, 8 * 60, 10 * 60);
        Schedule b = new Schedule("ضهر", 0x7F, 10 * 60, 14 * 60);
        List<Schedule> list = new ArrayList<>();
        list.add(a);
        list.add(b);
        Schedule active = ScheduleEngine.activeRule(list, at(2026, 12, 25, 11, 0));
        assertNotNull(active);
        assertEquals("ضهر", active.name);
    }

    @Test public void scheduleSurvivesAJsonRoundTrip() {
        Schedule s = new Schedule("مذاكرة", 0x2A, 13 * 60 + 15, 15 * 60 + 45);
        String json = Schedule.toJson(Collections.singletonList(s));
        List<Schedule> back = Schedule.parse(json);
        assertEquals(1, back.size());
        assertEquals("مذاكرة", back.get(0).name);
        assertEquals(0x2A, back.get(0).dayMask);
        assertEquals(13 * 60 + 15, back.get(0).startMin);
        assertEquals(15 * 60 + 45, back.get(0).endMin);
        assertEquals(s.id, back.get(0).id);
    }

    @Test public void brokenJsonIsIgnoredInsteadOfCrashing() {
        assertEquals(0, Schedule.parse("not json").size());
        assertEquals(0, Schedule.parse(null).size());
        assertEquals(0, Schedule.parse("[1,2,3]").size());
    }
}
