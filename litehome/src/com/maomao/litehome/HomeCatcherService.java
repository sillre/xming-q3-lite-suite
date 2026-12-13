package com.maomao.litehome;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.UserManager;
import android.view.accessibility.AccessibilityEvent;

public class HomeCatcherService extends AccessibilityService {
    private static final String ACTION_HOME_SHOWN = "com.maomao.litehome.HOME_SHOWN";
    private static final String ACTION_FAST_BOOT = "fengos.intent.action.ACTION_FAST_BOOT";
    private static final String ACTION_FAST_BOOT_DONE = "fengos.intent.action.FASTBOOT_COMPLETED";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long lastLaunchTime = 0L;
    private boolean receiversRegistered = false;
    private volatile boolean homeShownSinceTrigger = false;

    private final Runnable delayedLaunch = () -> {
        if (!homeShownSinceTrigger && isUserUnlockedSafe()) {
            launchHomeNow();
        }
    };

    private boolean isUserUnlockedSafe() {
        try {
            UserManager um = (UserManager) getSystemService(USER_SERVICE);
            return um == null || um.isUserUnlocked();
        } catch (Throwable ignored) {
            return true;
        }
    }

    private void scheduleBootLaunches() {
        homeShownSinceTrigger = false;
        handler.removeCallbacks(delayedLaunch);
        long[] delays = new long[]{800L, 2500L, 6000L, 11000L, 16000L};
        for (long d : delays) {
            handler.postDelayed(delayedLaunch, d);
        }
    }

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            String action = intent.getAction();
            if (ACTION_HOME_SHOWN.equals(action)) {
                homeShownSinceTrigger = true;
                handler.removeCallbacks(delayedLaunch);
                return;
            }
            if (Intent.ACTION_CLOSE_SYSTEM_DIALOGS.equals(action)) {
                String reason = intent.getStringExtra("reason");
                if ("homekey".equals(reason)) {
                    homeShownSinceTrigger = false;
                    handler.removeCallbacks(delayedLaunch);
                    launchHomeNow();
                    handler.postDelayed(delayedLaunch, 5150);
                }
                return;
            }
            if (Intent.ACTION_USER_UNLOCKED.equals(action)
                    || ACTION_FAST_BOOT.equals(action)
                    || ACTION_FAST_BOOT_DONE.equals(action)) {
                scheduleBootLaunches();
                return;
            }
            if (Intent.ACTION_SCREEN_ON.equals(action)
                    || Intent.ACTION_USER_PRESENT.equals(action)) {
                homeShownSinceTrigger = false;
                handler.removeCallbacks(delayedLaunch);
                handler.postDelayed(delayedLaunch, 600);
                handler.postDelayed(delayedLaunch, 2500);
            }
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        if (!receiversRegistered) {
            try {
                IntentFilter filter = new IntentFilter();
                filter.addAction(Intent.ACTION_CLOSE_SYSTEM_DIALOGS);
                filter.addAction(ACTION_HOME_SHOWN);
                filter.addAction(Intent.ACTION_USER_UNLOCKED);
                filter.addAction(Intent.ACTION_SCREEN_ON);
                filter.addAction(Intent.ACTION_USER_PRESENT);
                filter.addAction(ACTION_FAST_BOOT);
                filter.addAction(ACTION_FAST_BOOT_DONE);
                registerReceiver(receiver, filter);
                receiversRegistered = true;
            } catch (Throwable ignored) {
            }
        }
        // On cold boot (within 2 minutes of boot), proactively bring LiteHome to front
        // once user storage unlocks, without interrupting foreground apps if re-bound later.
        if (SystemClock.elapsedRealtime() < 120_000L) {
            scheduleBootLaunches();
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return;
        }
        CharSequence pkg = event.getPackageName();
        CharSequence cls = event.getClassName();
        if (pkg == null || cls == null) {
            return;
        }
        if ("com.android.tv.settings".contentEquals(pkg) && cls.toString().contains("FallbackHome")) {
            long now = System.currentTimeMillis();
            if (now - lastLaunchTime < 400) {
                return;
            }
            lastLaunchTime = now;
            launchHomeNow();
        }
    }

    private void launchHomeNow() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        try {
            startActivity(intent);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(delayedLaunch);
        if (receiversRegistered) {
            try {
                unregisterReceiver(receiver);
            } catch (Throwable ignored) {
            }
            receiversRegistered = false;
        }
        super.onDestroy();
    }

    @Override
    public void onInterrupt() {
    }
}
