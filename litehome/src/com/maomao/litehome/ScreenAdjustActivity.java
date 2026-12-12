package com.maomao.litehome;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class ScreenAdjustActivity extends Activity {

    // 0 = 移动位置 (方向键平移), 1 = 等比缩放 (上放大/下缩小, 左右微调宽)
    private int adjustMode = 0;
    private int curL, curT, curR, curB;
    private int origL, origT, origR, origB;
    private boolean origWasChair;
    private boolean saved = false;

    private TextView modeBadge;
    private TextView infoView;
    private TextView hintView;

    private static final int STEP_MOVE = 24;
    private static final int STEP_SCALE_X = 32;
    private static final int STEP_SCALE_Y = 18; // exact 16:9 ratio!

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        origWasChair = OverscanHelper.isChairActive(this);
        int[] chair = OverscanHelper.getChairRect(this);
        if (origWasChair) {
            origL = chair[0]; origT = chair[1]; origR = chair[2]; origB = chair[3];
        } else {
            origL = 0; origT = 0; origR = 0; origB = 0;
        }
        curL = chair[0]; curT = chair[1]; curR = chair[2]; curB = chair[3];

        buildUi();
        if (!OverscanHelper.applyOverscanRaw(curL, curT, curR, curB)) {
            Toast.makeText(this, "缺少画面调节权限，请确认已通过 ADB 授权 WRITE_SECURE_SETTINGS", Toast.LENGTH_LONG).show();
        }
        refreshLabels();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable roundRect(int fill, int stroke, int strokeDp, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fill);
        gd.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) {
            gd.setStroke(dp(strokeDp), stroke);
        }
        return gd;
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0A0D12"));

        // Bright calibration frame hugging the exact 4 outer edges of the active screen
        View frame = new View(this);
        frame.setBackground(roundRect(Color.TRANSPARENT, Color.parseColor("#4DA3FF"), 3, 2));
        root.addView(frame, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Center floating card
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(26), dp(20), dp(26), dp(20));
        card.setBackground(roundRect(Color.parseColor("#E6141923"), Color.parseColor("#354259"), 1, 16));

        TextView title = new TextView(this);
        title.setText("椅子小屏 · 实时调节");
        title.setTextColor(Color.WHITE);
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(title);

        modeBadge = new TextView(this);
        modeBadge.setTextSize(13);
        modeBadge.setTypeface(Typeface.DEFAULT_BOLD);
        modeBadge.setPadding(dp(12), dp(5), dp(12), dp(5));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.topMargin = dp(8);
        card.addView(modeBadge, badgeLp);

        infoView = new TextView(this);
        infoView.setTextColor(Color.parseColor("#B6C2D6"));
        infoView.setTextSize(12);
        infoView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        infoLp.topMargin = dp(8);
        card.addView(infoView, infoLp);

        hintView = new TextView(this);
        hintView.setTextColor(Color.parseColor("#D9E2F2"));
        hintView.setTextSize(12);
        hintView.setLineSpacing(dp(3), 1.0f);
        hintView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = dp(8);
        card.addView(hintView, hintLp);

        TextView foot = new TextView(this);
        foot.setText("短按[确认] 切换移动/缩放 · 长按[确认]或[菜单] 保存 · [返回] 取消");
        foot.setTextColor(Color.parseColor("#7CE0A3"));
        foot.setTextSize(11);
        foot.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footLp.topMargin = dp(10);
        card.addView(foot, footLp);

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        cardLp.setMargins(dp(24), dp(16), dp(24), dp(16));
        root.addView(card, cardLp);

        setContentView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (getWindow() != null) {
            getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
    }

    private void refreshLabels() {
        int w = OverscanHelper.SCREEN_W - curL - curR;
        int h = OverscanHelper.SCREEN_H - curT - curB;
        int pct = Math.round(w * 100f / OverscanHelper.SCREEN_W);
        if (adjustMode == 0) {
            modeBadge.setText("当前模式：移动画面位置（方向键 ↑↓←→ 平移）");
            modeBadge.setTextColor(Color.parseColor("#0D1520"));
            modeBadge.setBackground(roundRect(Color.parseColor("#69B4FF"), 0, 0, 14));
            hintView.setText("↑ 向上移   ↓ 向下移   ← 向左移   → 向右移\n（观察墙面四周蓝框，把画面挪到椅子正前方）");
        } else {
            modeBadge.setText("当前模式：调节画面大小（↑ 放大 / ↓ 缩小）");
            modeBadge.setTextColor(Color.parseColor("#0D1520"));
            modeBadge.setBackground(roundRect(Color.parseColor("#F5C36A"), 0, 0, 14));
            hintView.setText("↑ / → 放大画面（16:9 等比）    ↓ / ← 缩小画面（16:9 等比）\n（大小调好后再按一次确认键即可微调位置）");
        }
        infoView.setText("画面尺寸约 " + pct + "%（" + w + " × " + h + "）  |  边距 左" + curL + " 上" + curT + " 右" + curR + " 下" + curB);
    }

    private void applyCurrent() {
        int[] c = OverscanHelper.clamp(curL, curT, curR, curB);
        curL = c[0]; curT = c[1]; curR = c[2]; curB = c[3];
        OverscanHelper.applyOverscanRaw(curL, curT, curR, curB);
        refreshLabels();
    }

    private void saveAndFinish() {
        OverscanHelper.saveChairRect(this, curL, curT, curR, curB);
        OverscanHelper.applyChairMode(this);
        saved = true;
        Toast.makeText(this, "已永久保存「椅子小屏」模板并等比缩放！", Toast.LENGTH_SHORT).show();
        finish();
    }

    private boolean centerLongHandled = false;

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            if (event.getRepeatCount() == 0) {
                centerLongHandled = false;
                event.startTracking();
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            saveAndFinish();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (adjustMode == 0) {
                int shift = Math.min(STEP_MOVE, curL);
                curL -= shift;
                curR += shift;
            } else {
                // shrink 16:9
                curL += STEP_SCALE_X;
                curR += STEP_SCALE_X;
                curT += STEP_SCALE_Y;
                curB += STEP_SCALE_Y;
            }
            applyCurrent();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (adjustMode == 0) {
                int shift = Math.min(STEP_MOVE, curR);
                curR -= shift;
                curL += shift;
            } else {
                // enlarge 16:9
                curL = Math.max(0, curL - STEP_SCALE_X);
                curR = Math.max(0, curR - STEP_SCALE_X);
                curT = Math.max(0, curT - STEP_SCALE_Y);
                curB = Math.max(0, curB - STEP_SCALE_Y);
            }
            applyCurrent();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            if (adjustMode == 0) {
                int shift = Math.min(STEP_MOVE, curT);
                curT -= shift;
                curB += shift;
            } else {
                // enlarge 16:9
                curL = Math.max(0, curL - STEP_SCALE_X);
                curR = Math.max(0, curR - STEP_SCALE_X);
                curT = Math.max(0, curT - STEP_SCALE_Y);
                curB = Math.max(0, curB - STEP_SCALE_Y);
            }
            applyCurrent();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (adjustMode == 0) {
                int shift = Math.min(STEP_MOVE, curB);
                curB -= shift;
                curT += shift;
            } else {
                // shrink 16:9
                curL += STEP_SCALE_X;
                curR += STEP_SCALE_X;
                curT += STEP_SCALE_Y;
                curB += STEP_SCALE_Y;
            }
            applyCurrent();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyLongPress(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            centerLongHandled = true;
            saveAndFinish();
            return true;
        }
        return super.onKeyLongPress(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            if (!centerLongHandled) {
                adjustMode = (adjustMode == 0) ? 1 : 0;
                refreshLabels();
            }
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override
    public void onBackPressed() {
        if (!saved) {
            if (origWasChair) {
                OverscanHelper.applyOverscanRaw(origL, origT, origR, origB);
                OverscanHelper.applyDensityRaw(OverscanHelper.computeScaledDensity(origL, origT, origR, origB));
                OverscanHelper.setActiveMode(this, true);
            } else {
                OverscanHelper.applyBedMode(this);
            }
            Toast.makeText(this, "已取消调节并恢复原画面", Toast.LENGTH_SHORT).show();
        }
        super.onBackPressed();
    }
}
