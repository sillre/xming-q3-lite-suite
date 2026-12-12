package com.maomao.litehome;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.IBinder;
import android.util.Log;

import java.lang.reflect.Method;

public class OverscanHelper {
    private static final String PREFS = "litehome_screen_modes";
    private static final String KEY_ACTIVE = "active_mode"; // "bed" or "chair"
    private static final String KEY_CL = "chair_left";
    private static final String KEY_CT = "chair_top";
    private static final String KEY_CR = "chair_right";
    private static final String KEY_CB = "chair_bottom";
    private static final String KEY_AUTO_FOCUS = "auto_focus_on_switch";

    public static final int SCREEN_W = 1920;
    public static final int SCREEN_H = 1080;
    public static final int BASE_DPI = 320;
    public static final int MIN_DPI = 120;
    public static final int MIN_W = 640;
    public static final int MIN_H = 360;

    // Default chair preset: ~72% 16:9 centered (left=270, top=152, right=270, bottom=152)
    public static final int DEF_L = 270;
    public static final int DEF_T = 152;
    public static final int DEF_R = 270;
    public static final int DEF_B = 152;

    public static int[] getChairRect(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int l = sp.getInt(KEY_CL, DEF_L);
        int t = sp.getInt(KEY_CT, DEF_T);
        int r = sp.getInt(KEY_CR, DEF_R);
        int b = sp.getInt(KEY_CB, DEF_B);
        return clamp(l, t, r, b);
    }

    public static void saveChairRect(Context ctx, int l, int t, int r, int b) {
        int[] c = clamp(l, t, r, b);
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY_CL, c[0])
                .putInt(KEY_CT, c[1])
                .putInt(KEY_CR, c[2])
                .putInt(KEY_CB, c[3])
                .apply();
    }

    public static boolean isAutoFocusOnSwitch(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_AUTO_FOCUS, false);
    }

    public static void setAutoFocusOnSwitch(Context ctx, boolean enabled) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_AUTO_FOCUS, enabled)
                .apply();
    }

    public static boolean isChairActive(Context ctx) {
        return "chair".equals(ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ACTIVE, "bed"));
    }

    public static void setActiveMode(Context ctx, boolean chair) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_ACTIVE, chair ? "chair" : "bed")
                .apply();
    }

    public static int[] clamp(int l, int t, int r, int b) {
        l = Math.max(0, l);
        t = Math.max(0, t);
        r = Math.max(0, r);
        b = Math.max(0, b);
        if (SCREEN_W - l - r < MIN_W) {
            int maxSum = SCREEN_W - MIN_W;
            int sum = l + r;
            if (sum > 0) {
                l = l * maxSum / sum;
                r = maxSum - l;
            }
        }
        if (SCREEN_H - t - b < MIN_H) {
            int maxSum = SCREEN_H - MIN_H;
            int sum = t + b;
            if (sum > 0) {
                t = t * maxSum / sum;
                b = maxSum - t;
            }
        }
        return new int[]{l, t, r, b};
    }

    public static int getVisibleWidth(Context ctx) {
        if (!isChairActive(ctx)) return SCREEN_W;
        int[] c = getChairRect(ctx);
        return Math.max(MIN_W, SCREEN_W - c[0] - c[2]);
    }

    public static int getVisibleHeight(Context ctx) {
        if (!isChairActive(ctx)) return SCREEN_H;
        int[] c = getChairRect(ctx);
        return Math.max(MIN_H, SCREEN_H - c[1] - c[3]);
    }

    public static int computeScaledDensity(int l, int t, int r, int b) {
        int[] c = clamp(l, t, r, b);
        int visW = Math.max(MIN_W, SCREEN_W - c[0] - c[2]);
        int visH = Math.max(MIN_H, SCREEN_H - c[1] - c[3]);
        float scale = Math.min((float) visW / SCREEN_W, (float) visH / SCREEN_H);
        int dpi = Math.round(BASE_DPI * scale);
        return Math.max(MIN_DPI, Math.min(BASE_DPI, dpi));
    }

    public static boolean applyBedMode(Context ctx) {
        boolean ok = applyOverscanRaw(0, 0, 0, 0);
        resetDensityRaw();
        if (ok) {
            setActiveMode(ctx, false);
        }
        return ok;
    }

    public static boolean applyChairMode(Context ctx) {
        int[] c = getChairRect(ctx);
        boolean ok = applyOverscanRaw(c[0], c[1], c[2], c[3]);
        applyDensityRaw(computeScaledDensity(c[0], c[1], c[2], c[3]));
        if (ok) {
            setActiveMode(ctx, true);
        }
        return ok;
    }

    private static Object getWindowManagerService() throws Exception {
        Class<?> smClass = Class.forName("android.os.ServiceManager");
        Method getService = smClass.getMethod("getService", String.class);
        IBinder binder = (IBinder) getService.invoke(null, "window");
        if (binder == null) return null;
        Class<?> stubClass = Class.forName("android.view.IWindowManager$Stub");
        Method asInterface = stubClass.getMethod("asInterface", IBinder.class);
        return asInterface.invoke(null, binder);
    }

    public static boolean applyOverscanRaw(int left, int top, int right, int bottom) {
        int[] c = clamp(left, top, right, bottom);
        try {
            Object wm = getWindowManagerService();
            if (wm == null) return false;
            Method setOverscan = wm.getClass().getMethod(
                    "setOverscan", int.class, int.class, int.class, int.class, int.class);
            setOverscan.invoke(wm, 0, c[0], c[1], c[2], c[3]);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean applyDensityRaw(int density) {
        int clamped = Math.max(MIN_DPI, Math.min(BASE_DPI, density));
        try {
            Object wm = getWindowManagerService();
            if (wm == null) return false;
            try {
                Method m = wm.getClass().getMethod(
                        "setForcedDisplayDensityForUser", int.class, int.class, int.class);
                m.invoke(wm, 0, clamped, 0);
                return true;
            } catch (NoSuchMethodException e) {
                Method m = wm.getClass().getMethod(
                        "setForcedDisplayDensity", int.class, int.class);
                m.invoke(wm, 0, clamped);
                return true;
            }
        } catch (Throwable t) {
            Log.w("LiteHome", "applyDensityRaw failed: " + t, t);
            return false;
        }
    }

    public static boolean resetDensityRaw() {
        try {
            Object wm = getWindowManagerService();
            if (wm == null) return false;
            try {
                Method m = wm.getClass().getMethod(
                        "clearForcedDisplayDensityForUser", int.class, int.class);
                m.invoke(wm, 0, 0);
                return true;
            } catch (NoSuchMethodException e) {
                Method m = wm.getClass().getMethod(
                        "clearForcedDisplayDensity", int.class);
                m.invoke(wm, 0);
                return true;
            }
        } catch (Throwable t) {
            Log.w("LiteHome", "resetDensityRaw failed: " + t, t);
            return false;
        }
    }
}
