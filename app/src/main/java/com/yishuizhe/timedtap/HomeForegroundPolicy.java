package com.yishuizhe.timedtap;

final class HomeForegroundPolicy {
    static final long MIUI_TRANSITION_GRACE_MS = 6_000L;

    private HomeForegroundPolicy() { }

    static boolean isConfirmedMiuiTransition(String homePackage, String observedPackage,
                                             boolean unlocked, long sinceHomeRequestMs) {
        return unlocked
                && sinceHomeRequestMs >= 0
                && sinceHomeRequestMs <= MIUI_TRANSITION_GRACE_MS
                && "com.miui.home".equals(homePackage)
                && "miui.systemui.plugin".equals(observedPackage);
    }
}
