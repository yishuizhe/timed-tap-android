package com.yishuizhe.timedtap;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.Set;

public final class ScheduleCalculatorTest {
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    public static void main(String[] args) {
        Set<LocalDate> holidays = new HashSet<>();
        holidays.add(LocalDate.parse("2026-09-25"));
        holidays.add(LocalDate.parse("2026-09-26"));
        holidays.add(LocalDate.parse("2026-09-27"));

        assertTime("holiday plus weekend", "2026-09-24T23:00:00+08:00[Asia/Shanghai]", 9 * 60,
                true, holidays, "2026-09-28T09:00:00+08:00[Asia/Shanghai]");
        assertTime("weekend allowed", "2026-09-25T23:00:00+08:00[Asia/Shanghai]", 9 * 60,
                false, holidays, "2026-09-26T09:00:00+08:00[Asia/Shanghai]");
        assertTime("same day upcoming", "2026-07-21T08:00:00+08:00[Asia/Shanghai]", 9 * 60,
                true, holidays, "2026-07-21T09:00:00+08:00[Asia/Shanghai]");
        assertTime("same day passed", "2026-07-21T10:00:00+08:00[Asia/Shanghai]", 9 * 60,
                true, holidays, "2026-07-22T09:00:00+08:00[Asia/Shanghai]");
        System.out.println("ScheduleCalculatorTest: 4 passed");
    }

    private static void assertTime(String name, String nowText, int minute, boolean weekdays,
                                   Set<LocalDate> holidays, String expectedText) {
        ZonedDateTime now = ZonedDateTime.parse(nowText);
        long actual = ScheduleCalculator.nextTrigger(now, minute, weekdays, holidays);
        long expected = ZonedDateTime.parse(expectedText).toInstant().toEpochMilli();
        if (actual != expected) {
            throw new AssertionError(name + ": expected " + Instant.ofEpochMilli(expected).atZone(SHANGHAI)
                    + " but was " + Instant.ofEpochMilli(actual).atZone(SHANGHAI));
        }
    }
}
