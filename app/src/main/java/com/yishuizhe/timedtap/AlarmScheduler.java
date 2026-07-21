package com.yishuizhe.timedtap;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;

final class AlarmScheduler {
    private AlarmScheduler() { }

    static boolean rescheduleAll(Context context) {
        boolean ok = true;
        for (AppState.Schedule schedule : AppState.schedules(context)) {
            cancel(context, schedule.id);
            if (schedule.enabled) ok &= schedule(context, schedule);
        }
        return ok;
    }

    static boolean schedule(Context context, AppState.Schedule schedule) {
        AlarmManager manager = context.getSystemService(AlarmManager.class);
        if (Build.VERSION.SDK_INT >= 31 && !manager.canScheduleExactAlarms()) return false;
        long triggerAt = nextTrigger(context, schedule);
        if (triggerAt <= 0) return false;
        PendingIntent operation = PendingIntent.getBroadcast(context, requestCode(schedule.id),
                new Intent(context, AlarmReceiver.class).putExtra("schedule_id", schedule.id),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation);
        return true;
    }

    static boolean scheduleTest(Context context, int seconds) {
        AlarmManager manager = context.getSystemService(AlarmManager.class);
        if (Build.VERSION.SDK_INT >= 31 && !manager.canScheduleExactAlarms()) return false;
        PendingIntent operation = PendingIntent.getBroadcast(context, 909090,
                new Intent(context, AlarmReceiver.class).putExtra("wake_test", true),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + seconds * 1000L, operation);
        return true;
    }

    static void cancel(Context context, long id) {
        PendingIntent operation = PendingIntent.getBroadcast(context, requestCode(id),
                new Intent(context, AlarmReceiver.class), PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (operation != null) context.getSystemService(AlarmManager.class).cancel(operation);
    }

    static long nextTrigger(Context context, AppState.Schedule schedule) {
        ZonedDateTime now = ZonedDateTime.now();
        Set<LocalDate> holidays = AppState.holidays(context);
        if (schedule.randomWindow) {
            return ScheduleCalculator.nextRandomTrigger(now, schedule.id, schedule.minuteOfDay,
                    schedule.endMinuteOfDay, schedule.weekdaysOnly, holidays);
        }
        return ScheduleCalculator.nextTrigger(now, schedule.minuteOfDay, schedule.weekdaysOnly, holidays);
    }

    static AppState.Schedule find(Context context, long id) {
        List<AppState.Schedule> schedules = AppState.schedules(context);
        for (AppState.Schedule schedule : schedules) if (schedule.id == id) return schedule;
        return null;
    }

    private static int requestCode(long id) { return (int) (id ^ (id >>> 32)); }
}
