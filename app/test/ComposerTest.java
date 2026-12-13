package de.emin.agentphone;

import android.app.*;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.*;
import android.util.DisplayMetrics;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;

public final class ComposerTest extends Instrumentation {
    @Override public void onCreate(Bundle arguments) { super.onCreate(arguments); start(); }
    @Override public void onStart() {
        String error;
        try {
            final MainActivity activity = (MainActivity) startActivitySync(new Intent(Intent.ACTION_MAIN)
                    .setClassName(getTargetContext(), MainActivity.class.getName())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            final String[] failure = new String[1];
            runOnMainSync(() -> {
                try { failure[0] = inspect(activity); }
                catch (Throwable problem) { failure[0] = problem.toString(); }
            });
            error = failure[0];
            if (error == null) {
                micTap(activity, false);
                micTap(activity, true);
            }
        } catch (Throwable problem) { error = problem.toString(); }
        boolean passed = error == null;
        Bundle result = new Bundle();
        result.putBoolean("passed", passed);
        result.putString("message", passed ? "Composer, attachment anchor/removal, wave, send/edit, long draft, icons, status/preview and mic checks passed" : error);
        if (!passed) result.putString("error", error);
        finish(passed ? Activity.RESULT_OK : Activity.RESULT_CANCELED, result);
    }
    // Dispatch a real down/up pair through the composer, without granting Android
    // permissions or pressing any affirmative dialog button.
    private void micTap(MainActivity activity, boolean replying) throws Exception {
        if (!replying && (!LocalModel.voiceReady(activity.getFilesDir())
                || activity.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                == android.content.pm.PackageManager.PERMISSION_GRANTED)) return;
        java.lang.reflect.Field partial = MainActivity.class.getDeclaredField("partial");
        java.lang.reflect.Field pending = MainActivity.class.getDeclaredField("pending");
        java.lang.reflect.Method busy = MainActivity.class.getDeclaredMethod("setBusy", String.class);
        partial.setAccessible(true);
        pending.setAccessible(true);
        busy.setAccessible(true);
        boolean[] hit = {false}, shown = {false};
        runOnMainSync(() -> {
            try {
                if (replying) {
                    partial.set(activity, "");
                    pending.setBoolean(activity, true);
                    busy.invoke(activity, "Synthetic reply");
                }
                View root = activity.findViewById(android.R.id.content);
                View mic = find(root, ImageButton.class, "Dictate offline");
                if (mic == null || !mic.isEnabled() || !mic.isClickable()) return;
                Rect bounds = new Rect(0, 0, mic.getWidth(), mic.getHeight());
                ((ViewGroup) root).offsetDescendantRectToMyCoords(mic, bounds);
                long now = android.os.SystemClock.uptimeMillis();
                for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
                    MotionEvent event = MotionEvent.obtain(now, now, action, bounds.centerX(), bounds.centerY(), 0);
                    try { if (!root.dispatchTouchEvent(event)) return; }
                    finally { event.recycle(); }
                }
                hit[0] = true;
            } catch (ReflectiveOperationException failed) { throw new AssertionError(failed); }
        });
        waitForIdleSync();
        runOnMainSync(() -> {
            for (View root : android.view.inspector.WindowInspector.getGlobalWindowViews()) {
                Button button = root.findViewById(android.R.id.button1);
                if (button != null && (replying ? "Dictate" : "Continue").contentEquals(button.getText())) {
                    shown[0] = true;
                    root.findViewById(android.R.id.button2).performClick();
                }
            }
            if (replying) {
                try {
                    pending.setBoolean(activity, false);
                    busy.invoke(activity, new Object[]{null});
                } catch (ReflectiveOperationException failed) { throw new AssertionError(failed); }
            }
        });
        waitForIdleSync();
        if (!hit[0] || !shown[0]) throw new AssertionError("Mic tap " + (replying ? "during reply" : "idle")
                + ": hit=" + hit[0] + " dialog=" + shown[0]);
    }

