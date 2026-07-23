package com.yishuizhe.timedtap;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.KeyguardManager;
import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Build;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class TapAccessibilityService extends AccessibilityService {
    private static final class RecordingOverlay extends FrameLayout {
        RecordingOverlay(android.content.Context context) { super(context); }
        @Override public boolean performClick() { super.performClick(); return true; }
    }

    private static WeakReference<TapAccessibilityService> instance = new WeakReference<>(null);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<AppState.TapStep> recording = new ArrayList<>();
    private WindowManager windowManager;
    private FrameLayout recordOverlay;
    private WindowManager.LayoutParams overlayParams;
    private TextView recordStatus;
    private long lastRecordedAt;
    private boolean replaying;
    private volatile String foregroundPackage;
    private volatile long lastHomeRequestAt;

    static TapAccessibilityService get() { return instance.get(); }

    boolean lockScreenForTest() {
        return Build.VERSION.SDK_INT >= 28 && performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
    }

    void unlockForPlayback(Runnable success, Runnable failure) {
        unlockAttempt(0, success, failure);
    }

    private void unlockAttempt(int attempt, Runnable success, Runnable failure) {
        KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        if (keyguard == null || !keyguard.isKeyguardLocked()) {
            success.run();
            return;
        }
        AppState.setLastResult(this, "正在上滑解锁（第 " + (attempt + 1) + "/3 次）");
        DisplayMetrics metrics = screenMetrics();
        Path path = new Path();
        path.moveTo(metrics.widthPixels * 0.5f, metrics.heightPixels * 0.84f);
        path.lineTo(metrics.widthPixels * 0.5f, metrics.heightPixels * 0.16f);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 520)).build();
        boolean accepted = dispatchGesture(gesture, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription gestureDescription) {
                handler.postDelayed(() -> checkUnlock(attempt, success, failure), 750);
            }

            @Override public void onCancelled(GestureDescription gestureDescription) {
                handler.postDelayed(() -> retryUnlock(attempt, success, failure), 350);
            }
        }, handler);
        if (!accepted) retryUnlock(attempt, success, failure);
    }

    private void checkUnlock(int attempt, Runnable success, Runnable failure) {
        KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        if (keyguard == null || !keyguard.isKeyguardLocked()) success.run();
        else retryUnlock(attempt, success, failure);
    }

    private void retryUnlock(int attempt, Runnable success, Runnable failure) {
        if (attempt < 2) handler.postDelayed(() -> unlockAttempt(attempt + 1, success, failure), 450);
        else failure.run();
    }

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        instance = new WeakReference<>(this);
        windowManager = getSystemService(WindowManager.class);
    }

    @Override public void onDestroy() {
        if (instance.get() == this) instance.clear();
        removeRecordOverlay();
        super.onDestroy();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getPackageName() != null) foregroundPackage = event.getPackageName().toString();
    }
    @Override public void onInterrupt() { }

    void beginRecording() {
        if (recordOverlay != null || replaying) return;
        recording.clear();
        requestSystemHome();
        handler.postDelayed(this::showRecordOverlay, 850);
    }

    private void showRecordOverlay() {
        if (recordOverlay != null) return;
        RecordingOverlay root = new RecordingOverlay(this);
        root.setBackgroundColor(Color.argb(20, 11, 110, 79));

        TextView status = new TextView(this);
        status.setText("录制中 · 0 步");
        status.setTextColor(Color.WHITE);
        status.setTextSize(14);
        status.setPadding(dp(14), dp(10), dp(14), dp(10));
        status.setBackground(roundRect(0xE615352B, 8));
        FrameLayout.LayoutParams statusLp = new FrameLayout.LayoutParams(-2, dp(44));
        statusLp.gravity = Gravity.TOP | Gravity.START;
        statusLp.setMargins(dp(12), dp(18), dp(108), 0);
        root.addView(status, statusLp);

        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.VERTICAL);

        TextView drag = new TextView(this);
        drag.setText("↕");
        drag.setGravity(Gravity.CENTER);
        drag.setTextColor(Color.WHITE);
        drag.setTextSize(18);
        drag.setContentDescription("拖动录制工具条");
        drag.setBackground(roundRect(0xEE15352B, 8));
        tools.addView(drag, new LinearLayout.LayoutParams(dp(88), dp(32)));

        Button home = new Button(this);
        home.setText("桌面");
        home.setTextColor(Color.WHITE);
        home.setTextSize(14);
        home.setAllCaps(false);
        home.setBackground(roundRect(0xEE0B6E4F, 8));
        tools.addView(home, new LinearLayout.LayoutParams(dp(88), dp(44)));
        home.setOnClickListener(v -> recordHome());

        Button stop = new Button(this);
        stop.setText("完成");
        stop.setTextColor(Color.WHITE);
        stop.setTextSize(14);
        stop.setAllCaps(false);
        stop.setBackground(roundRect(0xFFF04444, 8));
        tools.addView(stop, new LinearLayout.LayoutParams(dp(88), dp(44)));
        stop.setOnClickListener(v -> finishRecording());

        DisplayMetrics toolbarMetrics = screenMetrics();
        FrameLayout.LayoutParams toolsLp = new FrameLayout.LayoutParams(dp(88), dp(120));
        toolsLp.gravity = Gravity.TOP | Gravity.END;
        toolsLp.topMargin = Math.max(dp(80), toolbarMetrics.heightPixels / 2 - dp(60));
        toolsLp.setMarginEnd(dp(12));
        root.addView(tools, toolsLp);
        final float[] dragOffset = new float[1];
        drag.setOnTouchListener((view, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                dragOffset[0] = event.getRawY() - toolsLp.topMargin;
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_MOVE) {
                int wanted = Math.round(event.getRawY() - dragOffset[0]);
                toolsLp.topMargin = Math.max(dp(72), Math.min(toolbarMetrics.heightPixels - dp(150), wanted));
                tools.setLayoutParams(toolsLp);
                return true;
            }
            return event.getAction() == MotionEvent.ACTION_UP;
        });

        root.setOnTouchListener((v, event) -> {
            if (event.getAction() != MotionEvent.ACTION_UP) return true;
            v.performClick();
            recordTap(event.getRawX(), event.getRawY());
            return true;
        });

        overlayParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        overlayParams.gravity = Gravity.TOP | Gravity.START;
        recordOverlay = root;
        recordStatus = status;
        lastRecordedAt = System.currentTimeMillis();
        windowManager.addView(root, overlayParams);
        Toast.makeText(this, "已从桌面开始录制；切换 App 时点顶部“桌面”", Toast.LENGTH_LONG).show();
    }

    @SuppressLint("SetTextI18n")
    private void recordTap(float x, float y) {
        if (recordOverlay == null) return;
        DisplayMetrics metrics = screenMetrics();
        long now = System.currentTimeMillis();
        long delay = Math.max(300, Math.min(30_000, now - lastRecordedAt));
        recording.add(new AppState.TapStep(x / metrics.widthPixels, y / metrics.heightPixels, delay));
        lastRecordedAt = now;
        updateRecordStatus();

        overlayParams.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        windowManager.updateViewLayout(recordOverlay, overlayParams);
        handler.postDelayed(() -> dispatchTap(x, y, () -> {
            if (recordOverlay != null) {
                overlayParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
                windowManager.updateViewLayout(recordOverlay, overlayParams);
            }
        }, () -> {
            if (!recording.isEmpty()) recording.remove(recording.size() - 1);
            if (recordOverlay != null) {
                recordStatus.setText("点击失败，请重试");
                overlayParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
                windowManager.updateViewLayout(recordOverlay, overlayParams);
            }
        }), 120);
    }

    private void recordHome() {
        if (recordOverlay == null) return;
        long now = System.currentTimeMillis();
        long delay = Math.max(300, Math.min(30_000, now - lastRecordedAt));
        recording.add(AppState.TapStep.home(delay));
        lastRecordedAt = now;
        updateRecordStatus();
        requestSystemHome();
    }

    @SuppressLint("SetTextI18n")
    private void updateRecordStatus() {
        if (recordStatus != null) recordStatus.setText("录制中 · " + recording.size() + " 步");
    }

    private void finishRecording() {
        if (recording.isEmpty()) {
            Toast.makeText(this, "尚未记录点击", Toast.LENGTH_SHORT).show();
            return;
        }
        AppState.saveSteps(this, recording);
        AppState.setLastResult(this, "已录制 " + recording.size() + " 步，等待定时执行");
        removeRecordOverlay();
        requestSystemHome();
        Toast.makeText(this, "录制完成，共 " + recording.size() + " 步", Toast.LENGTH_LONG).show();
    }

    private void removeRecordOverlay() {
        if (recordOverlay != null && windowManager != null) {
            try { windowManager.removeView(recordOverlay); } catch (Exception ignored) { }
        }
        recordOverlay = null;
        recordStatus = null;
    }

    void playback(List<AppState.TapStep> steps, Runnable success, Runnable failure) {
        if (replaying || recordOverlay != null || steps.isEmpty()) { failure.run(); return; }
        replaying = true;
        AppState.setLastResult(this, "正在准备执行：返回系统桌面");
        goHomeVerified(() -> playStep(steps, 0, success, failure), () -> {
            replaying = false;
            AppState.setLastResult(this, homeFailureMessage("执行前无法返回桌面"));
            failure.run();
        });
    }

    private void playStep(List<AppState.TapStep> steps, int index, Runnable success, Runnable failure) {
        if (index >= steps.size()) {
            finishOnStableHome(() -> {
                replaying = false;
                String time = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA).format(new Date());
                AppState.setLastResult(this, time + " 执行成功，共 " + steps.size() + " 步");
                success.run();
            }, () -> failPlayback(index, failure));
            return;
        }
        AppState.TapStep step = steps.get(index);
        AppState.setLastResult(this, "正在等待第 " + (index + 1) + "/" + steps.size()
                + " 步，约 " + Math.max(1, (step.delayMs + 999) / 1000) + " 秒");
        handler.postDelayed(() -> {
            if (AppState.TapStep.HOME.equals(step.type)) {
                AppState.setLastResult(this, "正在执行第 " + (index + 1) + "/" + steps.size() + " 步：返回桌面");
                goHomeVerified(() -> playStep(steps, index + 1, success, failure),
                        () -> failPlayback(index, failure));
                return;
            }
            AppState.setLastResult(this, "正在执行第 " + (index + 1) + "/" + steps.size() + " 步：点击");
            Runnable tap = () -> dispatchTapStep(steps, index, step, success, failure);
            if (index > 0 && AppState.TapStep.HOME.equals(steps.get(index - 1).type) && !isHomeForeground()) {
                goHomeVerified(tap, () -> failPlayback(index, failure));
            } else {
                tap.run();
            }
        }, step.delayMs);
    }

    private void dispatchTapStep(List<AppState.TapStep> steps, int index, AppState.TapStep step,
                                 Runnable success, Runnable failure) {
        DisplayMetrics metrics = screenMetrics();
        dispatchTap(step.xRatio * metrics.widthPixels, step.yRatio * metrics.heightPixels,
                () -> playStep(steps, index + 1, success, failure),
                () -> failPlayback(index, failure));
    }

    private void goHomeVerified(Runnable success, Runnable failure) {
        goHomeAttempt(0, success, failure);
    }

    private void goHomeAttempt(int attempt, Runnable success, Runnable failure) {
        requestSystemHome();
        handler.postDelayed(() -> {
            if (isHomeForeground()) {
                success.run();
            } else if (attempt < 3) {
                goHomeAttempt(attempt + 1, success, failure);
            } else {
                failure.run();
            }
        }, 850);
    }

    private void finishOnStableHome(Runnable success, Runnable failure) {
        goHomeVerified(() -> handler.postDelayed(() -> {
            requestSystemHome();
            handler.postDelayed(() -> {
                if (isHomeForeground()) {
                    requestSystemHome();
                    handler.postDelayed(() -> {
                        if (isHomeForeground()) success.run(); else goHomeVerified(success, failure);
                    }, 900);
                } else {
                    goHomeVerified(success, failure);
                }
            }, 900);
        }, 900), failure);
    }

    private boolean isHomeForeground() {
        String homePackage = resolveHomePackage();
        if (homePackage == null) return false;
        String activePackage = activeRootPackage();
        String observedPackage = activePackage != null ? activePackage : foregroundPackage;
        if (homePackage.equals(observedPackage)) return true;

        KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        boolean unlocked = keyguard == null || !keyguard.isKeyguardLocked();
        return HomeForegroundPolicy.isConfirmedMiuiTransition(homePackage, observedPackage, unlocked,
                SystemClock.elapsedRealtime() - lastHomeRequestAt);
    }

    private void requestSystemHome() {
        lastHomeRequestAt = SystemClock.elapsedRealtime();
        performGlobalAction(GLOBAL_ACTION_HOME);
        Intent home = resolvedHomeIntent();
        if (home == null) return;
        try {
            startActivity(home);
        } catch (Exception ignored) { }
    }

    private Intent resolvedHomeIntent() {
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo info = getPackageManager().resolveActivity(query, 0);
        if (info == null || info.activityInfo == null) return null;
        ComponentName launcher = new ComponentName(info.activityInfo.packageName, info.activityInfo.name);
        return new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .setComponent(launcher)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    }

    private String resolveHomePackage() {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo info = getPackageManager().resolveActivity(home, 0);
        return info != null && info.activityInfo != null ? info.activityInfo.packageName : null;
    }

    private String activeRootPackage() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || root.getPackageName() == null) return null;
        return root.getPackageName().toString();
    }

    private String homeFailureMessage(String reason) {
        String expected = resolveHomePackage();
        String active = activeRootPackage();
        return "执行失败：" + reason + "；期望桌面="
                + (expected == null ? "未找到" : expected) + "，实际前台="
                + (foregroundPackage == null ? "未知" : foregroundPackage)
                + "，活动窗口=" + (active == null ? "未知" : active);
    }

    private void failPlayback(int index, Runnable failure) {
        replaying = false;
        requestSystemHome();
        AppState.setLastResult(this, homeFailureMessage("第 " + (index + 1) + " 步未完成"));
        failure.run();
    }

    private void dispatchTap(float x, float y, Runnable success, Runnable failure) {
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 80)).build();
        boolean accepted = dispatchGesture(gesture, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription gestureDescription) { success.run(); }
            @Override public void onCancelled(GestureDescription gestureDescription) { failure.run(); }
        }, handler);
        if (!accepted) failure.run();
    }

    @SuppressWarnings("deprecation")
    private DisplayMetrics screenMetrics() {
        DisplayMetrics metrics = new DisplayMetrics();
        windowManager.getDefaultDisplay().getRealMetrics(metrics);
        return metrics;
    }

    private GradientDrawable roundRect(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
