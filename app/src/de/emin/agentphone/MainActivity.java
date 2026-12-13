package de.emin.agentphone;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.graphics.drawable.shapes.PathShape;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.net.Uri;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Single-screen local agent chat. No network, no services, no automatic actions. */
public class MainActivity extends Activity {
    private static final int BG = 0xFF0E1116, SURFACE = 0xFF191F27, FIELD = 0xFF222A34,
            TEXT = 0xFFE8EEF7, MUTED = 0xFF93A0B4, ACCENT = 0xFF7BE0C3, ON_ACCENT = 0xFF062A24;
    private static final int MAX_MESSAGES = 30;
    private static final String PREFS = "agent_chat", KEY = "messages";

    private final List<Msg> messages = new ArrayList<>();
    private SharedPreferences prefs;
    private Thread worker;
    private TextView addModel;
    private LinearLayout messageBox;
    private ScrollView scroller;
    private TextView emptyView, clearView, modelTitle, usage, speed;
    private ImageButton sendView;
    private ProgressBar contextBar;
    private int promptTokens, replyTokens;
    private double tokenRate;
    private EditText input;
    private LinearLayout pendingRow;
    private String partial;
    private int generation;
    private boolean pending, clearArmed;

    private final Runnable disarmClear = () -> {
        clearArmed = false;
        if (clearView != null) {
            clearView.setText("Clear");
            clearView.setContentDescription("Clear chat");
        }
    };

    private static final class Msg {
        final boolean user;
        final String text;

        Msg(boolean user, String text) {
            this.user = user;
            this.text = text;
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        setContentView(buildUi());
        applyWindow();
        load();
        promptTokens = prefs.getInt("promptTokens", 0);
        replyTokens = prefs.getInt("replyTokens", 0);
        tokenRate = prefs.getFloat("tokenRate", 0);
        updateStats();
        renderHistory();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // A locked screen can interrupt the first import. Retry when chat is visible.
        if (!pending && !LocalModel.weights(getFilesDir()).isFile()) {
            File dir = getExternalFilesDir(null);
            if (dir != null) {
                File staged = new File(dir, "lfm3-import.part");
                if (staged.isFile()) importModel(null, staged);
            }
        }
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(18), dp(10), dp(6), dp(6));
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        modelTitle = makeText("", 19, TEXT);
        modelTitle.setTypeface(Typeface.DEFAULT_BOLD);
        titles.addView(modelTitle);
        usage = makeText("", 12, MUTED);
        titles.addView(usage);
        titles.setMinimumHeight(dp(48));
        titles.setGravity(Gravity.CENTER_VERTICAL);
        titles.setFocusable(true);
        titles.setOnClickListener(v -> showModel());
        header.addView(titles, new LinearLayout.LayoutParams(0, -2, 1f));
        speed = makeText("", 13, ACCENT);
        speed.setPadding(dp(4), 0, dp(6), 0);
        header.addView(speed);
        clearView = action("Clear", "Clear chat");
        clearView.setOnClickListener(v -> onClearTapped());
        header.addView(clearView);
        root.addView(header);
        contextBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        contextBar.setMax(LocalModel.CONTEXT);
        contextBar.setProgressTintList(ColorStateList.valueOf(ACCENT));
        contextBar.setProgressBackgroundTintList(ColorStateList.valueOf(FIELD));
        root.addView(contextBar, new LinearLayout.LayoutParams(-1, dp(4)));

