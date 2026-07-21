package com.yishuizhe.timedtap;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import java.util.Calendar;
import java.util.List;

public class PlaybackService extends Service {
    private static final String CHANNEL_ID = "scheduled_playback";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock wakeLock;
    private int attempts;
    private String successEvent = "playback_success";

    @Override public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "定时执行与亮屏", NotificationManager.IMPORTANCE_HIGH);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(channel);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        successEvent = notificationEvent(intent);
        PendingIntent wakeScreen = PendingIntent.getActivity(this, 2001,
                new Intent(this, WakeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("定时点击助手")
                .setContentText("正在亮屏、解锁并执行录制操作")
                .setCategory(Notification.CATEGORY_ALARM)
                .setFullScreenIntent(wakeScreen, true)
                .setOngoing(true).build();
        startForeground(1001, notification);
        acquireWakeLock();
        try { startActivity(new Intent(this, WakeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (Exception ignored) { }
        attempts = 0;
        handler.postDelayed(this::waitForAccessibility, 1800);
        return START_NOT_STICKY;
    }

    @SuppressWarnings("deprecation")
    private void acquireWakeLock() {
        PowerManager manager = getSystemService(PowerManager.class);
        wakeLock = manager.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE, "TimedTap:Playback");
        wakeLock.acquire(3 * 60_000L);
    }

    private void waitForAccessibility() {
        TapAccessibilityService service = TapAccessibilityService.get();
        List<AppState.TapStep> steps = AppState.steps(this);
        if (service != null && !steps.isEmpty()) {
            service.unlockForPlayback(
                    () -> service.playback(steps, this::finishSuccess, this::finishFailure),
                    () -> {
                        AppState.setLastResult(this, "执行失败：上滑后仍未解锁，请确认手机没有密码");
                        finishFailure();
                    });
            return;
        }
        if (++attempts < 20) {
            handler.postDelayed(this::waitForAccessibility, 500);
        } else {
            AppState.setLastResult(this, "执行失败：无障碍服务未运行或没有录制动作");
            finishFailure();
        }
    }

    private void finishSuccess() {
        if (!AppState.notifyEnabled(this) || !OpenClawNotifier.isConfigured(this)) {
            stopSelfSafely();
            return;
        }
        OpenClawNotifier.sendSuccess(this, successEvent, notified -> {
            String current = AppState.lastResult(this);
            AppState.setLastResult(this, current + (notified ? "；微信已通知" : "；微信通知失败"));
            stopSelfSafely();
        });
    }
    private void finishFailure() { stopSelfSafely(); }

    private String notificationEvent(Intent intent) {
        Calendar now = Calendar.getInstance();
        int minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        return NotificationEvent.forExecution(intent != null && intent.hasExtra("schedule_id"), minute);
    }

    private void stopSelfSafely() {
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
