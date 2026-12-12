package com.maomao.litehome;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final String PREFS = "litehome_prefs";
    private static final String KEY_ORDER = "app_order";
    private static final String KEY_PINNED = "app_pinned";
    private static final String KEY_HIDDEN = "app_hidden";
    private static final String KEY_INIT_DONE = "init_done_v1";

    private static final int GRID_COLS = 5;

    private static final List<String> DEFAULT_PRIORITY = Arrays.asList(
            "com.xycz.simple_live_N_tv",
            "com.douyu.xl.douyutv",
            "com.douyu.xl.hd",
            "com.huya.nftv",
            "com.fongmi.android.tv",
            "tv.emby.embyatv",
            "com.netease.filmlytv",
            "com.xiaodianshi.tv.yst",
            "tv.huan.aliyunpan",
            "com.hpplay.happyplay.aw",
            "io.github.wingedpanther.openshelf",
            "com.dbappstore.lite",
            "com.fengos.fmexplorer"
    );

    private static final Set<String> DEFAULT_HIDDEN = new HashSet<>(Arrays.asList(
            "com.spocky.projengmenu",
            "com.android.hd.clock.qy",
            "com.yingyongguanjia",
            "com.TV.hetool"
    ));

    private static class AppEntry {
        String pkg;
        String activity;
        String label;
        boolean isBanner;
        Bitmap image;
        boolean pinned;
        boolean hidden;
    }

    private SharedPreferences prefs;
    private LinearLayout rootLayout;
    private TextView clockView;
    private TextView metaView;
    private TextView screenModeBtn;
    private TextView hiddenBtn;
    private TextView modeBanner;
    private GridLayout gridLayout;
    private ScrollView scrollView;
    private int lastRenderedWidth = 0;

    private final List<AppEntry> allApps = new ArrayList<>();
    private final Map<String, Bitmap> imageCache = new HashMap<>();
    private final Map<String, Boolean> bannerFlagCache = new HashMap<>();
    private final ExecutorService loaderExec = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private boolean showHiddenMode = false;
    private boolean receiversRegistered = false;
    private String lastFocusedPkg = null;

    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.CHINA);
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("M月d日 E", Locale.CHINA);

    private final BroadcastReceiver timeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateHeaderInfo();
        }
    };

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            imageCache.clear();
            bannerFlagCache.clear();
            reloadAppsAsync(false);
        }
    };

    public static volatile int lastTaskId = -1;
    private static volatile boolean pendingFocusTrigger = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        lastTaskId = getTaskId();
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (!prefs.getBoolean(KEY_INIT_DONE, false)) {
            prefs.edit()
                    .putStringSet(KEY_HIDDEN, new HashSet<>(DEFAULT_HIDDEN))
                    .putBoolean(KEY_INIT_DONE, true)
                    .apply();
        }
        buildRootUi();
        reloadAppsAsync(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        lastTaskId = getTaskId();
        try {
            sendBroadcast(new Intent("com.maomao.litehome.HOME_SHOWN").setPackage(getPackageName()));
        } catch (Throwable ignored) {
        }
        updateHeaderInfo();
        if (pendingFocusTrigger) {
            pendingFocusTrigger = false;
            mainHandler.postDelayed(this::triggerFocusUi, 350);
        }
        int curVisW = getEffectiveWidthPx();
        if (curVisW > 0 && curVisW != lastRenderedWidth && !allApps.isEmpty()) {
            renderGrid();
        }
        if (!receiversRegistered) {
            IntentFilter tf = new IntentFilter();
            tf.addAction(Intent.ACTION_TIME_TICK);
            tf.addAction(Intent.ACTION_TIME_CHANGED);
            tf.addAction(Intent.ACTION_DATE_CHANGED);
            registerReceiver(timeReceiver, tf);

            IntentFilter pf = new IntentFilter();
            pf.addAction(Intent.ACTION_PACKAGE_ADDED);
            pf.addAction(Intent.ACTION_PACKAGE_REMOVED);
            pf.addAction(Intent.ACTION_PACKAGE_CHANGED);
            pf.addDataScheme("package");
            registerReceiver(pkgReceiver, pf);
            receiversRegistered = true;
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (receiversRegistered) {
            try {
                unregisterReceiver(timeReceiver);
                unregisterReceiver(pkgReceiver);
            } catch (Throwable ignored) {
            }
            receiversRegistered = false;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        loaderExec.shutdownNow();
    }

    @Override
    public void onBackPressed() {
        if (showHiddenMode) {
            showHiddenMode = false;
            renderGrid();
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable makeRoundRect(int fillColor, int strokeColor, int strokePx, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fillColor);
        gd.setCornerRadius(dp(radiusDp));
        if (strokePx > 0) {
            gd.setStroke(strokePx, strokeColor);
        }
        return gd;
    }

    private void buildRootUi() {
        rootLayout = new LinearLayout(this);
        LinearLayout root = rootLayout;
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0D0F14"));
        root.setPadding(dp(28), dp(18), dp(28), dp(14));
        root.setClipChildren(false);
        root.setClipToPadding(false);
        root.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int newW = right - left;
            if (newW > 0 && newW != lastRenderedWidth && !allApps.isEmpty()) {
                root.post(this::renderGrid);
            }
        });

        // Top Bar
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setClipChildren(false);
        header.setClipToPadding(false);
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headerLp.bottomMargin = dp(18);
        root.addView(header, headerLp);

        // Left: Clock + Date/RAM
        LinearLayout leftBox = new LinearLayout(this);
        leftBox.setOrientation(LinearLayout.HORIZONTAL);
        leftBox.setGravity(Gravity.BOTTOM);
        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(leftBox, leftLp);

        clockView = new TextView(this);
        clockView.setTextColor(Color.parseColor("#F4F7FC"));
        clockView.setTextSize(28);
        clockView.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        leftBox.addView(clockView);

        metaView = new TextView(this);
        metaView.setTextColor(Color.parseColor("#7D889C"));
        metaView.setTextSize(13);
        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        metaLp.leftMargin = dp(14);
        metaLp.bottomMargin = dp(4);
        leftBox.addView(metaView, metaLp);

        // Right: Quick Action Pills
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setClipChildren(false);
        header.addView(actions);

        actions.addView(makePillButton("投屏", v -> openCast()));
        actions.addView(makePillButton("HDMI", v -> openHdmi()));
        screenModeBtn = makePillButton("床上大屏", v -> showScreenModeMenu());
        actions.addView(screenModeBtn);
        actions.addView(makePillButton("校正/画质", v -> showProjectorMenu()));
        actions.addView(makePillButton("清理", v -> cleanMemory()));
        hiddenBtn = makePillButton("隐藏管理", v -> {
            showHiddenMode = !showHiddenMode;
            renderGrid();
        });
        actions.addView(hiddenBtn);
        actions.addView(makePillButton("设置", v -> openSettings()));

        // Subtle hint banner when viewing hidden apps
        modeBanner = new TextView(this);
        modeBanner.setTextColor(Color.parseColor("#8AB4F8"));
        modeBanner.setTextSize(12);
        modeBanner.setPadding(dp(4), 0, 0, dp(10));
        modeBanner.setVisibility(View.GONE);
        root.addView(modeBanner);

        // Scrollable Grid
        scrollView = new ScrollView(this);
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setClipChildren(false);
        scrollView.setClipToPadding(false);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(scrollView, scrollLp);

        gridLayout = new GridLayout(this);
        gridLayout.setColumnCount(GRID_COLS);
        gridLayout.setClipChildren(false);
        gridLayout.setClipToPadding(false);
        gridLayout.setPadding(dp(4), dp(6), dp(4), dp(14));
        scrollView.addView(gridLayout, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Bottom subtle tip
        TextView tip = new TextView(this);
        tip.setText("长按确认键或按菜单键：置顶 / 排序 / 隐藏应用");
        tip.setTextColor(Color.parseColor("#475166"));
        tip.setTextSize(11);
        tip.setGravity(Gravity.END);
        LinearLayout.LayoutParams tipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tipLp.topMargin = dp(4);
        root.addView(tip, tipLp);

        setContentView(root);
        updateHeaderInfo();
    }

    private TextView makePillButton(String text, View.OnClickListener onClick) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextColor(Color.parseColor("#C7D0DF"));
        btn.setTextSize(13);
        btn.setGravity(Gravity.CENTER);
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(false);
        btn.setClickable(true);
        btn.setPadding(dp(11), dp(6), dp(11), dp(6));
        btn.setBackground(makeRoundRect(Color.parseColor("#171B24"), Color.parseColor("#252C3A"), dp(1), 18));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(7);
        btn.setLayoutParams(lp);

        btn.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                btn.setBackground(makeRoundRect(Color.parseColor("#2A3346"), Color.parseColor("#F4F7FC"), dp(2), 18));
                btn.setTextColor(Color.WHITE);
                v.animate().scaleX(1.05f).scaleY(1.05f).setDuration(80).start();
            } else {
                btn.setBackground(makeRoundRect(Color.parseColor("#171B24"), Color.parseColor("#252C3A"), dp(1), 18));
                btn.setTextColor(Color.parseColor("#C7D0DF"));
                v.animate().scaleX(1.0f).scaleY(1.0f).setDuration(80).start();
            }
        });
        btn.setOnClickListener(onClick);
        return btn;
    }

    private void updateHeaderInfo() {
        Date now = new Date();
        if (clockView != null) {
            clockView.setText(timeFmt.format(now));
        }
        if (metaView != null) {
            long availMb = getAvailMemMb();
            metaView.setText(dateFmt.format(now) + " · " + availMb + "MB");
        }
        if (screenModeBtn != null) {
            screenModeBtn.setText(OverscanHelper.isChairActive(this) ? "模式:椅子" : "模式:床上");
        }
    }

    private long getAvailMemMb() {
        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        if (am == null) return 0;
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return mi.availMem / (1024L * 1024L);
    }

    private void openCast() {
        if (launchComponent("com.hpplay.happyplay.aw", "com.hpplay.happyplay.aw.WelcomeActivity")) return;
        if (launchPackage("com.hpplay.happyplay.aw")) return;
        Toast.makeText(this, "未找到投屏应用", Toast.LENGTH_SHORT).show();
    }

    private void openHdmi() {
        if (launchComponent("com.formovie.tvinput", "com.formovie.tvinput.MainActivity")) return;
        if (launchPackage("com.formovie.tvinput")) return;
        Toast.makeText(this, "未找到 HDMI 入口", Toast.LENGTH_SHORT).show();
    }

    private void triggerFocusUi() {
        if (launchComponentInTask("com.fengmi.projector.imaging", "com.fengmi.projector.imaging.alias.FocusActivity")) {
            return;
        }
        try {
            Intent i = new Intent("com.fengmi.projector.imaging.action.START_FOCUS");
            startActivity(i);
            return;
        } catch (Throwable ignored) {
        }
        try {
            sendBroadcast(new Intent("fengos.intent.action.START_FOCUS"));
        } catch (Throwable ignored) {
            Toast.makeText(this, "未找到系统对焦组件", Toast.LENGTH_SHORT).show();
        }
    }

    private void showScreenModeMenu() {
        boolean isChair = OverscanHelper.isChairActive(this);
        boolean autoFocus = OverscanHelper.isAutoFocusOnSwitch(this);
        int[] c = OverscanHelper.getChairRect(this);
        int chairPct = Math.round((OverscanHelper.SCREEN_W - c[0] - c[2]) * 100f / OverscanHelper.SCREEN_W);
        String[] items = new String[]{
                (isChair ? "   " : "✓ ") + "床上模式（原始最大屏幕）",
                (isChair ? "✓ " : "   ") + "椅子模式（已记忆 · 约 " + chairPct + "% 小屏）",
                "🎛️ 实时调整「椅子模式」大小与位置（自动记忆）",
                "🎯 立即对焦（自动对焦 / 方向键手动微调）",
                "🔍 切换模式后自动呼出对焦：" + (autoFocus ? "已开启" : "已关闭"),
                "🔄 重置「椅子模式」为默认 72% 居中"
        };
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("投影画面模式（自动记忆）")
                .setItems(items, (dialog, which) -> {
                    if (which == 0) {
                        if (OverscanHelper.isAutoFocusOnSwitch(this)) {
                            pendingFocusTrigger = true;
                        }
                        if (OverscanHelper.applyBedMode(this)) {
                            updateHeaderInfo();
                            Toast.makeText(this, "已切换到：床上模式（最大原始画面）", Toast.LENGTH_SHORT).show();
                            if (pendingFocusTrigger) {
                                mainHandler.postDelayed(() -> {
                                    if (pendingFocusTrigger) {
                                        pendingFocusTrigger = false;
                                        triggerFocusUi();
                                    }
                                }, 600);
                            }
                        } else {
                            pendingFocusTrigger = false;
                            Toast.makeText(this, "切换失败：请确认已授权 WRITE_SECURE_SETTINGS", Toast.LENGTH_LONG).show();
                        }
                    } else if (which == 1) {
                        if (OverscanHelper.isAutoFocusOnSwitch(this)) {
                            pendingFocusTrigger = true;
                        }
                        if (OverscanHelper.applyChairMode(this)) {
                            updateHeaderInfo();
                            Toast.makeText(this, "已切换到：椅子模式（已记忆小屏）", Toast.LENGTH_SHORT).show();
                            if (pendingFocusTrigger) {
                                mainHandler.postDelayed(() -> {
                                    if (pendingFocusTrigger) {
                                        pendingFocusTrigger = false;
                                        triggerFocusUi();
                                    }
                                }, 600);
                            }
                        } else {
                            pendingFocusTrigger = false;
                            Toast.makeText(this, "切换失败：请确认已授权 WRITE_SECURE_SETTINGS", Toast.LENGTH_LONG).show();
                        }
                    } else if (which == 2) {
                        startActivity(new Intent(this, ScreenAdjustActivity.class));
                    } else if (which == 3) {
                        triggerFocusUi();
                    } else if (which == 4) {
                        boolean next = !OverscanHelper.isAutoFocusOnSwitch(this);
                        OverscanHelper.setAutoFocusOnSwitch(this, next);
                        Toast.makeText(this, next ? "已开启：切换床上/椅子模式后自动呼出对焦" : "已关闭切换后自动呼出对焦", Toast.LENGTH_SHORT).show();
                    } else if (which == 5) {
                        OverscanHelper.saveChairRect(this, OverscanHelper.DEF_L, OverscanHelper.DEF_T, OverscanHelper.DEF_R, OverscanHelper.DEF_B);
                        if (OverscanHelper.isChairActive(this)) {
                            OverscanHelper.applyChairMode(this);
                        }
                        Toast.makeText(this, "已重置椅子模式为默认 72% 居中", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void showProjectorMenu() {
        String[] items = new String[]{
                "手动梯形校正（推荐，比自动更准）",
                "自动梯形校正",
                "电动对焦",
                "峰米投影与画质设置"
        };
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("投影校正与画质")
                .setItems(items, (dialog, which) -> {
                    boolean ok = false;
                    if (which == 0) {
                        ok = launchComponentInTask("com.fengmi.projector.imaging", "com.fengmi.projector.imaging.alias.KeystoneActivity");
                    } else if (which == 1) {
                        ok = launchComponentInTask("com.fengmi.projector.imaging", "com.fengmi.projector.imaging.alias.AutoKeystoneActivity");
                    } else if (which == 2) {
                        ok = launchComponentInTask("com.fengmi.projector.imaging", "com.fengmi.projector.imaging.alias.FocusActivity");
                    } else if (which == 3) {
                        ok = launchComponentInTask("cn.formovie.fengos.settings", "cn.formovie.fengos.settings.ui.activity.MainActivity");
                        if (!ok) {
                            ok = launchComponentInTask("com.fengmi.projector.imaging", "com.fengmi.projector.imaging.access.ImagingFeatureActivity");
                        }
                    }
                    if (!ok) {
                        openSettings();
                    }
                })
                .show();
    }

    private void openSettings() {
        try {
            Intent i = new Intent(Settings.ACTION_SETTINGS);
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, "无法打开系统设置", Toast.LENGTH_SHORT).show();
        }
    }

    private void cleanMemory() {
        long before = getAvailMemMb();
        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        if (am != null) {
            String self = getPackageName();
            for (AppEntry e : allApps) {
                if (!self.equals(e.pkg)
                        && !e.pkg.contains("AirPlayer")
                        && !e.pkg.contains("hpplay")
                        && !e.pkg.contains("sogou")) {
                    try {
                        am.killBackgroundProcesses(e.pkg);
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        mainHandler.postDelayed(() -> {
            long after = getAvailMemMb();
            updateHeaderInfo();
            long diff = Math.max(0, after - before);
            Toast.makeText(this, "已清理后台缓存（+" + diff + " MB，当前可用 " + after + " MB）", Toast.LENGTH_SHORT).show();
        }, 350);
    }

    private boolean launchComponentInTask(String pkg, String cls) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.setComponent(new ComponentName(pkg, cls));
            startActivity(i);
            return true;
        } catch (Throwable ignored) {
            return launchComponent(pkg, cls);
        }
    }

    private boolean launchComponent(String pkg, String cls) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.setComponent(new ComponentName(pkg, cls));
            if (!"com.android.tv.settings".equals(pkg)) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            startActivity(i);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean launchPackage(String pkg) {
        PackageManager pm = getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) {
            i = pm.getLaunchIntentForPackage(pkg);
        }
        if (i != null) {
            try {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    private void reloadAppsAsync(boolean focusFirst) {
        loaderExec.execute(() -> {
            List<AppEntry> loaded = loadInstalledApps();
            mainHandler.post(() -> {
                allApps.clear();
                allApps.addAll(loaded);
                renderGrid();
                if (focusFirst && gridLayout.getChildCount() > 0) {
                    gridLayout.getChildAt(0).requestFocus();
                }
            });
        });
    }

    private List<AppEntry> loadInstalledApps() {
        PackageManager pm = getPackageManager();
        String selfPkg = getPackageName();
        Map<String, ResolveInfo> map = new LinkedHashMap<>();

        Intent tvIntent = new Intent(Intent.ACTION_MAIN, null);
        tvIntent.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        List<ResolveInfo> tvList = pm.queryIntentActivities(tvIntent, 0);
        if (tvList != null) {
            for (ResolveInfo ri : tvList) {
                if (ri.activityInfo != null && !selfPkg.equals(ri.activityInfo.packageName)) {
                    map.put(ri.activityInfo.packageName, ri);
                }
            }
        }

        Intent stdIntent = new Intent(Intent.ACTION_MAIN, null);
        stdIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> stdList = pm.queryIntentActivities(stdIntent, 0);
        if (stdList != null) {
            for (ResolveInfo ri : stdList) {
                if (ri.activityInfo != null && !selfPkg.equals(ri.activityInfo.packageName)) {
                    if (!map.containsKey(ri.activityInfo.packageName)) {
                        map.put(ri.activityInfo.packageName, ri);
                    }
                }
            }
        }

        Set<String> hiddenSet = new HashSet<>(prefs.getStringSet(KEY_HIDDEN, Collections.emptySet()));
        Set<String> pinnedSet = new HashSet<>(prefs.getStringSet(KEY_PINNED, Collections.emptySet()));
        List<String> customOrder = getCustomOrder();

        List<AppEntry> entries = new ArrayList<>();
        for (Map.Entry<String, ResolveInfo> item : map.entrySet()) {
            String pkg = item.getKey();
            ResolveInfo ri = item.getValue();
            ActivityInfo ai = ri.activityInfo;
            if ("com.android.tv.settings".equals(pkg) && ai.name != null && ai.name.contains("FallbackHome")) {
                continue;
            }
            AppEntry e = new AppEntry();
            e.pkg = pkg;
            e.activity = ai.name;
            CharSequence lbl = ri.loadLabel(pm);
            e.label = lbl != null ? lbl.toString().trim() : pkg;
            e.pinned = pinnedSet.contains(pkg);
            e.hidden = hiddenSet.contains(pkg);

            Bitmap cached = imageCache.get(pkg);
            if (cached != null && !cached.isRecycled()) {
                e.image = cached;
                e.isBanner = Boolean.TRUE.equals(bannerFlagCache.get(pkg));
            } else {
                Drawable banner = null;
                try {
                    banner = ai.loadBanner(pm);
                    if (banner == null && ai.applicationInfo != null) {
                        banner = ai.applicationInfo.loadBanner(pm);
                    }
                } catch (Throwable ignored) {
                }

                if (banner != null && banner.getIntrinsicWidth() > banner.getIntrinsicHeight() * 1.25f) {
                    e.isBanner = true;
                    e.image = drawableToScaledBitmap(banner, 280, 158);
                } else {
                    e.isBanner = false;
                    Drawable icon = null;
                    try {
                        icon = ri.loadIcon(pm);
                    } catch (Throwable ignored) {
                    }
                    if (icon != null) {
                        e.image = drawableToScaledBitmap(icon, 112, 112);
                    }
                }
                if (e.image != null) {
                    imageCache.put(pkg, e.image);
                    bannerFlagCache.put(pkg, e.isBanner);
                }
            }
            entries.add(e);
        }

        sortEntries(entries, customOrder);
        return entries;
    }

    private Bitmap drawableToScaledBitmap(Drawable d, int maxW, int maxH) {
        try {
            if (d instanceof BitmapDrawable) {
                Bitmap src = ((BitmapDrawable) d).getBitmap();
                if (src != null && !src.isRecycled()) {
                    if (src.getWidth() <= maxW && src.getHeight() <= maxH) {
                        return src;
                    }
                    float scale = Math.min((float) maxW / src.getWidth(), (float) maxH / src.getHeight());
                    int w = Math.max(1, Math.round(src.getWidth() * scale));
                    int h = Math.max(1, Math.round(src.getHeight() * scale));
                    return Bitmap.createScaledBitmap(src, w, h, true);
                }
            }
            int iw = d.getIntrinsicWidth();
            int ih = d.getIntrinsicHeight();
            int w = maxW;
            int h = maxH;
            if (iw > 0 && ih > 0) {
                float scale = Math.min((float) maxW / iw, (float) maxH / ih);
                w = Math.max(1, Math.round(iw * scale));
                h = Math.max(1, Math.round(ih * scale));
            }
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            d.setBounds(0, 0, w, h);
            d.draw(c);
            return bmp;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private List<String> getCustomOrder() {
        String raw = prefs.getString(KEY_ORDER, "");
        List<String> list = new ArrayList<>();
        if (!TextUtils.isEmpty(raw)) {
            for (String s : raw.split(",")) {
                if (!s.isEmpty()) list.add(s);
            }
        }
        return list;
    }

    private void saveCustomOrder(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(list.get(i));
        }
        prefs.edit().putString(KEY_ORDER, sb.toString()).apply();
    }

    private void sortEntries(List<AppEntry> entries, List<String> customOrder) {
        Collections.sort(entries, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
                int ca = customOrder.indexOf(a.pkg);
                int cb = customOrder.indexOf(b.pkg);
                if (ca >= 0 && cb >= 0) return Integer.compare(ca, cb);
                if (ca >= 0) return -1;
                if (cb >= 0) return 1;
                int pa = DEFAULT_PRIORITY.indexOf(a.pkg);
                int pb = DEFAULT_PRIORITY.indexOf(b.pkg);
                if (pa >= 0 && pb >= 0) return Integer.compare(pa, pb);
                if (pa >= 0) return -1;
                if (pb >= 0) return 1;
                return a.label.compareToIgnoreCase(b.label);
            }
        });
    }

    private int getEffectiveWidthPx() {
        if (rootLayout != null && rootLayout.getWidth() > 0) {
            return rootLayout.getWidth();
        }
        return OverscanHelper.getVisibleWidth(this);
    }

    private void renderGrid() {
        gridLayout.removeAllViews();
        List<AppEntry> visible = new ArrayList<>();
        int hiddenCount = 0;
        for (AppEntry e : allApps) {
            if (e.hidden) hiddenCount++;
            if (showHiddenMode || !e.hidden) {
                visible.add(e);
            }
        }

        if (showHiddenMode) {
            hiddenBtn.setText("返回桌面");
            modeBanner.setText("当前显示全部应用（含 " + hiddenCount + " 个已隐藏项，带半透明标记；长按确认键可取消隐藏，按返回键退出）");
            modeBanner.setVisibility(View.VISIBLE);
        } else {
            hiddenBtn.setText(hiddenCount > 0 ? ("隐藏(" + hiddenCount + ")") : "管理");
            modeBanner.setVisibility(View.GONE);
        }

        int effW = getEffectiveWidthPx();
        lastRenderedWidth = effW;
        int totalInnerW = Math.max(dp(320), effW - dp(56) - dp(8));
        int gap = dp(12);
        int cardW = (totalInnerW - gap * (GRID_COLS - 1)) / GRID_COLS;
        int cardH = Math.round(cardW * 0.62f);

        View focusTarget = null;
        for (int i = 0; i < visible.size(); i++) {
            final AppEntry app = visible.get(i);
            View card = buildAppCard(app, cardW, cardH);

            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = cardW;
            lp.height = cardH;
            int col = i % GRID_COLS;
            lp.rightMargin = (col == GRID_COLS - 1) ? 0 : gap;
            lp.bottomMargin = gap;
            gridLayout.addView(card, lp);

            if (lastFocusedPkg != null && lastFocusedPkg.equals(app.pkg)) {
                focusTarget = card;
            }
        }

        if (focusTarget != null) {
            focusTarget.requestFocus();
        } else if (gridLayout.getChildCount() > 0) {
            gridLayout.getChildAt(0).requestFocus();
        }
    }

    private View buildAppCard(final AppEntry app, int cardW, int cardH) {
        final FrameLayout card = new FrameLayout(this);
        card.setFocusable(true);
        card.setFocusableInTouchMode(false);
        card.setClickable(true);
        card.setLongClickable(true);
        card.setAlpha(app.hidden ? 0.45f : 1.0f);

        final int radiusDp = 12;
        card.setBackground(makeRoundRect(Color.parseColor("#161A23"), Color.parseColor("#232A38"), dp(1), radiusDp));

        // Inner clipped content container
        FrameLayout content = new FrameLayout(this);
        content.setClipToOutline(true);
        content.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(radiusDp - 1));
            }
        });
        FrameLayout.LayoutParams contentLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        int inset = dp(2);
        contentLp.setMargins(inset, inset, inset, inset);
        card.addView(content, contentLp);

        if (app.isBanner && app.image != null) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(app.image);
            content.addView(iv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            // Subtle bottom label scrim
            TextView tv = new TextView(this);
            tv.setText((app.pinned ? "★ " : "") + app.label);
            tv.setTextColor(Color.parseColor("#F0F4FA"));
            tv.setTextSize(12);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tv.setGravity(Gravity.CENTER_VERTICAL);
            tv.setPadding(dp(10), dp(4), dp(10), dp(5));
            GradientDrawable scrim = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x00000000, 0xCC0B0E14});
            tv.setBackground(scrim);
            FrameLayout.LayoutParams tvLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
            content.addView(tv, tvLp);
        } else {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            box.setPadding(dp(8), dp(6), dp(8), dp(6));

            ImageView iv = new ImageView(this);
            int iconSize = Math.round(cardH * 0.44f);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(iconSize, iconSize);
            if (app.image != null) {
                iv.setImageBitmap(app.image);
            }
            box.addView(iv, ivLp);

            TextView tv = new TextView(this);
            tv.setText((app.pinned ? "★ " : "") + app.label);
            tv.setTextColor(Color.parseColor("#DCE3EE"));
            tv.setTextSize(12);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tv.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tvLp.topMargin = dp(5);
            box.addView(tv, tvLp);

            content.addView(box, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        // Crisp focus border overlay
        final View border = new View(this);
        border.setBackground(makeRoundRect(Color.TRANSPARENT, Color.parseColor("#F4F7FC"), dp(3), radiusDp));
        border.setVisibility(View.INVISIBLE);
        card.addView(border, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        card.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                lastFocusedPkg = app.pkg;
                border.setVisibility(View.VISIBLE);
                card.setBackground(makeRoundRect(Color.parseColor("#222938"), Color.parseColor("#F4F7FC"), dp(1), radiusDp));
                v.animate().scaleX(1.045f).scaleY(1.045f).setDuration(85).start();
            } else {
                border.setVisibility(View.INVISIBLE);
                card.setBackground(makeRoundRect(Color.parseColor("#161A23"), Color.parseColor("#232A38"), dp(1), radiusDp));
                v.animate().scaleX(1.0f).scaleY(1.0f).setDuration(85).start();
            }
        });

        card.setOnClickListener(v -> {
            if (!launchComponent(app.pkg, app.activity)) {
                if (!launchPackage(app.pkg)) {
                    Toast.makeText(this, "无法启动 " + app.label, Toast.LENGTH_SHORT).show();
                }
            }
        });

        card.setOnLongClickListener(v -> {
            showAppActionDialog(app);
            return true;
        });

        card.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_MENU) {
                showAppActionDialog(app);
                return true;
            }
            return false;
        });

        return card;
    }

    private void showAppActionDialog(final AppEntry app) {
        String[] items = new String[]{
                app.pinned ? "取消置顶" : "置顶到最前",
                "向前移动一位",
                "向后移动一位",
                app.hidden ? "取消隐藏（恢复到桌面）" : "从桌面隐藏此应用",
                "应用详情（强行停止 / 清缓存）"
        };

        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(app.label)
                .setItems(items, (dialog, which) -> {
                    if (which == 0) {
                        togglePin(app);
                    } else if (which == 1) {
                        moveApp(app, -1);
                    } else if (which == 2) {
                        moveApp(app, 1);
                    } else if (which == 3) {
                        toggleHidden(app);
                    } else if (which == 4) {
                        openAppDetails(app.pkg);
                    }
                })
                .show();
    }

    private void togglePin(AppEntry app) {
        Set<String> pinned = new HashSet<>(prefs.getStringSet(KEY_PINNED, Collections.emptySet()));
        if (app.pinned) {
            pinned.remove(app.pkg);
            app.pinned = false;
        } else {
            pinned.add(app.pkg);
            app.pinned = true;
        }
        prefs.edit().putStringSet(KEY_PINNED, pinned).apply();
        sortEntries(allApps, getCustomOrder());
        renderGrid();
    }

    private void toggleHidden(AppEntry app) {
        Set<String> hidden = new HashSet<>(prefs.getStringSet(KEY_HIDDEN, Collections.emptySet()));
        if (app.hidden) {
            hidden.remove(app.pkg);
            app.hidden = false;
        } else {
            hidden.add(app.pkg);
            app.hidden = true;
        }
        prefs.edit().putStringSet(KEY_HIDDEN, hidden).apply();
        renderGrid();
    }

    private void moveApp(AppEntry app, int delta) {
        List<String> order = new ArrayList<>();
        for (AppEntry e : allApps) {
            order.add(e.pkg);
        }
        int idx = order.indexOf(app.pkg);
        int target = idx + delta;
        if (idx >= 0 && target >= 0 && target < order.size()) {
            Collections.swap(order, idx, target);
            saveCustomOrder(order);
            sortEntries(allApps, order);
            renderGrid();
        }
    }

    private void openAppDetails(String pkg) {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(Uri.parse("package:" + pkg));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable ignored) {
        }
    }
}
