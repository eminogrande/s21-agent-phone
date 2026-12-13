package de.emin.agentphone;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.SystemClock;
import android.widget.EditText;
import android.widget.ImageButton;
import java.lang.reflect.Field;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;

/** Real composer and model calls, but only a synthetic receipt and disposable history. */
public final class PhotoChatTest extends Instrumentation {
    private final String store = "photo-check-" + UUID.randomUUID();
    private SharedPreferences chat;
    private MainActivity activity;
    private Throwable failure;
    private boolean description;

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        description = args != null && "description".equals(args.getString("mode"));
        start();
    }

    // Substitute only the preference store, before the activity can load the owner's chat.
    @Override public Activity newActivity(ClassLoader loader, String name, Intent intent)
            throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        if (!MainActivity.class.getName().equals(name)) return super.newActivity(loader, name, intent);
        return new MainActivity() {
            @Override public SharedPreferences getSharedPreferences(String name, int mode) {
                return super.getSharedPreferences(store, MODE_PRIVATE);
            }
        };
    }

    private Object field(String name) throws Exception {
        Field f = MainActivity.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(activity);
    }

    private String turn(String input, Attachment file, Bundle result, String label) throws Exception {
        int before = new JSONArray(chat.getString("messages", "[]")).length();
        long start = SystemClock.elapsedRealtime();
        runOnMainSync(() -> {
            try {
                if (field("prefs") != chat || (boolean) field("pending"))
                    throw new AssertionError("Not isolated or busy");
                if (file != null) activity.stage(file);
                ((EditText) field("input")).setText(input);
                ((ImageButton) field("sendView")).performClick();
                if (field("attachment") != null || ((EditText) field("input")).length() != 0)
                    throw new AssertionError("Send failed");
            } catch (Throwable problem) { failure = problem; }
        });
        if (failure != null) throw new AssertionError(failure);
        while (SystemClock.elapsedRealtime() - start < 120000) {
            JSONArray rows = new JSONArray(chat.getString("messages", "[]"));
            if (rows.length() == before + 2) {
                JSONObject user = rows.getJSONObject(before), answer = rows.getJSONObject(before + 1);
                if (!user.getBoolean("u") || !input.equals(user.getString("t")) || answer.getBoolean("u"))
                    throw new AssertionError("Wrong turn order");
                String text = answer.getString("t").trim();
                result.putLong(label + "_ms", SystemClock.elapsedRealtime() - start);
                result.putString(label, text.substring(0, Math.min(description ? 800 : 160, text.length())));
                return text;
            }
            SystemClock.sleep(100);
        }
        throw new AssertionError("Timed out: " + label);
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        boolean passed = false;
        try {
            chat = getTargetContext().getSharedPreferences(store, Activity.MODE_PRIVATE);
            if (!chat.getAll().isEmpty()) throw new AssertionError("Not a fresh chat");
            Attachment receipt = AttachmentTest.receipt(getTargetContext(), getContext().getAssets());
            activity = (MainActivity) startActivitySync(new Intent(Intent.ACTION_MAIN)
                    .setClassName(getTargetContext(), MainActivity.class.getName())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            String photo = turn(description ? "" : "Read the receipt. Give only the total including currency, "
                    + "the code exactly, and the color of the circle, separated by semicolons.", receipt, result, "photo");
            if (!photo.contains("K7M-4082") || !photo.matches("(?is).*\\bred\\b.*") || !photo.contains("6,40"))
                throw new AssertionError("Wrong source reading");
            if (description && (!photo.matches("(?is).*\\bblue (square|rectangle)\\b.*")
                    || !photo.matches("(?is).*\\bred circle\\b.*")))
                throw new AssertionError("Missing visual details");
            String code = turn("What does the code in the picture say?", null, result, "code");
            String color = turn("What color was the circle in the photo?", null, result, "color");
            if (!code.contains("K7M-4082") || code.contains("red") || code.contains("6,40")
                    || !color.matches("(?is).*\\bred\\b.*") || color.contains("6,40"))
                throw new AssertionError("Photo context lost");
            String total = turn("Wie hoch war der Gesamtbetrag?", null, result, "total");
            if (!total.replace(',', '.').contains("6.40")) throw new AssertionError("Third reply lost total");
            String expired = turn("What does the code in the picture say?", null, result, "expired");
            if (!expired.contains("Attach") || expired.contains("K7M-4082"))
                throw new AssertionError("Photo context did not expire");
            passed = true;
        } catch (Throwable problem) {
            result.putString("error", problem.toString());
        } finally {
            if (activity != null) runOnMainSync(() -> activity.finish());
            getTargetContext().deleteSharedPreferences(store);
        }
        result.putBoolean("passed", passed);
        finish(passed ? Activity.RESULT_OK : Activity.RESULT_CANCELED, result);
    }
}
