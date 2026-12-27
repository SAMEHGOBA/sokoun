package com.sam.sokoun;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.List;

/**
 * Decides whether a recurring schedule is running right now, and when the next
 * start-or-end boundary happens. Pure Java so it can be tested off-device.
 */
public final class ScheduleEngine {

    private ScheduleEngine() {}

    public static boolean activeNow(List<Schedule> list, ZonedDateTime now) {
        return activeRule(list, now) != null;
    }

    /** The running schedule, or null. */
    public static Schedule activeRule(List<Schedule> list, ZonedDateTime now) {
        if (list == null) return null;
        LocalDateTime t = now.toLocalDateTime();
        for (Schedule s : list) {
            if (s == null || !s.enabled) continue;
            if (covers(s, t)) return s;
        }
        return null;
    }

    private static boolean covers(Schedule s, LocalDateTime t) {
        LocalDate today = t.toLocalDate();
        LocalTime lt = t.toLocalTime();
        int minutes = lt.getHour() * 60 + lt.getMinute();

        if (s.runsOn(today.getDayOfWeek())) {
            if (s.durationMinutes() >= 24 * 60) return true;
            if (s.endMin > s.startMin) {
                if (minutes >= s.startMin && minutes < s.endMin) return true;
            } else {
                // runs past midnight: today from startMin to 24:00
                if (minutes >= s.startMin) return true;
            }
        }
        // yesterday's occurrence spilling into today
        LocalDate yesterday = today.minusDays(1);
        if (s.endMin < s.startMin && s.runsOn(yesterday.getDayOfWeek())) {
            if (minutes < s.endMin) return true;
        }
        return false;
    }

    /**
     * Epoch millis of the next moment a schedule starts or ends after {@code now},
     * or 0 when there are no enabled schedules.
     */
    public static long nextChangeAt(List<Schedule> list, ZonedDateTime now) {
        if (list == null) return 0L;
        long best = 0L;
        LocalDate today = now.toLocalDate();
        for (Schedule s : list) {
            if (s == null || !s.enabled) continue;
            for (int d = -1; d <= 8; d++) {
                LocalDate day = today.plusDays(d);
                if (!s.runsOn(day.getDayOfWeek())) continue;
                ZonedDateTime start = day.atTime(s.startMin / 60, s.startMin % 60).atZone(now.getZone());
                ZonedDateTime end = start.plusMinutes(s.durationMinutes());
                for (ZonedDateTime candidate : new ZonedDateTime[]{start, end}) {
                    long ms = candidate.toInstant().toEpochMilli();
                    if (ms > now.toInstant().toEpochMilli() && (best == 0L || ms < best)) best = ms;
                }
            }
        }
        return best;
    }

    /** True when the schedule's window is running at the given wall clock. */
    public static boolean isRunning(Schedule s, ZonedDateTime now) {
        return s != null && s.enabled && covers(s, now.toLocalDateTime());
    }

    /** Next boundary for one schedule. */
    public static long nextChangeAt(Schedule s, ZonedDateTime now) {
        return nextChangeAt(java.util.Collections.singletonList(s), now);
    }

    /** Epoch millis of the next time a schedule starts (not ends) after now, or 0. */
    public static long nextStartAt(List<Schedule> list, ZonedDateTime now) {
        if (list == null) return 0L;
        long best = 0L;
        long nowMs = now.toInstant().toEpochMilli();
        LocalDate today = now.toLocalDate();
        for (Schedule s : list) {
            if (s == null || !s.enabled) continue;
            for (int d = 0; d <= 8; d++) {
                LocalDate day = today.plusDays(d);
                if (!s.runsOn(day.getDayOfWeek())) continue;
                long ms = day.atTime(s.startMin / 60, s.startMin % 60).atZone(now.getZone())
                        .toInstant().toEpochMilli();
                if (ms > nowMs && (best == 0L || ms < best)) best = ms;
            }
        }
        return best;
    }

    public static DayOfWeek dayOf(int dowIndex) { return DayOfWeek.of(dowIndex + 1); }
}
