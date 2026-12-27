package com.sam.sokoun;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Arabic counts: one, two, three to ten, and eleven and above each take a form. */
public class PluralTest {

    @Test public void appCountsAgreeWithTheNumber() {
        assertEquals("ولا تطبيق", Fmt.apps(0));
        assertEquals("تطبيق واحد", Fmt.apps(1));
        assertEquals("تطبيقين", Fmt.apps(2));
        assertEquals("3 تطبيقات", Fmt.apps(3));
        assertEquals("4 تطبيقات", Fmt.apps(4));
        assertEquals("10 تطبيقات", Fmt.apps(10));
        assertEquals("11 تطبيق", Fmt.apps(11));
        assertEquals("127 تطبيق", Fmt.apps(127));
    }

    @Test public void scheduleCountsAgreeWithTheNumber() {
        assertEquals("جدول واحد", Fmt.schedules(1));
        assertEquals("جدولين", Fmt.schedules(2));
        assertEquals("3 جداول", Fmt.schedules(3));
        assertEquals("11 جدول", Fmt.schedules(11));
    }

    @Test public void minuteAndHourCountsAgreeWithTheNumber() {
        assertEquals("دقيقة واحدة", Fmt.minutes(1));
        assertEquals("دقيقتين", Fmt.minutes(2));
        assertEquals("5 دقايق", Fmt.minutes(5));
        assertEquals("15 دقيقة", Fmt.minutes(15));
        assertEquals("ساعة", Fmt.hours(1));
        assertEquals("ساعتين", Fmt.hours(2));
        assertEquals("3 ساعات", Fmt.hours(3));
        assertEquals("3 ساعات", Fmt.durMinutes(180));
        assertEquals("ساعة و5 دقايق", Fmt.durMinutes(65));
        assertEquals("25 دقيقة", Fmt.durMinutes(25));
    }

    @Test public void theBlockCountLineAgreesWithTheNumber() {
        assertEquals("محاولة واحدة اتمنعت", Fmt.attemptsLabel(1));
        assertEquals("محاولتين اتصال اتمنعت", Fmt.attemptsLabel(2));
        assertEquals("محاولات اتصال اتمنعت", Fmt.attemptsLabel(4));
        assertEquals("محاولة اتصال اتمنعت", Fmt.attemptsLabel(11));
        assertEquals("محاولة اتصال اتمنعت", Fmt.attemptsLabel(0));
    }

    @Test public void noArabicIndicDigitReachesAWording() {
        // Arabic-Indic digits reorder around a colon in RTL text, so they stay out of the UI.
        String arabicIndic = ".*[\u0660-\u0669].*";
        for (int n = 0; n <= 300; n++) {
            for (String s : new String[]{Fmt.apps(n), Fmt.schedules(n), Fmt.num(n),
                    Fmt.attemptsLabel(n), Fmt.minutes(n + 1), Fmt.hours(n + 1)}) {
                assertFalse("arabic-indic digit in: " + s, s.matches(arabicIndic));
            }
        }
    }

    @Test public void clockUsesWesternDigitsAndTwelveHourForm() {
        assertEquals("9:00 ص", Fmt.time(9 * 60));
        assertEquals("5:05 م", Fmt.time(17 * 60 + 5));
        assertEquals("12:00 ص", Fmt.time(0));
        assertEquals("12:00 م", Fmt.time(12 * 60));
        assertEquals("11:30 م", Fmt.time(23 * 60 + 30));
    }

    @Test public void countdownUsesWesternDigits() {
        assertEquals("24:38", Fmt.dur(24 * 60_000L + 38_000L));
        assertEquals("1:02:03", Fmt.dur(3_723_000L));
        assertEquals("12:34", Fmt.digits("12:34"));
    }
}
