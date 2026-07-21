package com.yishuizhe.timedtap;

import android.app.Activity;
import android.app.KeyguardManager;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;

public class WakeActivity extends Activity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        addLegacyWakeFlags();
    }

    @SuppressWarnings("deprecation")
    private void addLegacyWakeFlags() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
    }

    @Override protected void onResume() {
        super.onResume();
        KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        if (keyguard.isKeyguardLocked()) {
            keyguard.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
                @Override public void onDismissSucceeded() { finishSoon(); }
                @Override public void onDismissCancelled() { finishSoon(); }
                @Override public void onDismissError() { finishSoon(); }
            });
        } else {
            finishSoon();
        }
    }

    private void finishSoon() { getWindow().getDecorView().postDelayed(this::finish, 350); }
}
