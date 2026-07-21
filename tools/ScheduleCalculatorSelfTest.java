package com.yishuizhe.timedtap;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.Set;

public final class ScheduleCalculatorSelfTest {
    public static void main(String[] args) {
        LocalDate first = LocalDate.of(2026, 7, 22);
        int stable = ScheduleCalculator.randomMinute(12345L, first, 480, 540);
        if (stable != ScheduleCalculator.randomMinute(12345L, first, 480, 540)) {
            throw new AssertionError("same day selection changed");
        }

        Set<Integer> selections = new HashSet<>();
        for (int day = 0; day < 30; day++) {
            int minute = ScheduleCalculator.randomMinute(12345L, first.plusDays(day), 480, 540);
            if (minute < 480 || minute >= 540) throw new AssertionError("selection outside window");
            selections.add(minute);
        }
        if (selections.size() < 2) throw new AssertionError("selection did not vary by day");

        ZoneId zone = ZoneId.of("Asia/Shanghai");
        ZonedDateTime beforeWindow = ZonedDateTime.of(2026, 7, 22, 7, 0, 0, 0, zone);
        long trigger = ScheduleCalculator.nextRandomTrigger(
                beforeWindow, 12345L, 480, 540, false, Set.of());
        ZonedDateTime selected = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(trigger), zone);
        if (!selected.toLocalDate().equals(first) || selected.getHour() != 8) {
            throw new AssertionError("next trigger is not inside today's window");
        }
    }
}