        FrameLayout body = new FrameLayout(this);
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
        scroller = new ScrollView(this) {
            private final int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
            private float downX, downY;
            private boolean tracking;

            // Observe the whole gesture, including drags that start over selectable text.
            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    tracking = true;
                    downX = event.getX();
                    downY = event.getY();
                } else if (tracking && event.getActionMasked() == MotionEvent.ACTION_MOVE) {
                    float dy = Math.abs(event.getY() - downY);
                    if (dy > slop && dy > Math.abs(event.getX() - downX)) {
                        tracking = false;
                        getContext().getSystemService(InputMethodManager.class)
                                .hideSoftInputFromWindow(getWindowToken(), 0);
                    }
                }
                return super.dispatchTouchEvent(event);
            }
        };
        scroller.setFillViewport(true);
        scroller.setClipToPadding(false);
        scroller.setPadding(0, dp(4), 0, dp(8));
        messageBox = new LinearLayout(this);
        messageBox.setOrientation(LinearLayout.VERTICAL);
        scroller.addView(messageBox, new FrameLayout.LayoutParams(-1, -2));
        body.addView(scroller, new FrameLayout.LayoutParams(-1, -1));
        emptyView = makeText("Ask a question, or type “Open Signal” or “Open WhatsApp”.", 15, MUTED);
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setLineSpacing(dp(4), 1f);
        emptyView.setPadding(dp(32), dp(24), dp(32), dp(24));
        body.addView(emptyView, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));

        addModel = action("Add model", "Choose the LFM3 model file");
        addModel.setVisibility(LocalModel.weights(getFilesDir()).isFile() ? View.GONE : View.VISIBLE);
        addModel.setOnClickListener(v -> {
            if (pending) return;
            try {
                startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1);
            } catch (android.content.ActivityNotFoundException unavailable) {
                Toast.makeText(this, "Android's file picker is unavailable.", Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(addModel, new LinearLayout.LayoutParams(-2, -2));

        LinearLayout compose = new LinearLayout(this);
        compose.setOrientation(LinearLayout.HORIZONTAL);
        compose.setGravity(Gravity.BOTTOM);
        compose.setBaselineAligned(false);
        compose.setPadding(dp(12), dp(6), dp(12), dp(12));
        input = new EditText(this);
        input.setHint("Message");
        input.setHintTextColor(MUTED);
        input.setTextColor(TEXT);
        input.setTextSize(16);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setImeOptions(EditorInfo.IME_ACTION_NONE | EditorInfo.IME_FLAG_NO_ENTER_ACTION
                | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setIncludeFontPadding(false);
        input.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        int size = Math.max(dp(48), input.getLineHeight() + dp(20));
        input.setBackground(round(FIELD, 24));
        input.setPadding(dp(18), dp(10), dp(18), dp(10));
        input.setMinHeight(size);
        input.setMaxLines(4);
        compose.addView(input, new LinearLayout.LayoutParams(0, -2, 1f));
        sendView = new ImageButton(this);
        sendView.setBackground(ripple(ACCENT, 48));
        int inset = (size - dp(24)) / 2;
        sendView.setPadding(inset, inset, inset, inset);
        setReplying(false);
        sendView.setOnClickListener(v -> {
            if (partial != null) stopReply();
            else sendInput();
        });
        LinearLayout.LayoutParams sendParams = new LinearLayout.LayoutParams(size, size);
        sendParams.setMarginStart(dp(8));
        compose.addView(sendView, sendParams);
        root.addView(compose);
        return root;
    }

    void setReplying(boolean replying) {
        Path icon = new Path();
        if (replying) {
            icon.addRoundRect(4, 4, 20, 20, 2, 2, Path.Direction.CW);
        } else {
            icon.moveTo(1, 2);
            icon.lineTo(23, 12);
            icon.lineTo(1, 22);
            icon.lineTo(1, 14);
            icon.lineTo(14, 12);
            icon.lineTo(1, 10);
            icon.close();
        }
        ShapeDrawable drawable = new ShapeDrawable(new PathShape(icon, 24, 24));
        drawable.setIntrinsicWidth(dp(24));
        drawable.setIntrinsicHeight(dp(24));
        drawable.getPaint().setColor(ON_ACCENT);
        sendView.setImageDrawable(drawable);
        sendView.setContentDescription(replying ? "Stop reply" : "Send message");
    }

    private void applyWindow() {
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(BG));
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if (Build.VERSION.SDK_INT >= 30) {
            window.setStatusBarColor(Color.TRANSPARENT);
            window.setNavigationBarColor(Color.TRANSPARENT);
            window.setDecorFitsSystemWindows(false);
            if (window.getInsetsController() != null) {
                window.getInsetsController().setSystemBarsAppearance(0, 8 | 16);
            }
            View content = findViewById(android.R.id.content);
            content.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                int bottom = Math.max(bars.bottom, insets.getInsets(WindowInsets.Type.ime()).bottom);
                if (v.getPaddingLeft() != bars.left || v.getPaddingTop() != bars.top
                        || v.getPaddingRight() != bars.right || v.getPaddingBottom() != bottom) {
                    boolean follow = bottom > v.getPaddingBottom() && !scroller.canScrollVertically(1);
                    v.setPadding(bars.left, bars.top, bars.right, bottom);
                    if (follow) scrollDown();
                }
                return insets;
            });
        } else {
            window.setStatusBarColor(BG);
            window.setNavigationBarColor(BG);
            window.setNavigationBarDividerColor(BG);
            window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private void load() {
        try {
            JSONArray array = new JSONArray(prefs.getString(KEY, "[]"));
            for (int i = Math.max(0, array.length() - MAX_MESSAGES); i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                messages.add(new Msg(item.optBoolean("u"), item.optString("t")));
            }
        } catch (Exception ignored) {
            // A damaged store simply starts an empty, private chat.
        }
    }

    private void save() {
        JSONArray array = new JSONArray();
        for (Msg message : messages) {
            JSONObject item = new JSONObject();
            try {
                item.put("u", message.user);
                item.put("t", message.text);
            } catch (Exception ignored) {
                continue;
            }
            array.put(item);
        }
        prefs.edit().putString(KEY, array.toString())
                .putInt("promptTokens", promptTokens).putInt("replyTokens", replyTokens)
                .putFloat("tokenRate", (float) tokenRate).apply();
    }

    private void renderHistory() {
        messageBox.removeAllViews();
        for (Msg message : messages) {
            messageBox.addView(row(message.text, message.user));
        }
        updateEmpty();
        scrollDown();
    }

    private void sendInput() {
        if (pending) return;
        String text = input.getText().toString();
        if (text.trim().isEmpty()) return;
        if (text.length() > 32768 || text.getBytes(StandardCharsets.UTF_8).length > 32768) {
            input.setError("Too long for one message. Send it in parts.");
            return;
        }
        input.setText("");
        submit(text);
    }

    private void submit(String raw) {
        if (pending) return;
        String text = raw.trim();
        if (text.isEmpty()) return;
        Msg message = new Msg(true, text);
        messages.add(message);
        append(message);
        trim();
        save();

        String previousUser = "", previousAssistant = "";
        for (int i = messages.size() - 2; i >= 0; i--) {
            Msg older = messages.get(i);
            if (!older.user) {
                previousAssistant = older.text;
                if (i > 0 && messages.get(i - 1).user) previousUser = messages.get(i - 1).text;
                break;
            }
        }
        String[] target = Agent.launchTarget(text);
        if (target != null) {
            // Only explicit user input reaches another app. Never execute model output.
            openApp(target[0], target[1]);
            return;
        }
        if (text.matches("(?i)install f-?droid[.!?]?")) {
            // Only explicit user input reaches the browser. Never execute model output.
            openFDroidSite();
            return;
        }
        request(text, previousUser, previousAssistant);
    }

    private void openApp(String label, String packageName) {
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage(packageName);
            if (launch == null) {
                finishReply(generation, label + " isn't available on this phone.");
                return;
            }
            startActivity(launch);
            finishReply(generation, "Opened " + label + ".");
        } catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
            finishReply(generation, "Android couldn't open " + label + ".");
        }
    }

    private void openFDroidSite() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org/")));
            finishReply(generation, "Opened the official F-Droid site. Download and confirm in Android.");
        } catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
            finishReply(generation, "No browser found. Visit https://f-droid.org/ to download F-Droid.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != 1 || result != RESULT_OK || data == null || data.getData() == null || pending) return;
        Uri uri = data.getData();
        if (!"content".equals(uri.getScheme())) return;
        importModel(uri, null);
    }

    private void importModel(Uri uri, File staged) {
        startWork("Verifying model…", () -> {
            try (InputStream in = staged == null ? getContentResolver().openInputStream(uri)
                    : new FileInputStream(staged)) {
                if (in == null) throw new java.io.IOException();
                LocalModel.install(getFilesDir(), in);
                // Only the verified staging copy belongs to us. Never delete a picked document.
                if (staged != null) staged.delete();
                return "Ready to chat offline.";
            } catch (Exception wrongFile) {
                return "Import failed. Choose AtomicChat LFM3-1.7B Uncensored AD-Q4_K_M with 1.2 GB free.";
            }
        });
    }

    private void request(String text, String previousUser, String previousAssistant) {
        partial = "";
        startWork("Thinking…", () ->
                Agent.reply(getApplicationContext(), previousUser, previousAssistant, text, this::preview));
    }

    private void preview(byte[] snapshot, int prompt, int generated, double rate) {
        Thread source = Thread.currentThread();
        String text = snapshot == null ? null : new String(snapshot, StandardCharsets.UTF_8);
        runOnUiThread(() -> {
            if (worker != source || partial == null || pendingRow == null) return;
            promptTokens = prompt;
            replyTokens = generated;
            tokenRate = rate;
            updateStats();
            if (text == null) return;
            boolean follow = !scroller.canScrollVertically(1);
            partial = text;
            TextView bubble = (TextView) pendingRow.getChildAt(0);
            bubble.setText(text);
            if (follow) scrollDown();
        });
    }

    private void stopReply() {
        String kept = partial.trim();
        cancelWork();
        finishReply(generation, kept.isEmpty() ? "Reply stopped." : kept + "\n\n[Stopped]");
    }

    private void startWork(String label, java.util.concurrent.Callable<String> task) {
        pending = true;
        setBusy(label);
        final int id = ++generation;
        worker = new Thread(() -> {
            String answer;
            try {
                answer = task.call();
                if (answer != null) answer = answer.trim();
            } catch (IllegalArgumentException tooLong) {
                answer = "That message exceeds the model’s context. Please send it in smaller parts.";
            } catch (Exception | LinkageError failed) {
                answer = null;
            }
            String result = answer;
            runOnUiThread(() -> {
                if (id != generation || isDestroyed() || isFinishing()) return;
                worker = null;
                if (LocalModel.weights(getFilesDir()).isFile()) addModel.setVisibility(View.GONE);
                finishReply(id, result);
            });
        }, "local-chat");
        worker.start();
    }

    private void finishReply(int requestGeneration, String answer) {
        if (requestGeneration != generation || isFinishing() || isDestroyed()) return;
        boolean follow = !scroller.canScrollVertically(1);
        if (answer == null || answer.isEmpty()) {
            answer = partial != null && !partial.isEmpty() ? partial + "\n\n[Interrupted]"
                    : "No local answer. Try a shorter message.";
        }
        setBusy(null);
        pending = false;
        Msg message = new Msg(false, answer);
        messages.add(message);
        trim();
        save();
        append(message);
        if (follow) scrollDown();
    }

    private void setBusy(String label) {
        boolean busy = label != null;
        if (!busy) partial = null;
        boolean replying = partial != null;
        sendView.setKeepScreenOn(replying);
        setReplying(replying);
        if (!busy) updateStats();
        sendView.setEnabled(!busy || replying);
        sendView.setAlpha(sendView.isEnabled() ? 1f : 0.4f);
        if (busy) {
            pendingRow = row(label, false);
            messageBox.addView(pendingRow);
            updateEmpty();
            scrollDown();
        } else if (pendingRow != null) {
            messageBox.removeView(pendingRow);
            pendingRow = null;
        }
    }

    private void trim() {
        while (messages.size() > MAX_MESSAGES) messages.remove(0);
    }

    private void append(Msg message) {
        messageBox.addView(row(message.text, message.user));
        while (messageBox.getChildCount() > MAX_MESSAGES) messageBox.removeViewAt(0);
        updateEmpty();
        if (message.user) scrollDown();
    }

    private LinearLayout row(String text, boolean user) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(user ? Gravity.END : Gravity.START);
        row.setPadding(dp(16), dp(4), dp(16), dp(4));
        TextView bubble = makeText(user ? text : Markdown.render(text), 16, user ? ON_ACCENT : TEXT);
        bubble.setTextIsSelectable(true);
        bubble.setLineSpacing(dp(2), 1f);
        bubble.setPadding(dp(16), dp(11), dp(16), dp(11));
        bubble.setBackground(round(user ? ACCENT : SURFACE, 20));
        bubble.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.84f));
        row.addView(bubble);
        return row;
    }

    private void updateEmpty() {
        emptyView.setVisibility(messages.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void scrollDown() {
        scroller.post(() -> scroller.scrollTo(0, messageBox.getHeight()));
    }

    private TextView action(String label, String description) {
        TextView view = makeText(label, 13, MUTED);
        view.setGravity(Gravity.CENTER);
        view.setMinHeight(dp(48));
        view.setPadding(dp(12), 0, dp(12), 0);
        view.setContentDescription(description);
        view.setClickable(true);
        view.setFocusable(true);
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22FFFFFF), null, null));
        return view;
    }

    private TextView makeText(CharSequence value, int sizeSp, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        return view;
    }

    private Drawable round(int color, int radiusDp) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radiusDp));
        return shape;
    }

    private Drawable ripple(int color, int radiusDp) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), round(color, radiusDp), round(Color.WHITE, radiusDp));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void onClearTapped() {
        if (!clearArmed) {
            clearArmed = true;
            clearView.setText("Sure?");
            clearView.setContentDescription("Confirm clear chat");
            clearView.postDelayed(disarmClear, 3000);
            return;
        }
        clearView.removeCallbacks(disarmClear);
        clearArmed = false;
        clearView.setText("Clear");
        clearView.setContentDescription("Clear chat");
        clearChat();
    }

    private void cancelWork() {
        generation++;
        if (worker != null) worker.interrupt();
        worker = null;
        pending = false;
        setBusy(null);
    }

    private void clearChat() {
        cancelWork();
        messages.clear();
        promptTokens = replyTokens = 0;
        tokenRate = 0;
        updateStats();
        messageBox.removeAllViews();
        updateEmpty();
        save();
        Toast.makeText(this, "Chat cleared", Toast.LENGTH_SHORT).show();
    }

    private void updateStats() {
        boolean installed = addModel.getVisibility() == View.GONE;
        String name = installed ? "LFM3 1.7B" : "No model";
        modelTitle.setText(name + " ▾");
        int used = promptTokens + replyTokens;
        usage.setText(used == 0 && !messages.isEmpty() ? "Context — / 8,192" :
                String.format(Locale.US, "Context %,d / %,d · %.0f%%",
                        used, LocalModel.CONTEXT, 100.0 * used / LocalModel.CONTEXT));
        contextBar.setProgress(used);
        speed.setText(tokenRate > 0 ? String.format(Locale.US, "%.1f tok/s", tokenRate) : "— tok/s");
    }

    private void showModel() {
        File model = LocalModel.weights(getFilesDir());
        boolean ready = model.isFile();
        String[] saved = new String[messages.size()];
        for (int i = 0; i < saved.length; i++) saved[i] = messages.get(i).text;
        String details = (ready ? "Offline · 1.13 GB · Only supported model" : "Tap Add model to import LFM3.")
                + "\n\n" + usage.getText() + "\n"
                + String.format(Locale.US, "%,d prompt + %,d reply tokens\n", promptTokens, replyTokens)
                + speed.getText() + " · generation only"
                + "\n\nOnly the last exchange is reused when it fits. You don’t need to clear older messages to free context.";
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(ready ? "LFM3 1.7B Uncensored" : "No model installed")
                .setMessage(details + (ready ? "\n\nCounting saved chat…" : ""))
                .setNeutralButton("Home app settings", (d, which) -> openHomeSettings())
                .setPositiveButton("Close", null).show();
        if (!ready) return;
        new Thread(() -> {
            int tokens;
            try {
                tokens = LocalModel.chatTokens(model, saved);
            } catch (RuntimeException | LinkageError failure) {
                tokens = -1;
            }
            String total = tokens < 0 ? "Token count unavailable" :
                    String.format(Locale.US, "Saved chat: %,d tokens · %d messages", tokens, saved.length);
            runOnUiThread(() -> {
                if (dialog.isShowing() && !isDestroyed()) dialog.setMessage(details + "\n\n" + total);
            });
        }, "chat-token-count").start();
    }

    private void openHomeSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (Exception first) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (Exception ignored) {
                Toast.makeText(this, "Home settings are unavailable", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onStop() {
        if (partial != null) stopReply();
        else cancelWork();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (clearView != null) clearView.removeCallbacks(disarmClear);
        super.onDestroy();
    }
}
