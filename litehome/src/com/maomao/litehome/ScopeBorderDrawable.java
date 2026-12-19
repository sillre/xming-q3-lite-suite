package com.maomao.litehome;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

/**
 * Pure vector scope-border & keystone calibration wallpaper drawable.
 * Zero bitmap memory overhead, razor-sharp at native 1920x1080.
 */
public class ScopeBorderDrawable extends Drawable {

    public static final int MODE_SCOPE = 0;       // Default dark tactical scope lock border
    public static final int MODE_CALIBRATE = 1;   // High-contrast keystone alignment grid + circle
    public static final int MODE_DARK = 2;        // Original solid dark #0D0F14

    private int mode;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final DashPathEffect dashEffect = new DashPathEffect(new float[]{12f, 10f}, 0f);
    private final DashPathEffect fineDash = new DashPathEffect(new float[]{6f, 8f}, 0f);

    public ScopeBorderDrawable(int mode) {
        this.mode = mode;
        textPaint.setTypeface(Typeface.MONOSPACE);
        textPaint.setTextSize(15f);
    }

    public int getMode() {
        return mode;
    }

    public void setMode(int newMode) {
        if (this.mode != newMode) {
            this.mode = newMode;
            invalidateSelf();
        }
    }

    @Override
    public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        float w = bounds.width();
        float h = bounds.height();
        if (w <= 0 || h <= 0) {
            return;
        }
        canvas.save();
        canvas.translate(bounds.left, bounds.top);

