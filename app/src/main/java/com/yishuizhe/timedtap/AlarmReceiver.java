package com.yishuizhe.timedtap;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent.getBooleanExtra("wake_test", false)) {
            context.startForegroundService(new Intent(context, PlaybackService.class));
            return;
        }
        long id = intent.getLongExtra("schedule_id", -1);
        AppState.Schedule schedule = AlarmScheduler.find(context, id);
        if (schedule == null || !schedule.enabled) return;
        Intent service = new Intent(context, PlaybackService.class).putExtra("schedule_id", id);
        context.startForegroundService(service);
        AlarmScheduler.schedule(context, schedule);
    }
}
