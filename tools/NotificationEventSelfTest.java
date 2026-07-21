package com.yishuizhe.timedtap;

public final class NotificationEventSelfTest {
    public static void main(String[] args) {
        expect("playback_success", NotificationEvent.forExecution(false, 8 * 60));
        expect("playback_success", NotificationEvent.forExecution(true, 7 * 60 + 59));
        expect("clock_in_success", NotificationEvent.forExecution(true, 8 * 60));
        expect("clock_in_success", NotificationEvent.forExecution(true, 8 * 60 + 59));
        expect("playback_success", NotificationEvent.forExecution(true, 9 * 60));
        expect("clock_out_success", NotificationEvent.forExecution(true, 18 * 60));
        expect("clock_out_success", NotificationEvent.forExecution(true, 18 * 60 + 59));
        expect("playback_success", NotificationEvent.forExecution(true, 19 * 60));
    }

    private static void expect(String wanted, String actual) {
        if (!wanted.equals(actual)) throw new AssertionError("wanted=" + wanted + " actual=" + actual);
    }
}
