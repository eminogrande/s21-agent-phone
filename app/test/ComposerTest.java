package de.emin.agentphone;

import android.app.*;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.Drawable;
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
        result.putString("message", passed ? "Composer layout, Enter, icons and mic touch checks passed" : error);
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
        if (input.length() == 0) {
            activity.offerTranscript("Open Signal");
            if (!activity.chatOnlyDraft() || !input.getText().toString().equals("Open Signal"))
                return "Transcript not held for review";
            input.append("!");
            if (!activity.chatOnlyDraft()) return "Editing enabled voice commands";
            input.setText("");
            if (activity.chatOnlyDraft()) return "Clearing did not restore typed mode";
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