    private static String inspect(MainActivity activity) {
        View root = activity.findViewById(android.R.id.content);
        if (root == null) return "No content view";
        DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
        int width = root.getWidth() > 0 ? root.getWidth() : metrics.widthPixels;
        int height = root.getHeight() > 0 ? root.getHeight() : metrics.heightPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
        EditText input = (EditText) find(root, EditText.class, null);
        ImageButton send = (ImageButton) find(root, ImageButton.class, "Send message");
        if (input == null || send == null) return "Composer field or send button missing";
        if (input.getHeight() <= 0 || input.getHeight() != send.getHeight()) return "Composer/button height " + input.getHeight() + " vs " + send.getHeight();
        int gap = Math.abs(centerY(input, root) - centerY(send, root));
        if (gap > 1) return "Composer centers differ by " + gap + "px";
        int type = input.getInputType(), options = input.getImeOptions(), action = options & EditorInfo.IME_MASK_ACTION;
        boolean newline = (type & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0 && ((options & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
                || action == EditorInfo.IME_ACTION_NONE || action == EditorInfo.IME_ACTION_UNSPECIFIED);
        if (input.getMaxLines() == 1 || !newline) return "Enter sends instead of inserting a newline";
        ProgressBar bar = (ProgressBar) find(root, ProgressBar.class, null);
        if (bar == null || bar.getMax() != LocalModel.CONTEXT) return "Wrong context capacity";
        ImageButton mic = (ImageButton) find(root, ImageButton.class, "Dictate offline");
        if (mic == null || mic.getHeight() != send.getHeight()) return "Mic missing or wrong size";
        if (inkProblem(mic) != null) return "Mic icon " + inkProblem(mic);
        String statusError = pendingCheck(activity);
        if (statusError != null) return statusError;
        if (input.length() == 0) {
            View plus = find(root, TextView.class, "Attach file");
            if (plus == null || !plus.hasOnClickListeners() || plus.getParent() != input.getParent()
                    || plus.getRight() != input.getRight() || plus.getBottom() != input.getBottom()
                    || plus.getWidth() > input.getPaddingRight()) return "Attachment button misplaced";
            input.setText("First\nSecond\nThird");
            root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, width, height);
            if (plus.getTop() <= 0 || plus.getBottom() != input.getBottom()
                    || plus.getRight() != input.getRight()) return "Plus moved on multiline input";
            Intent picker = MainActivity.filePicker();
            if (!picker.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY, false) ||
                    !Intent.ACTION_OPEN_DOCUMENT.equals(picker.getAction()) ||
                    !"*/*".equals(picker.getType())) return "Wrong document picker";
            activity.stage(Attachment.restore(new org.json.JSONObject()));
            if (!activity.chatOnlyDraft()) return "Attachment enabled actions";
            View remove = find(root, TextView.class, "Remove attachment");
            if (remove == null || !remove.performClick() || activity.chatOnlyDraft()
                    || !"First\nSecond\nThird".contentEquals(input.getText()))
                return "Attachment removal changed draft";
            input.setText("");
            String error = recordingCheck(activity, root, input, mic, send);
            if (error != null) return error;
        }
        Drawable icon = activity.getApplicationInfo().loadIcon(activity.getPackageManager());
        if (!(icon instanceof android.graphics.drawable.AdaptiveIconDrawable)) return "Missing adaptive icon";
        if (android.os.Build.VERSION.SDK_INT >= 33
                && ((android.graphics.drawable.AdaptiveIconDrawable) icon).getMonochrome() == null)
            return "Missing themed icon";
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            android.util.TypedValue splash = new android.util.TypedValue();
            if (!activity.getTheme().resolveAttribute(android.R.attr.windowSplashScreenAnimatedIcon, splash, true)
                    || splash.resourceId != R.mipmap.thinking) return "Wrong launch icon";
        }
        String problem = inkProblem(send);
        if (problem != null) return "Send icon " + problem;
        try {
            activity.setReplying(true);
            if (TextUtils.equals("Send message", send.getContentDescription())) return "Reply state did not change the button";
            if ((problem = inkProblem(send)) != null) return "Stop icon " + problem;
        } finally { activity.setReplying(false); }
        return TextUtils.equals("Send message", send.getContentDescription()) ? null : "Send state did not return";
    }
    // Exercise actual UI callbacks with a pretend worker, never audio or a real chat turn.
    private static String pendingCheck(MainActivity activity) {
        try {
            java.lang.reflect.Field row = field("pendingRow"), worker = field("worker");
            java.lang.reflect.Field partial = field("partial"), voice = field("voiceBusy");
            java.lang.reflect.Field prompt = field("promptTokens"), reply = field("replyTokens"), rate = field("tokenRate");
            java.lang.reflect.Method busy = method("setBusy", String.class);
            java.lang.reflect.Method preview = method("preview", byte[].class, int.class, int.class, double.class);
            java.lang.reflect.Method transcript = method("previewTranscript", byte[].class);
            View root = activity.findViewById(android.R.id.content);
            java.lang.reflect.Field vision = field("visionStats");
            boolean oldVision = vision.getBoolean(activity);
            int p = prompt.getInt(activity), n = reply.getInt(activity);
            double speed = rate.getDouble(activity);
            if (worker.get(activity) != null) return "Unexpected active worker";
            try {
                worker.set(activity, Thread.currentThread());
                partial.set(activity, "");
                method("beginModel", boolean.class).invoke(activity, true);
                busy.invoke(activity, "Reading image…");
                TextView title = (TextView) field("modelTitle").get(activity);
                ProgressBar meter = (ProgressBar) field("contextBar").get(activity);
                if (!title.getText().toString().contains("LFM3-VL") || meter.getMax() != 4096)
                    return "Vision header or context incorrect";
                method("switchToText").invoke(activity);
                TextView status = (TextView) ((LinearLayout) row.get(activity)).getChildAt(0);
                if (title.getText().toString().contains("LFM3-VL") || meter.getMax() != 8192
                        || !status.getText().toString().contains("LFM3") || alpha(status) != 128)
                    return "Incorrect vision handoff status";
                busy.invoke(activity, new Object[]{null});
                for (boolean speech : new boolean[]{false, true}) {
                    String label = speech ? "Transcribing offline…" : "Thinking…";
                    voice.setBoolean(activity, speech);
                    partial.set(activity, speech ? null : "");
                    busy.invoke(activity, label);
                    LinearLayout line = (LinearLayout) row.get(activity);
                    TextView bubble = (TextView) line.getChildAt(0);
                    String call = "<tool_call><function=browser>hidden";
                    if (speech) transcript.invoke(activity, bytes("  "));
                    else preview.invoke(activity, bytes(call), 2, 1, 4.5);
                    layout(root);
                    if (!label.contentEquals(bubble.getText()) || alpha(bubble) != 128
                            || Color.alpha(bubble.getCurrentTextColor()) != 255
                            || Math.abs(centerX(bubble, root) - centerX(root, root)) > 2)
                        return "Missing centered translucent status";
                    if (speech) transcript.invoke(activity, bytes("Raw words"));
                    else preview.invoke(activity, bytes(call + "</function></tool_call>Raw words"), 2, 2, 4.5);
                    layout(root);
                    if (!"Raw words".contentEquals(bubble.getText()) || alpha(bubble) != 255
                            || bubble.getLeft() != line.getPaddingLeft()) return "Wrong preview text or style";
                    if (!speech && (!"Raw words".equals(partial.get(activity)) || prompt.getInt(activity) != 2
                            || reply.getInt(activity) != 2 || rate.getDouble(activity) != 4.5))
                        return "Wrong stopped preview or counters";
                    busy.invoke(activity, new Object[]{null});
                    if (row.get(activity) != null) return "Status row survived completion";
                }
            } finally {
                worker.set(activity, null);
                vision.setBoolean(activity, oldVision);
                prompt.setInt(activity, p);
                reply.setInt(activity, n);
                rate.setDouble(activity, speed);
                busy.invoke(activity, new Object[]{null});
            }
            return null;
        } catch (ReflectiveOperationException failed) {
            return "Status test: " + failed;
        }
    }

    private static java.lang.reflect.Field field(String name) throws NoSuchFieldException {
        java.lang.reflect.Field field = MainActivity.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static java.lang.reflect.Method method(String name, Class<?>... types) throws NoSuchMethodException {
        java.lang.reflect.Method method = MainActivity.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method;
    }

    private static byte[] bytes(String text) {
        return text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    private static void layout(View root) {
        DisplayMetrics metrics = root.getResources().getDisplayMetrics();
        int width = root.getWidth() > 0 ? root.getWidth() : metrics.widthPixels;
        int height = root.getHeight() > 0 ? root.getHeight() : metrics.heightPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
    }

    private static int centerX(View view, View root) {
        int left = 0;
        for (View child = view; child != null && child != root; child = (View) child.getParent()) left += child.getLeft();
        return left + view.getWidth() / 2;
    }

    private static int alpha(TextView view) {
        Drawable background = view.getBackground();
        if (!(background instanceof GradientDrawable)) return -1;
        return ((GradientDrawable) background).getColor().getDefaultColor() >>> 24;
    }

    private static String recordingCheck(MainActivity a, View root, EditText input,
                                         ImageButton mic, ImageButton stop) {
        VoiceWave wave = (VoiceWave) find(root, VoiceWave.class, null);
        if (wave == null || wave.getVisibility() != View.GONE) return "Wave visible before recording";
        Voice first = new Voice();
        input.setText("Untouched");
        a.showRecording(first);
        if (wave.getVisibility() != View.VISIBLE || input.getVisibility() != View.GONE)
            return "Recording must replace the editor";
        int w = input.getWidth(), h = mic.getHeight();
        wave.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        wave.layout(0, 0, w, h);
        short[] pcm = new short[800];
        a.meter(first, Voice.level(pcm, 0, 800), 50);
        float quiet = mic.getScaleX();
        Bitmap before = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        wave.draw(new Canvas(before));
        java.util.Arrays.fill(pcm, (short) 12000);
        a.meter(first, Voice.level(pcm, 0, 800), 100);
        Bitmap after = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        wave.draw(new Canvas(after));
        if (quiet != 1f || mic.getScaleX() <= quiet || before.sameAs(after)) return "No audio reaction";
        before.recycle();
        after.recycle();
        java.util.List<String> sent = new java.util.ArrayList<>();
        if (!mic.performClick()) return "No finish action";
        first.finish(true); // The first tap wins.
        a.completeVoice(first, "Open Signal", sent::add);
        if (!sent.equals(java.util.Collections.singletonList("Open Signal"))
                || !"Untouched".contentEquals(input.getText()) || a.chatOnlyDraft()
                || wave.getVisibility() != View.GONE || mic.getScaleX() != 1f)
            return "Voice send changed typed draft or failed";
        Voice second = new Voice();
        a.showRecording(second);
        if (!stop.performClick()) return "No stop action";
        second.finish(false);
        a.completeVoice(second, "Open Signal", sent::add);
        if (sent.size() != 1 || !a.chatOnlyDraft() || !"Untouched Open Signal".contentEquals(input.getText()))
            return "Stop failed to create a chat-only draft";
        input.append("!");
        if (!a.chatOnlyDraft()) return "Editing enabled voice commands";
        input.setText("");
        if (a.chatOnlyDraft()) return "Clearing did not restore typed mode";
        Voice longTake = new Voice();
        longTake.tooLong = true;
        a.showRecording(longTake);
        a.completeVoice(longTake, "Long transcript", sent::add);
        if (!a.chatOnlyDraft() || sent.size() != 1 || !"Long transcript".contentEquals(input.getText()))
            return "Oversized transcript lost instead of drafted";
        input.setText("");
        input.setError(null);
        a.showRecording(new Voice());
        View discard = find(root, TextView.class, "Discard recording");
        if (discard == null || !discard.performClick() || wave.getVisibility() != View.GONE
                || input.getVisibility() != View.VISIBLE || sent.size() != 1) return "Discard failed";
        return null;
    }

    private static View find(View view, Class<?> type, String description) {
        if (type.isInstance(view) && (description == null || TextUtils.equals(description, view.getContentDescription()))) return view;
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
            View found = find(((ViewGroup) view).getChildAt(i), type, description);
            if (found != null) return found;
        }
        return null;
    }
    private static int centerY(View view, View root) {
        int top = 0;
        for (View child = view; child != null && child != root; child = (View) child.getParent()) top += child.getTop();
        return top + view.getHeight() / 2;
    }
    private static String inkProblem(ImageButton button) {
        int width = button.getWidth(), height = button.getHeight();
        if (width <= 0 || height <= 0) return "has no size";
        DisplayMetrics metrics = button.getResources().getDisplayMetrics();
        Bitmap plain = Bitmap.createBitmap(metrics, width, height, Bitmap.Config.ARGB_8888), drawn = Bitmap.createBitmap(metrics, width, height, Bitmap.Config.ARGB_8888);
        Drawable icon = button.getDrawable();
        button.setImageDrawable(null); // draw the button without its icon
        try { button.draw(new Canvas(plain)); } finally { button.setImageDrawable(icon); }
        button.draw(new Canvas(drawn));
        int minX = width, minY = height, maxX = -1, maxY = -1;
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            int a = plain.getPixel(x, y), b = drawn.getPixel(x, y);
            if (Math.abs(Color.alpha(a) - Color.alpha(b)) > 8 || Math.abs(Color.red(a) - Color.red(b)) > 8
                    || Math.abs(Color.green(a) - Color.green(b)) > 8 || Math.abs(Color.blue(a) - Color.blue(b)) > 8) {
                minX = Math.min(minX, x); minY = Math.min(minY, y); maxX = Math.max(maxX, x); maxY = Math.max(maxY, y);
            }
        }
        plain.recycle(); drawn.recycle();
        if (maxX < 0) return "has no visible ink";
        float limit = 1f;
        boolean off = Math.abs((minX + maxX + 1) / 2f - width / 2f) > limit || Math.abs((minY + maxY + 1) / 2f - height / 2f) > limit;
        return off ? "ink is off-center" : null;
    }
}
