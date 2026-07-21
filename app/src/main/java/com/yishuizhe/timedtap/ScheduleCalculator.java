package com.yishuizhe.timedtap;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.SplittableRandom;
import java.util.Set;

final class ScheduleCalculator {
    private ScheduleCalculator() { }

    static long nextTrigger(ZonedDateTime now, int minuteOfDay, boolean weekdaysOnly, Set<LocalDate> holidays) {
        for (int offset = 0; offset <= 370; offset++) {
            LocalDate date = now.toLocalDate().plusDays(offset);
            if (weekdaysOnly) {
                DayOfWeek day = date.getDayOfWeek();
                if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY || holidays.contains(date)) continue;
            }
            ZonedDateTime candidate = date.atStartOfDay(now.getZone()).plusMinutes(minuteOfDay);
            if (candidate.isAfter(now.plusSeconds(2))) return candidate.toInstant().toEpochMilli();
        }
        return -1;
    }

    static long nextRandomTrigger(ZonedDateTime now, long scheduleId, int startMinute, int endMinute,
                                  boolean weekdaysOnly, Set<LocalDate> holidays) {
        if (endMinute <= startMinute) return -1;
        for (int offset = 0; offset <= 370; offset++) {
            LocalDate date = now.toLocalDate().plusDays(offset);
            if (isExcluded(date, weekdaysOnly, holidays)) continue;
            int minute = randomMinute(scheduleId, date, startMinute, endMinute);
            ZonedDateTime candidate = date.atStartOfDay(now.getZone()).plusMinutes(minute);
            if (candidate.isAfter(now.plusSeconds(2))) return candidate.toInstant().toEpochMilli();
        }
        return -1;
    }

    static int randomMinute(long scheduleId, LocalDate date, int startMinute, int endMinute) {
        int range = endMinute - startMinute;
        if (range <= 0) return startMinute;
        long seed = scheduleId ^ (date.toEpochDay() * 0x9E3779B97F4A7C15L);
        return startMinute + new SplittableRandom(seed).nextInt(range);
    }

    private static boolean isExcluded(LocalDate date, boolean weekdaysOnly, Set<LocalDate> holidays) {
        if (!weekdaysOnly) return false;
        DayOfWeek day = date.getDayOfWeek();
        return day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY || holidays.contains(date);
    }
}
