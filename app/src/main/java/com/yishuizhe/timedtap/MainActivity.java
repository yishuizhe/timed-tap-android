package com.yishuizhe.timedtap;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends android.app.Activity {
    private static final int GREEN = 0xFF0B6E4F;
    private static final int INK = 0xFF15352B;
    private static final int MUTED = 0xFF66736E;
    private static final int SURFACE = 0xFFFFFFFF;
    private LinearLayout scheduleList;
    private TextView permissionStatus;
    private TextView recordingStatus;
    private TextView lastResult;
    private TextView notifyStatus;
    private Switch notifySwitch;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildScreen());
        requestNotificationPermission();
    }

    @Override protected void onResume() {
        super.onResume();
        if (canScheduleExact()) AlarmScheduler.rescheduleAll(this);
        refresh();
    }

    private View buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFFF4F6F5);
        LinearLayout page = column();
        page.setPadding(dp(18), dp(20), dp(18), dp(36));
        scroll.addView(page, new ScrollView.LayoutParams(-1, -2));

        TextView title = text("定时点击助手", 26, INK, true);
        page.addView(title);
        TextView subtitle = text("多时段 · 多 App · 自动亮屏解锁 · 桌面回放", 14, MUTED, false);
        subtitle.setPadding(0, dp(4), 0, dp(18));
        page.addView(subtitle);

        LinearLayout permissionCard = card();
        permissionCard.addView(sectionTitle("1  系统权限"));
        permissionStatus = text("", 14, MUTED, false);
        permissionStatus.setPadding(0, dp(8), 0, dp(10));
        permissionCard.addView(permissionStatus);
        LinearLayout permissionButtons = row();
        Button exact = actionButton("精确闹钟", false);
        exact.setOnClickListener(v -> openExactAlarmSettings());
        Button accessibility = actionButton("无障碍服务", true);
        accessibility.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        permissionButtons.addView(exact, weightParams());
        permissionButtons.addView(accessibility, weightParamsWithStartMargin());
        permissionCard.addView(permissionButtons);
        Button battery = textButton("电池优化设置");
        battery.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        permissionCard.addView(battery);
        if (Build.VERSION.SDK_INT >= 34) {
            Button fullScreen = textButton("锁屏唤醒权限");
            fullScreen.setOnClickListener(v -> openFullScreenIntentSettings());
            permissionCard.addView(fullScreen);
        }
        page.addView(permissionCard, cardParams());

        LinearLayout recordCard = card();
        recordCard.addView(sectionTitle("2  录制点击操作"));
        TextView recordHint = text("录制会从桌面开始。点击 App 图标即可打开多个 App；需要切换时，点悬浮条上的“桌面”。", 13, MUTED, false);
        recordHint.setPadding(0, dp(10), 0, dp(4));
        recordCard.addView(recordHint);
        recordingStatus = text("", 14, INK, false);
        recordingStatus.setPadding(0, dp(12), 0, dp(8));
        recordCard.addView(recordingStatus);
        LinearLayout recordActions = row();
        Button record = actionButton("开始录制", true);
        record.setOnClickListener(v -> beginRecording());
        Button test = actionButton("立即测试", false);
        test.setOnClickListener(v -> testPlayback());
        recordActions.addView(record, weightParams());
        recordActions.addView(test, weightParamsWithStartMargin());
        recordCard.addView(recordActions);
        Button wakeTest = textButton("10 秒锁屏唤醒测试");
        wakeTest.setOnClickListener(v -> testLockedPlayback());
        recordCard.addView(wakeTest);
        page.addView(recordCard, cardParams());

        LinearLayout scheduleCard = card();
        LinearLayout scheduleHeader = row();
        scheduleHeader.setGravity(Gravity.CENTER_VERTICAL);
        scheduleHeader.addView(sectionTitle("3  每日执行时间"), new LinearLayout.LayoutParams(0, -2, 1));
        Button add = actionButton("＋ 添加", true);
        add.setOnClickListener(v -> addSchedule());
        scheduleHeader.addView(add, new LinearLayout.LayoutParams(dp(100), dp(42)));
        scheduleCard.addView(scheduleHeader);
        TextView hint = text("支持固定时间或时间段内每日随机一次，数量不限。", 13, MUTED, false);
        hint.setPadding(0, dp(8), 0, dp(10));
        scheduleCard.addView(hint);
        scheduleList = column();
        scheduleCard.addView(scheduleList);
        Button holidays = textButton("编辑节假日排除日期");
        holidays.setOnClickListener(v -> editHolidays());
        scheduleCard.addView(holidays);
        page.addView(scheduleCard, cardParams());

        LinearLayout notifyCard = card();
        notifyCard.addView(sectionTitle("4  OpenClaw 微信通知"));
        notifySwitch = new Switch(this);
        notifySwitch.setText("操作成功后发送微信通知");
        notifySwitch.setTextSize(14);
        notifySwitch.setTextColor(INK);
        notifySwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            AppState.setNotifyEnabled(this, isChecked);
            refreshNotifyStatus();
        });
        notifyCard.addView(notifySwitch, new LinearLayout.LayoutParams(-1, dp(48)));
        notifyStatus = text("", 13, MUTED, false);
        notifyStatus.setPadding(0, dp(2), 0, dp(8));
        notifyCard.addView(notifyStatus);
        LinearLayout notifyActions = row();
        Button configureNotify = actionButton("配置", true);
        configureNotify.setOnClickListener(v -> editNotifySettings());
        Button testNotify = actionButton("测试发送", false);
        testNotify.setOnClickListener(v -> testNotify());
        notifyActions.addView(configureNotify, weightParams());
        notifyActions.addView(testNotify, weightParamsWithStartMargin());
        notifyCard.addView(notifyActions);
        page.addView(notifyCard, cardParams());

        LinearLayout stateCard = card();
        stateCard.addView(sectionTitle("最近状态"));
        lastResult = text("", 14, INK, false);
        lastResult.setPadding(0, dp(8), 0, 0);
        stateCard.addView(lastResult);
        page.addView(stateCard, cardParams());

        TextView foot = text("所有录制坐标和时间均只保存在本机。卸载应用即可彻底停止并删除数据。", 12, MUTED, false);
        foot.setPadding(dp(4), dp(4), dp(4), 0);
        page.addView(foot);
        return scroll;
    }

    @SuppressLint("SetTextI18n")
    private void refresh() {
        boolean exact = canScheduleExact();
        boolean accessibility = accessibilityEnabled();
        boolean wake = canUseFullScreenIntent();
        permissionStatus.setText("精确闹钟 " + (exact ? "✓ 已允许" : "✕ 未允许")
                + "     无障碍 " + (accessibility ? "✓ 已开启" : "✕ 未开启")
                + "\n锁屏唤醒 " + (wake ? "✓ 已允许" : "✕ 未允许"));
        int count = AppState.steps(this).size();
        recordingStatus.setText(count == 0 ? "尚未录制操作" : "已录制 " + count + " 步操作，可重新录制覆盖");
        lastResult.setText(AppState.lastResult(this));
        notifySwitch.setChecked(AppState.notifyEnabled(this));
        refreshNotifyStatus();
        renderSchedules();
    }

    private void refreshNotifyStatus() {
        if (notifyStatus == null) return;
        boolean configured = OpenClawNotifier.isConfigured(this);
        boolean enabled = AppState.notifyEnabled(this);
        if (!configured) notifyStatus.setText("未配置：请填写 HTTPS 通知地址和专用令牌");
        else notifyStatus.setText(enabled ? "已配置并启用" : "已配置，当前已停用");
    }

    private void renderSchedules() {
        scheduleList.removeAllViews();
        List<AppState.Schedule> schedules = AppState.schedules(this);
        if (schedules.isEmpty()) {
            TextView empty = text("还没有时间，点右上角添加。", 14, MUTED, false);
            empty.setPadding(0, dp(8), 0, dp(12));
            scheduleList.addView(empty);
            return;
        }
        for (AppState.Schedule schedule : schedules) scheduleList.addView(scheduleRow(schedule));
    }

    @SuppressWarnings("deprecation")
    private View scheduleRow(AppState.Schedule schedule) {
        LinearLayout wrapper = column();
        wrapper.setPadding(dp(10), dp(8), dp(4), dp(8));
        wrapper.setBackground(roundRect(0xFFF6F8F7, 0xFFE1E7E4, 6));
        LinearLayout top = row();
        top.setGravity(Gravity.CENTER_VERTICAL);
        Switch enabled = new Switch(this);
        enabled.setChecked(schedule.enabled);
        enabled.setOnCheckedChangeListener((buttonView, isChecked) -> {
            schedule.enabled = isChecked;
            replaceSchedule(schedule);
        });
        top.addView(enabled, new LinearLayout.LayoutParams(dp(58), dp(46)));
        String time = formatMinute(schedule.minuteOfDay);
        if (schedule.randomWindow) {
            time += " - " + formatMinute(schedule.endMinuteOfDay) + "  随机";
        }
        TextView timeView = text(time, 23, INK, true);
        timeView.setGravity(Gravity.CENTER_VERTICAL);
        timeView.setOnClickListener(v -> {
            if (schedule.randomWindow) editRandomSchedule(schedule); else editScheduleTime(schedule);
        });
        top.addView(timeView, new LinearLayout.LayoutParams(0, dp(46), 1));
        ImageButton delete = new ImageButton(this);
        delete.setImageResource(android.R.drawable.ic_menu_delete);
        delete.setContentDescription("删除这个时间");
        delete.setBackgroundColor(Color.TRANSPARENT);
        delete.setColorFilter(0xFF9B3A3A);
        delete.setOnClickListener(v -> deleteSchedule(schedule));
        top.addView(delete, new LinearLayout.LayoutParams(dp(48), dp(46)));
        wrapper.addView(top);
        if (schedule.randomWindow && schedule.enabled) {
            long next = AlarmScheduler.nextTrigger(this, schedule);
            if (next > 0) {
                TextView nextTime = text("下次随机：" + new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(next)),
                        12, GREEN, false);
                nextTime.setPadding(dp(60), 0, 0, 0);
                wrapper.addView(nextTime, new LinearLayout.LayoutParams(-1, dp(28)));
            }
        }
        CheckBox weekdays = new CheckBox(this);
        weekdays.setText("仅工作日（周一至周五，并排除节假日）");
        weekdays.setTextSize(13);
        weekdays.setTextColor(MUTED);
        weekdays.setChecked(schedule.weekdaysOnly);
        weekdays.setOnCheckedChangeListener((buttonView, isChecked) -> {
            schedule.weekdaysOnly = isChecked;
            replaceSchedule(schedule);
        });
        wrapper.addView(weekdays, new LinearLayout.LayoutParams(-1, dp(42)));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(8);
        wrapper.setLayoutParams(lp);
        return wrapper;
    }

    private void addSchedule() {
        new AlertDialog.Builder(this).setTitle("添加执行时间")
                .setItems(new String[]{"固定时间", "自定义随机时间段",
                        "上班随机 08:00-09:00", "下班随机 18:00-19:00"}, (dialog, which) -> {
                    if (which == 0) addFixedSchedule();
                    else if (which == 1) addRandomSchedule();
                    else if (which == 2) addPresetRandomSchedule(8 * 60, 9 * 60);
                    else addPresetRandomSchedule(18 * 60, 19 * 60);
                }).show();
    }

    private void addFixedSchedule() {
        java.util.Calendar now = java.util.Calendar.getInstance();
        new TimePickerDialog(this, (view, hour, minute) -> {
            List<AppState.Schedule> schedules = AppState.schedules(this);
            schedules.add(new AppState.Schedule(System.currentTimeMillis(), hour * 60 + minute, true, true));
            AppState.saveSchedules(this, schedules);
            boolean scheduled = AlarmScheduler.rescheduleAll(this);
            refresh();
            if (!scheduled) openExactAlarmSettings();
        }, now.get(java.util.Calendar.HOUR_OF_DAY), now.get(java.util.Calendar.MINUTE), true).show();
    }

    private void addRandomSchedule() {
        java.util.Calendar now = java.util.Calendar.getInstance();
        int initialStart = now.get(java.util.Calendar.HOUR_OF_DAY) * 60 + now.get(java.util.Calendar.MINUTE);
        pickTime("选择开始时间", initialStart, start -> {
            int suggestedEnd = Math.min(23 * 60 + 59, start + 60);
            pickTime("选择结束时间", suggestedEnd, end -> {
                if (end <= start) {
                    Toast.makeText(this, "结束时间必须晚于开始时间", Toast.LENGTH_LONG).show();
                    return;
                }
                List<AppState.Schedule> schedules = AppState.schedules(this);
                schedules.add(new AppState.Schedule(System.currentTimeMillis(), start, end, true, true, true));
                AppState.saveSchedules(this, schedules);
                boolean scheduled = AlarmScheduler.rescheduleAll(this);
                refresh();
                if (!scheduled) openExactAlarmSettings();
            });
        });
    }

    private void addPresetRandomSchedule(int start, int end) {
        List<AppState.Schedule> schedules = AppState.schedules(this);
        schedules.add(new AppState.Schedule(System.currentTimeMillis(), start, end, true, true, true));
        AppState.saveSchedules(this, schedules);
        boolean scheduled = AlarmScheduler.rescheduleAll(this);
        refresh();
        if (!scheduled) openExactAlarmSettings();
    }

    private void editScheduleTime(AppState.Schedule target) {
        new TimePickerDialog(this, (view, hour, minute) -> {
            target.minuteOfDay = hour * 60 + minute;
            replaceSchedule(target);
        }, target.minuteOfDay / 60, target.minuteOfDay % 60, true).show();
    }

    private void editRandomSchedule(AppState.Schedule target) {
        pickTime("选择开始时间", target.minuteOfDay, start ->
                pickTime("选择结束时间", target.endMinuteOfDay, end -> {
                    if (end <= start) {
                        Toast.makeText(this, "结束时间必须晚于开始时间", Toast.LENGTH_LONG).show();
                        return;
                    }
                    target.minuteOfDay = start;
                    target.endMinuteOfDay = end;
                    replaceSchedule(target);
                }));
    }

    private void pickTime(String title, int initialMinute, MinuteCallback callback) {
        TimePickerDialog picker = new TimePickerDialog(this,
                (view, hour, minute) -> callback.onPicked(hour * 60 + minute),
                initialMinute / 60, initialMinute % 60, true);
        picker.setTitle(title);
        picker.show();
    }

    private String formatMinute(int minute) {
        return String.format(Locale.CHINA, "%02d:%02d", minute / 60, minute % 60);
    }

    private interface MinuteCallback { void onPicked(int minuteOfDay); }

    private void replaceSchedule(AppState.Schedule target) {
        List<AppState.Schedule> schedules = AppState.schedules(this);
        for (int i = 0; i < schedules.size(); i++) if (schedules.get(i).id == target.id) schedules.set(i, target);
        AppState.saveSchedules(this, schedules);
        AlarmScheduler.rescheduleAll(this);
        refresh();
    }

    private void deleteSchedule(AppState.Schedule target) {
        List<AppState.Schedule> schedules = AppState.schedules(this);
        schedules.removeIf(item -> item.id == target.id);
        AlarmScheduler.cancel(this, target.id);
        AppState.saveSchedules(this, schedules);
        refresh();
    }

    private void beginRecording() {
        if (!accessibilityEnabled() || TapAccessibilityService.get() == null) {
            Toast.makeText(this, "请先开启定时点击助手的无障碍服务", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            return;
        }
        TapAccessibilityService.get().beginRecording();
    }

    private void testPlayback() {
        if (AppState.steps(this).isEmpty()) { Toast.makeText(this, "请先录制操作", Toast.LENGTH_SHORT).show(); return; }
        if (!accessibilityEnabled()) { Toast.makeText(this, "请先开启无障碍服务", Toast.LENGTH_SHORT).show(); return; }
        new AlertDialog.Builder(this).setTitle("立即执行一次？")
                .setMessage("手机会亮屏、解除无密码锁屏，从桌面开始回放完整操作，最后返回桌面。")
                .setNegativeButton("取消", null)
                .setPositiveButton("执行", (d, w) -> startForegroundService(new Intent(this, PlaybackService.class))).show();
    }

    private void testLockedPlayback() {
        if (AppState.steps(this).isEmpty()) { Toast.makeText(this, "请先录制操作", Toast.LENGTH_SHORT).show(); return; }
        if (!accessibilityEnabled()) { Toast.makeText(this, "请先开启无障碍服务", Toast.LENGTH_SHORT).show(); return; }
        if (!canScheduleExact()) { openExactAlarmSettings(); return; }
        if (!canUseFullScreenIntent()) { openFullScreenIntentSettings(); return; }
        new AlertDialog.Builder(this).setTitle("测试自动亮屏解锁？")
                .setMessage("确认后手机会锁屏。10 秒后将自动亮屏、解除无密码锁屏并回放操作。")
                .setNegativeButton("取消", null)
                .setPositiveButton("开始测试", (d, w) -> {
                    if (!AlarmScheduler.scheduleTest(this, 10)) {
                        Toast.makeText(this, "无法安排测试，请检查精确闹钟权限", Toast.LENGTH_LONG).show();
                        return;
                    }
                    AppState.setLastResult(this, "锁屏测试已安排，等待 10 秒后执行");
                    TapAccessibilityService service = TapAccessibilityService.get();
                    if (service == null || !service.lockScreenForTest()) {
                        Toast.makeText(this, "请立即按电源键熄屏", Toast.LENGTH_LONG).show();
                    }
                }).show();
    }

    private void editHolidays() {
        EditText input = new EditText(this);
        input.setMinLines(8);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setText(AppState.holidayText(this).replace(',', '\n'));
        input.setHint("每行一个日期，例如 2026-10-01");
        int pad = dp(16);
        LinearLayout box = column();
        box.setPadding(pad, 0, pad, 0);
        box.addView(input, new LinearLayout.LayoutParams(-1, dp(300)));
        new AlertDialog.Builder(this).setTitle("节假日排除日期")
                .setMessage("仅工作日模式会跳过这些日期。支持逗号、空格或换行分隔。")
                .setView(box).setNegativeButton("取消", null)
                .setPositiveButton("保存", (d, w) -> {
                    AppState.setHolidayText(this, input.getText().toString());
                    AlarmScheduler.rescheduleAll(this);
                    Toast.makeText(this, "已保存并重新计算时间", Toast.LENGTH_SHORT).show();
                }).show();
    }

    private void editNotifySettings() {
        LinearLayout box = column();
        box.setPadding(dp(16), 0, dp(16), 0);
        EditText endpoint = new EditText(this);
        endpoint.setHint("HTTPS 通知地址");
        endpoint.setSingleLine(true);
        endpoint.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        endpoint.setText(AppState.notifyEndpoint(this));
        box.addView(endpoint, new LinearLayout.LayoutParams(-1, dp(56)));
        EditText token = new EditText(this);
        token.setHint("专用令牌");
        token.setSingleLine(true);
        token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        token.setText(AppState.notifyToken(this));
        box.addView(token, new LinearLayout.LayoutParams(-1, dp(56)));
        new AlertDialog.Builder(this).setTitle("OpenClaw 微信通知")
                .setView(box).setNegativeButton("取消", null)
                .setPositiveButton("保存", (dialog, which) -> {
                    String endpointValue = endpoint.getText().toString().trim();
                    String tokenValue = token.getText().toString().trim();
                    if (!endpointValue.startsWith("https://") || tokenValue.isEmpty()) {
                        Toast.makeText(this, "必须填写 HTTPS 地址和令牌", Toast.LENGTH_LONG).show();
                        return;
                    }
                    AppState.saveNotifySettings(this, true, endpointValue, tokenValue);
                    refresh();
                    Toast.makeText(this, "OpenClaw 通知配置已保存", Toast.LENGTH_SHORT).show();
                }).show();
    }

    private void testNotify() {
        if (!OpenClawNotifier.isConfigured(this)) {
            Toast.makeText(this, "请先配置 OpenClaw 通知", Toast.LENGTH_LONG).show();
            editNotifySettings();
            return;
        }
        Toast.makeText(this, "正在发送测试消息", Toast.LENGTH_SHORT).show();
        OpenClawNotifier.sendSuccess(this, "notification_test", sent ->
                Toast.makeText(this, sent ? "测试消息已发送" : "发送失败，请检查地址和令牌",
                        Toast.LENGTH_LONG).show());
    }

    private boolean accessibilityEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        ComponentName component = new ComponentName(this, TapAccessibilityService.class);
        TextUtils.SimpleStringSplitter splitter = new TextUtils.SimpleStringSplitter(':');
        splitter.setString(enabled);
        while (splitter.hasNext()) if (component.equals(ComponentName.unflattenFromString(splitter.next()))) return true;
        return false;
    }

    private boolean canScheduleExact() {
        return Build.VERSION.SDK_INT < 31 || getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    private boolean canUseFullScreenIntent() {
        return Build.VERSION.SDK_INT < 34 || getSystemService(NotificationManager.class).canUseFullScreenIntent();
    }

    private void openFullScreenIntentSettings() {
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            }
        }
    }

    private void openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= 31) {
            try { startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName()))); }
            catch (Exception e) { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 10);
        }
    }

    private LinearLayout card() {
        LinearLayout view = column();
        view.setPadding(dp(16), dp(15), dp(16), dp(14));
        view.setBackground(roundRect(SURFACE, 0xFFDCE4E0, 8));
        return view;
    }
    private LinearLayout column() { LinearLayout v = new LinearLayout(this); v.setOrientation(LinearLayout.VERTICAL); return v; }
    private LinearLayout row() { LinearLayout v = new LinearLayout(this); v.setOrientation(LinearLayout.HORIZONTAL); return v; }
    private TextView sectionTitle(String value) { return text(value, 17, INK, true); }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this); view.setText(value); view.setTextSize(size); view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL); return view;
    }
    private Button actionButton(String value, boolean primary) {
        Button button = new Button(this); button.setText(value); button.setTextSize(14); button.setAllCaps(false);
        button.setTextColor(primary ? Color.WHITE : INK);
        button.setBackground(roundRect(primary ? GREEN : 0xFFF1F4F2, primary ? GREEN : 0xFFC9D6D0, 6));
        return button;
    }
    private Button textButton(String value) {
        Button button = new Button(this); button.setText(value); button.setTextSize(13); button.setTextColor(GREEN);
        button.setAllCaps(false); button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL); button.setBackgroundColor(Color.TRANSPARENT);
        button.setPadding(0, dp(4), 0, 0); return button;
    }
    private GradientDrawable roundRect(int fill, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(fill); d.setCornerRadius(dp(radius)); d.setStroke(dp(1), stroke); return d;
    }
    private LinearLayout.LayoutParams cardParams() { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(12); return lp; }
    private LinearLayout.LayoutParams weightParams() { return new LinearLayout.LayoutParams(0, dp(48), 1); }
    private LinearLayout.LayoutParams weightParamsWithStartMargin() { LinearLayout.LayoutParams lp = weightParams(); lp.setMarginStart(dp(10)); return lp; }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
