package com.maomao.litehome;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;

public class HomeCatcherService extends AccessibilityService {
    private static final String ACTION_HOME_SHOWN = "com.maomao.litehome.HOME_SHOWN";
    private static final String ACTION_FAST_BOOT = "fengos.intent.action.ACTION_FAST_BOOT";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long lastLaunchTime = 0L;
    private boolean receiversRegistered = false;
    private volatile boolean homeShownSinceTrigger = false;

    private final Runnable delayedLaunch = () -> {
        if (!homeShownSinceTrigger) {
            launchHomeNow();
        }
    };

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
            if (Intent.ACTION_SCREEN_ON.equals(action)
                    || Intent.ACTION_USER_PRESENT.equals(action)
                    || ACTION_FAST_BOOT.equals(action)) {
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
                filter.addAction(Intent.ACTION_SCREEN_ON);
                filter.addAction(Intent.ACTION_USER_PRESENT);
                filter.addAction(ACTION_FAST_BOOT);
                registerReceiver(receiver, filter);
                receiversRegistered = true;
            } catch (Throwable ignored) {
            }
        }
        // On cold boot, FallbackHome often starts before this service binds.
        // Proactively bring LiteHome to front once connected (and retry once if boot is still settling).
        homeShownSinceTrigger = false;
        handler.postDelayed(delayedLaunch, 400);
        handler.postDelayed(delayedLaunch, 2500);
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
