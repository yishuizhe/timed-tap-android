package com.yishuizhe.timedtap;

final class NotificationEvent {
    private NotificationEvent() { }

    static String forExecution(boolean scheduled, int minuteOfDay) {
        if (!scheduled) return "playback_success";
        if (minuteOfDay >= 8 * 60 && minuteOfDay < 9 * 60) return "clock_in_success";
        if (minuteOfDay >= 18 * 60 && minuteOfDay < 19 * 60) return "clock_out_success";
        return "playback_success";
    }
}
