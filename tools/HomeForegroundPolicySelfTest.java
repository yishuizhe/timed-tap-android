package com.yishuizhe.timedtap;

public final class HomeForegroundPolicySelfTest {
    public static void main(String[] args) {
        expect(true, HomeForegroundPolicy.isConfirmedMiuiTransition(
                "com.miui.home", "miui.systemui.plugin", true, 850));
        expect(false, HomeForegroundPolicy.isConfirmedMiuiTransition(
                "com.miui.home", "com.android.systemui", true, 850));
        expect(false, HomeForegroundPolicy.isConfirmedMiuiTransition(
                "com.android.launcher3", "miui.systemui.plugin", true, 850));
        expect(false, HomeForegroundPolicy.isConfirmedMiuiTransition(
                "com.miui.home", "miui.systemui.plugin", false, 850));
        expect(false, HomeForegroundPolicy.isConfirmedMiuiTransition(
                "com.miui.home", "miui.systemui.plugin", true,
                HomeForegroundPolicy.MIUI_TRANSITION_GRACE_MS + 1));
    }

    private static void expect(boolean wanted, boolean actual) {
        if (wanted != actual) throw new AssertionError("wanted=" + wanted + " actual=" + actual);
    }
}
