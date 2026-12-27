package com.sam.sokoun;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Calendar;

/**
 * Arabic wording and number formatting.
 *
 * Arabic changes the noun with the number: one, two, three to ten, and eleven
 * and above each take a different form. Every count in the app goes through
 * here so no screen can print "4 تطبيق".
 */
public final class Fmt {

    public static final String[] DAY_NAMES = {
            "السبت", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة"
    };
    public static final String[] MONTHS = {
            "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    };

    private Fmt() {}

    public static ZoneId zone() { return ZoneId.systemDefault(); }

    /**
     * Numbers stay in Western digits on purpose. A clock time built from
     * Arabic-Indic digits reorders around its colon in a right-to-left
     * paragraph ("5:00" coming out as "00:5"), so Arabic-Indic digits cannot be
     * used safely for times or countdowns, and mixing the two styles across one
     * screen reads worse than either choice alone. The grammar below is what
     * makes the Arabic correct; the digits stay Western, as in Sam's other apps.
     */
    public static String digits(String latin) {
        return latin == null ? "" : latin;
    }

    public static String num(long n) { return digits(String.valueOf(n)); }

    // ---- counted nouns -------------------------------------------------

    /** 1 تطبيق واحد، 2 تطبيقين، 3–10 تطبيقات، 11+ تطبيق. */
    public static String apps(int n) {
        if (n == 0) return "ولا تطبيق";
        if (n == 1) return "تطبيق واحد";
        if (n == 2) return "تطبيقين";
        if (n <= 10) return num(n) + " تطبيقات";
        return num(n) + " تطبيق";
    }

    /** 1 جدول واحد، 2 جدولين، 3–10 جداول، 11+ جدول. */
    public static String schedules(int n) {
        if (n == 0) return "ولا جدول";
        if (n == 1) return "جدول واحد";
        if (n == 2) return "جدولين";
        if (n <= 10) return num(n) + " جداول";
        return num(n) + " جدول";
    }

    /** The line under a block count. */
    public static String attemptsLabel(int n) {
        if (n == 1) return "محاولة واحدة اتمنعت";
        if (n == 2) return "محاولتين اتصال اتمنعت";
        if (n >= 3 && n <= 10) return "محاولات اتصال اتمنعت";
        return "محاولة اتصال اتمنعت";
    }

    /** 1 ساعة، 2 ساعتين، 3–10 ساعات، 11+ ساعة. */
    public static String hours(int h) {
        if (h == 1) return "ساعة";
        if (h == 2) return "ساعتين";
        if (h <= 10) return num(h) + " ساعات";
        return num(h) + " ساعة";
    }

    /** 1 دقيقة واحدة، 2 دقيقتين، 3–10 دقايق، 11+ دقيقة. */
    public static String minutes(int m) {
        if (m == 1) return "دقيقة واحدة";
        if (m == 2) return "دقيقتين";
        if (m <= 10) return num(m) + " دقايق";
        return num(m) + " دقيقة";
    }

    public static String durMinutes(int total) {
        if (total < 60) return minutes(total);
        int h = total / 60;
        int m = total % 60;
        if (m == 0) return hours(h);
        return hours(h) + " و" + minutes(m);
    }

    // ---- clock and duration --------------------------------------------

    /** Index 0 = Saturday ... 6 = Friday, the way the week is read in Egypt. */
    public static int weekIndex(DayOfWeek d) {
        switch (d) {
            case SATURDAY: return 0;
            case SUNDAY: return 1;
            case MONDAY: return 2;
            case TUESDAY: return 3;
            case WEDNESDAY: return 4;
            case THURSDAY: return 5;
            default: return 6;
        }
    }

    /** Schedule day bits use DayOfWeek (Monday = bit 0); the UI starts at Saturday. */
    public static int uiIndexToBit(int ui) {
        int[] map = {5, 6, 0, 1, 2, 3, 4}; // Sat,Sun,Mon,Tue,Wed,Thu,Fri
        return map[ui];
    }

    public static String dayName(int bitIndex) { return DAY_NAMES[weekIndex(DayOfWeek.of(bitIndex + 1))]; }

    public static String time(int minutes) {
        int h = (minutes / 60) % 24;
        int m = minutes % 60;
        String suffix = h < 12 ? "ص" : "م";
        int h12 = h % 12;
        if (h12 == 0) h12 = 12;
        return digits(h12 + ":" + (m < 10 ? "0" + m : String.valueOf(m))) + " " + suffix;
    }

    public static String clock(long epochMs) {
        ZonedDateTime t = Instant.ofEpochMilli(epochMs).atZone(zone());
        return time(t.getHour() * 60 + t.getMinute());
    }

    public static String dur(long ms) {
        if (ms < 0) ms = 0;
        long total = ms / 1000;
        long h = total / 3600;
        long m = (total % 3600) / 60;
        long s = total % 60;
        if (h > 0) return digits(h + ":" + two(m) + ":" + two(s));
        return digits(m + ":" + two(s));
    }

    private static String two(long v) { return v < 10 ? "0" + v : String.valueOf(v); }

    public static String daysSummary(int dayMask) {
        if (dayMask == 0x7F) return "كل يوم";
        if (dayMask == 0) return "مفيش أيام";
        if (dayMask == 0x3E) return "أيام الأسبوع";            // Mon-Fri
        StringBuilder sb = new StringBuilder();
        for (int ui = 0; ui < 7; ui++) {
            int bit = uiIndexToBit(ui);
            if ((dayMask & (1 << bit)) != 0) {
                if (sb.length() > 0) sb.append("، ");
                sb.append(DAY_NAMES[ui]);
            }
        }
        return sb.toString();
    }

    public static String dayLabel(long epochMs) {
        ZonedDateTime t = Instant.ofEpochMilli(epochMs).atZone(zone());
        LocalDate today = LocalDate.now(zone());
        LocalDate d = t.toLocalDate();
        if (d.equals(today)) return "النهاردة";
        if (d.equals(today.minusDays(1))) return "امبارح";
        return DAY_NAMES[weekIndex(d.getDayOfWeek())] + " " + num(d.getDayOfMonth()) + " " + MONTHS[d.getMonthValue() - 1];
    }

    public static long startOfToday() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
}
