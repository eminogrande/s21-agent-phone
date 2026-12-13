package de.emin.agentphone;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * Recording pill: a timer and rolling bars from the levels the recorder pushes in.
 * Draws only on {@link #sample}, {@link #transcribing} and {@link #reset}; no timers, threads or
 * self-scheduled frames. {@code sample} must be called on the UI thread.
 */
final class VoiceWave extends View {
    private static final int FIELD = 0xFF222A34, ACCENT = 0xFF7BE0C3, MUTED = 0xFF93A0B4,
            TEXT = 0xFFE8EEF7;
    private static final float HEIGHT_DP = 48f, WIDTH_DP = 220f;
    private static final float PAD_DP = 12f, GAP_DP = 2f, BAR_DP = 2f, INSET_DP = 9f;
    private static final float TIMER_SP = 12f, STATUS_SP = 13f;
    private static final int CAPACITY = 96;
    private static final String STATUS = "Transcribing…";

    private final Paint pill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bars = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] levels = new float[CAPACITY];
    private final float density, scaled;

    private int count, next, elapsed;
    private boolean done;

    VoiceWave(Context context) {
        super(context);
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        density = metrics.density;
        scaled = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 1f, metrics);
        pill.setColor(FIELD);
        bars.setColor(ACCENT);
        label.setTypeface(Typeface.DEFAULT);
        label.setTextSize(sp(TIMER_SP));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    /** Drop the recording and return to the bar view. */
    void reset() {
        count = next = elapsed = 0;
        done = false;
        invalidate();
    }

    /** Append one real level, 0..1, with the recording clock in milliseconds. */
    void sample(float level, int elapsedMillis) {
        if (done) return;
        float value = Float.isNaN(level) ? 0f : Math.max(0f, Math.min(1f, level));
        levels[next] = value;
        next = (next + 1) % CAPACITY;
        if (count < CAPACITY) count++;
        elapsed = Math.max(0, elapsedMillis);
        // Equal new levels still shift older bars across the display.
        invalidate();
    }

    /** Replace the bars with a status line while the take is transcribed. */
    void transcribing() {
        if (done) return;
        done = true;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(
                resolveSize(Math.round(dp(WIDTH_DP)), widthSpec),
                resolveSize(Math.round(dp(HEIGHT_DP)), heightSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int width = getWidth(), height = getHeight();
        if (width <= 0 || height <= 0) return;
        float radius = height / 2f;
        canvas.drawRoundRect(0f, 0f, width, height, radius, radius, pill);

        float pad = Math.min(dp(PAD_DP), width * 0.12f);
        if (done) {
            drawStatus(canvas, width, height, pad);
            return;
        }

        float timerSize = clampToHeight(sp(TIMER_SP), height);
        label.setTextSize(timerSize);
        label.setTextAlign(Paint.Align.RIGHT);
        label.setColor(MUTED);
        String clock = clock(elapsed);
        float right = width - pad;
        float areaRight = right - label.measureText(clock) - dp(8f);
        if (areaRight - pad >= dp(20f)) {
            canvas.drawText(clock, right, baseline(label, height), label);
        } else {
            areaRight = right;
        }
        drawBars(canvas, pad, areaRight, height);
    }

    private void drawBars(Canvas canvas, float left, float right, int height) {
        if (count <= 0 || right <= left) return;
        float bar = dp(BAR_DP), gap = dp(GAP_DP), pitch = bar + gap;
        if (pitch <= 0f) return;
        int slots = Math.max(1, (int) ((right - left + gap) / pitch));
        int shown = Math.min(slots, count);
        float half = Math.max(dp(1f), (height - 2f * dp(INSET_DP)) / 2f);
        float middle = height / 2f, corner = bar / 2f;
        for (int i = 0; i < shown; i++) {
            float x = right - i * pitch;
            if (x - bar < left) break;
            float level = levels[((next - 1 - i) % CAPACITY + CAPACITY) % CAPACITY];
            if (level <= 0.01f) continue;
            float extent = Math.max(corner, level * half);
            canvas.drawRoundRect(x - bar, middle - extent, x, middle + extent, corner, corner, bars);
        }
    }

    private void drawStatus(Canvas canvas, int width, int height, float pad) {
        label.setTextAlign(Paint.Align.CENTER);
        label.setColor(TEXT);
        float size = clampToHeight(sp(STATUS_SP), height);
        label.setTextSize(size);
        float available = width - 2f * pad;
        float measured = label.measureText(STATUS);
        if (measured > available && measured > 0f) {
            label.setTextSize(Math.max(dp(8f), size * available / measured));
        }
        canvas.drawText(STATUS, width / 2f, baseline(label, height), label);
    }

    /** Keep scaled text inside a short pill when the system font scale is large. */
    private float clampToHeight(float size, int height) {
        label.setTextSize(size);
        float span = label.descent() - label.ascent();
        float limit = height * 0.8f;
        if (span > limit && span > 0f) {
            size = Math.max(dp(8f), size * limit / span);
            label.setTextSize(size);
        }
        return size;
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setText(done ? STATUS : "Recording " + clock(elapsed));
    }

    private static float baseline(Paint paint, float height) {
        return height / 2f - (paint.descent() + paint.ascent()) / 2f;
    }

    private static String clock(int millis) {
        int seconds = Math.max(0, millis) / 1000;
        int rest = seconds % 60;
        return (seconds / 60) + ":" + (rest < 10 ? "0" : "") + rest;
    }

    private float dp(float value) {
        return value * density;
    }

    private float sp(float value) {
        return value * scaled;
    }
}