        if (mode == MODE_DARK) {
            canvas.drawColor(Color.parseColor("#0D0F14"));
        } else if (mode == MODE_CALIBRATE) {
            drawCalibration(canvas, w, h);
        } else {
            drawScope(canvas, w, h);
        }
        canvas.restore();
    }

    private void drawScope(Canvas c, float w, float h) {
        // 1. Deep obsidian backdrop
        c.drawColor(Color.parseColor("#060A10"));

        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float minDim = Math.min(w, h);

        // 2. Subtle 16x9 square precision grid
        paint.reset();
        paint.setAntiAlias(false);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1f);
        paint.setColor(0xFF132234);
        int cols = 16;
        int rows = 9;
        for (int i = 1; i < cols; i++) {
            float x = w * i / cols;
            c.drawLine(x, 18f, x, h - 18f, paint);
        }
        for (int j = 1; j < rows; j++) {
            float y = h * j / rows;
            c.drawLine(18f, y, w - 18f, y, paint);
        }

        // 3. Subtle optical diagonal hairlines (only corner-zone feel)
        paint.setAntiAlias(true);
        paint.setColor(0x1E38E8FF);
        paint.setStrokeWidth(1f);
        paint.setPathEffect(fineDash);
        c.drawLine(0f, 0f, w, h, paint);
        c.drawLine(w, 0f, 0f, h, paint);
        paint.setPathEffect(null);

        // 4. Rangefinder concentric optical rings
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0x2838E8FF);
        paint.setStrokeWidth(1.5f);
        paint.setPathEffect(dashEffect);
        c.drawCircle(cx, cy, minDim * 0.44f, paint);
        paint.setPathEffect(null);

        paint.setColor(0x2038E8FF);
        paint.setStrokeWidth(1.5f);
        c.drawCircle(cx, cy, minDim * 0.31f, paint);

        // Center micro reticle
        paint.setColor(0x4A4BE8FF);
        paint.setStrokeWidth(1.5f);
        c.drawCircle(cx, cy, 18f, paint);
        c.drawLine(cx - 56f, cy, cx - 12f, cy, paint);
        c.drawLine(cx + 12f, cy, cx + 56f, cy, paint);
        c.drawLine(cx, cy - 56f, cx, cy - 12f, paint);
        c.drawLine(cx, cy + 12f, cx, cy + 56f, paint);
        paint.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy, 3f, paint);

        // 5. Exact outer edge lock border (0px margin, reveals clipping/skew/wave instantly)
        paint.setStyle(Paint.Style.STROKE);
        paint.setAntiAlias(false);
        // Subtle glow halo just inside the edge
        paint.setColor(0x3838E8FF);
        paint.setStrokeWidth(9f);
        c.drawRect(4.5f, 4.5f, w - 4.5f, h - 4.5f, paint);
        // Crisp razor edge line right at screen boundary
        paint.setColor(0xFF4BE8FF);
        paint.setStrokeWidth(3f);
        c.drawRect(1.5f, 1.5f, w - 1.5f, h - 1.5f, paint);

        // 6. Double-wall inner lock hairline
        paint.setColor(0x6638E8FF);
        paint.setStrokeWidth(1.5f);
        c.drawRect(18f, 18f, w - 18f, h - 18f, paint);

        // 7. Ruler graduations (vernier ticks) along all 4 outer edges
        int hSteps = 32;
        for (int i = 1; i < hSteps; i++) {
            if (i == hSteps / 2) continue;
            float x = w * i / hSteps;
            boolean major = (i % 4 == 0);
            boolean med = (i % 2 == 0);
            float len = major ? 24f : (med ? 15f : 9f);
            paint.setStrokeWidth(major ? 2.2f : (med ? 1.5f : 1f));
            paint.setColor(major ? 0xCC70EEFF : (med ? 0x804BE8FF : 0x4A4BE8FF));
            c.drawLine(x, 2f, x, len, paint);
            c.drawLine(x, h - 2f, x, h - len, paint);
        }
        int vSteps = 18;
        for (int j = 1; j < vSteps; j++) {
            if (j == vSteps / 2) continue;
            float y = h * j / vSteps;
            boolean major = (j % 3 == 0);
            float len = major ? 24f : 12f;
            paint.setStrokeWidth(major ? 2.2f : 1.3f);
            paint.setColor(major ? 0xCC70EEFF : 0x664BE8FF);
            c.drawLine(2f, y, len, y, paint);
            c.drawLine(w - 2f, y, w - len, y, paint);
        }

        // 8. Heavy tactical corner L-brackets + glow + corner target dots
        paint.setAntiAlias(true);
        float brkLen = Math.max(72f, minDim * 0.092f);
        float inset = 5f;
        // Soft cyan glow behind brackets
        paint.setColor(0x4038E8FF);
        paint.setStrokeWidth(13f);
        paint.setStrokeCap(Paint.Cap.SQUARE);
        drawCornerBrackets(c, w, h, inset, brkLen);
        // Sharp ice-cyan core brackets
        paint.setColor(0xFFC8FBFF);
        paint.setStrokeWidth(5f);
        drawCornerBrackets(c, w, h, inset, brkLen);

        // Corner 45-degree precision ticks + tiny diamond marker
        paint.setStrokeWidth(2f);
        paint.setColor(0xAA70EEFF);
        float diagOff = 24f;
        float diagLen = 14f;
        c.drawLine(diagOff, diagOff, diagOff + diagLen, diagOff + diagLen, paint);
        c.drawLine(w - diagOff, diagOff, w - diagOff - diagLen, diagOff + diagLen, paint);
        c.drawLine(diagOff, h - diagOff, diagOff + diagLen, h - diagOff - diagLen, paint);
        c.drawLine(w - diagOff, h - diagOff, w - diagOff - diagLen, h - diagOff - diagLen, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f);
        paint.setColor(0x884BE8FF);
        c.drawCircle(30f, 30f, 6f, paint);
        c.drawCircle(w - 30f, 30f, 6f, paint);
        c.drawCircle(30f, h - 30f, 6f, paint);
        c.drawCircle(w - 30f, h - 30f, 6f, paint);

        // 9. Midpoint alignment chevrons (Top / Bottom / Left / Right exact centers)
        drawMidpointChevrons(c, w, h, 0xFFE8FCFF, 0xFF4BE8FF, 12f, 34f);

        // 10. Crisp tiny edge labels tucked cleanly in the outer margin
        textPaint.setColor(0x994BE8FF);
        textPaint.setTextSize(14f);
        textPaint.setTextAlign(Paint.Align.LEFT);
        c.drawText("TL", 42f, 36f, textPaint);
        textPaint.setTextAlign(Paint.Align.RIGHT);
        c.drawText("TR", w - 42f, 36f, textPaint);
        textPaint.setTextAlign(Paint.Align.LEFT);
        c.drawText("BL · " + (int) w + "×" + (int) h, 42f, h - 26f, textPaint);
        textPaint.setTextAlign(Paint.Align.RIGHT);
        c.drawText("BR", w - 42f, h - 26f, textPaint);
    }

    private void drawCalibration(Canvas c, float w, float h) {
        c.drawColor(Color.BLACK);

        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float minDim = Math.min(w, h);

        // 16x9 crisp square calibration grid
        paint.reset();
        paint.setAntiAlias(false);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0x66FFFFFF);
        paint.setStrokeWidth(1.5f);
        int cols = 16;
        int rows = 9;
        for (int i = 1; i < cols; i++) {
            float x = w * i / cols;
            c.drawLine(x, 0f, x, h, paint);
        }
        for (int j = 1; j < rows; j++) {
            float y = h * j / rows;
            c.drawLine(0f, y, w, y, paint);
        }

        // Corner-to-corner diagonals
        paint.setAntiAlias(true);
        paint.setColor(0x5500FF66);
        paint.setStrokeWidth(2f);
        c.drawLine(0f, 0f, w, h, paint);
        c.drawLine(w, 0f, 0f, h, paint);

        // Aspect-ratio check circles (if oval, keystone is stretched!)
        paint.setColor(0xAA00FF66);
        paint.setStrokeWidth(2.5f);
        c.drawCircle(cx, cy, minDim * 0.45f, paint);
        paint.setColor(0x88FFFFFF);
        paint.setStrokeWidth(1.5f);
        c.drawCircle(cx, cy, minDim * 0.25f, paint);

        // Corner target circles
        c.drawCircle(90f, 90f, 44f, paint);
        c.drawCircle(w - 90f, 90f, 44f, paint);
        c.drawCircle(90f, h - 90f, 44f, paint);
        c.drawCircle(w - 90f, h - 90f, 44f, paint);

        // Center bright crosshairs
        paint.setAntiAlias(false);
        paint.setColor(0xCC00FF66);
        paint.setStrokeWidth(2.5f);
        c.drawLine(0f, cy, w, cy, paint);
        c.drawLine(cx, 0f, cx, h, paint);

        // Outer pure white frame right on pixel boundary
        paint.setColor(Color.WHITE);
        paint.setStrokeWidth(6f);
        c.drawRect(3f, 3f, w - 3f, h - 3f, paint);

        // Inner neon green frame
        paint.setColor(0xFF00FF66);
        paint.setStrokeWidth(3f);
        c.drawRect(22f, 22f, w - 22f, h - 22f, paint);

        // Heavy corner brackets
        paint.setAntiAlias(true);
        paint.setColor(0xFF00FF66);
        paint.setStrokeWidth(8f);
        paint.setStrokeCap(Paint.Cap.SQUARE);
        drawCornerBrackets(c, w, h, 4f, Math.max(96f, minDim * 0.11f));

        // Midpoint chevrons
        drawMidpointChevrons(c, w, h, Color.WHITE, 0xFF00FF66, 15f, 44f);
    }

    private void drawCornerBrackets(Canvas c, float w, float h, float inset, float len) {
        // Top-left
        c.drawLine(inset, inset, inset + len, inset, paint);
        c.drawLine(inset, inset, inset, inset + len, paint);
        // Top-right
        c.drawLine(w - inset - len, inset, w - inset, inset, paint);
        c.drawLine(w - inset, inset, w - inset, inset + len, paint);
        // Bottom-left
        c.drawLine(inset, h - inset, inset + len, h - inset, paint);
        c.drawLine(inset, h - inset - len, inset, h - inset, paint);
        // Bottom-right
        c.drawLine(w - inset - len, h - inset, w - inset, h - inset, paint);
        c.drawLine(w - inset, h - inset - len, w - inset, h - inset, paint);
    }

    private void drawMidpointChevrons(Canvas c, float w, float h, int fillCol, int lineCol, float triSize, float lineLen) {
        float cx = w * 0.5f;
        float cy = h * 0.5f;

        // Index ticks pointing inward
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f);
        paint.setColor(lineCol);
        c.drawLine(cx, 2f, cx, lineLen, paint);
        c.drawLine(cx, h - 2f, cx, h - lineLen, paint);
        c.drawLine(2f, cy, lineLen, cy, paint);
        c.drawLine(w - 2f, cy, w - lineLen, cy, paint);

        // Filled bright triangles at exact midpoints
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fillCol);

        // Top
        path.reset();
        path.moveTo(cx - triSize * 0.65f, 2f);
        path.lineTo(cx + triSize * 0.65f, 2f);
        path.lineTo(cx, 2f + triSize);
        path.close();
        c.drawPath(path, paint);

        // Bottom
        path.reset();
        path.moveTo(cx - triSize * 0.65f, h - 2f);
        path.lineTo(cx + triSize * 0.65f, h - 2f);
        path.lineTo(cx, h - 2f - triSize);
        path.close();
        c.drawPath(path, paint);

        // Left
        path.reset();
        path.moveTo(2f, cy - triSize * 0.65f);
        path.lineTo(2f, cy + triSize * 0.65f);
        path.lineTo(2f + triSize, cy);
        path.close();
        c.drawPath(path, paint);

        // Right
        path.reset();
        path.moveTo(w - 2f, cy - triSize * 0.65f);
        path.lineTo(w - 2f, cy + triSize * 0.65f);
        path.lineTo(w - 2f - triSize, cy);
        path.close();
        c.drawPath(path, paint);
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
