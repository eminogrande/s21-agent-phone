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
    private ImageButton sendView, micView;
    private Voice recording;
    private VoiceWave wave;
    private TextView discard;
    private boolean voiceDraft, voiceBusy;
    private static final int MIC_PERMISSION = 4, NOTIFY_PERMISSION = 5;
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
        voiceDraft = state != null && state.getBoolean("voiceDraft");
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
        if (!pending && !LocalModel.voiceReady(getFilesDir())) {
            File dir = getExternalFilesDir(null);
            if (dir != null && (new File(dir, "voice-import.part").isFile()
                    || new File(dir, "projector-import.part").isFile())) {
                importVoice(null, dir);
            }
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("voiceDraft", voiceDraft);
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
        Drawable face = getDrawable(R.drawable.thinking_emoji);
        face.setBounds(0, 0, dp(25), dp(25));
        modelTitle.setCompoundDrawablesRelative(face, null, null, null);
        modelTitle.setCompoundDrawablePadding(dp(5));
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
        input.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int i, int n, int after) {}
            public void onTextChanged(CharSequence s, int i, int before, int n) {
                if (s.length() == 0) voiceDraft = false;
            }
            public void afterTextChanged(android.text.Editable s) {}
        });
        micView = new ImageButton(this);
        micView.setBackground(ripple(SURFACE, 48));
        micView.setColorFilter(ACCENT);
        drawMic();
        micView.setOnClickListener(v -> onMic());
        LinearLayout.LayoutParams micParams = new LinearLayout.LayoutParams(size, size);
        micParams.setMarginEnd(dp(6));
        compose.addView(micView, micParams);
        compose.addView(input, new LinearLayout.LayoutParams(0, -2, 1f));
        wave = new VoiceWave(this);
        wave.setVisibility(View.GONE);
        compose.addView(wave, new LinearLayout.LayoutParams(0, size, 1f));
        discard = action("×", "Discard recording");
        discard.setTextSize(24);
        discard.setGravity(Gravity.CENTER);
        discard.setOnClickListener(v -> cancelWork());
        discard.setVisibility(View.GONE);
        compose.addView(discard, new LinearLayout.LayoutParams(size, size));
        sendView = new ImageButton(this);
        sendView.setBackground(ripple(ACCENT, 48));
        int inset = (size - dp(24)) / 2;
        sendView.setPadding(inset, inset, inset, inset);
        setReplying(false);
        sendView.setOnClickListener(v -> {
            if (recording != null) recording.finish(true);
            else if (voiceBusy) cancelWork();
            else if (partial != null) stopReply();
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

    boolean chatOnlyDraft() {
        return voiceDraft;
    }

    private void sendInput() {
        if (pending) return;
        String text = input.getText().toString();
        if (text.trim().isEmpty()) return;
        if (text.length() > 32768 || text.getBytes(StandardCharsets.UTF_8).length > 32768) {
            input.setError("Too long for one message. Send it in parts.");
            return;
        }
        boolean chatOnly = chatOnlyDraft();
        if (!chatOnly && text.trim().matches("(?is)^/remind\\s+[0-9].*")
                && Build.VERSION.SDK_INT >= 33 && !allowed(android.Manifest.permission.POST_NOTIFICATIONS)) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, NOTIFY_PERMISSION);
            return;
        }
        input.setText("");
        submit(text, chatOnly);
    }

    private void submit(String raw, boolean chatOnly) {
        if (pending) return;
        String text = raw.trim();
        if (text.isEmpty()) return;
        Msg message = new Msg(true, text);
        messages.add(message);
        append(message);
        trim();
        save();

        if (!chatOnly && (text.equalsIgnoreCase("/new") || text.equalsIgnoreCase("Start a new chat"))) {
            finishReply(generation, "New chat. Your saved notes and reminders stay.");
            return;
        }

        String previousUser = "", previousAssistant = "";
        for (int i = messages.size() - 2; i >= 0; i--) {
            Msg older = messages.get(i);
            if (!older.user) {
                if (older.text.equals("New chat. Your saved notes and reminders stay.")) break;
                previousAssistant = older.text;
                if (i > 0 && messages.get(i - 1).user) previousUser = messages.get(i - 1).text;
                break;
            }
        }
        if (chatOnly) {
            request(text, previousUser, previousAssistant, true);
            return;
        }
        String personal = Personal.reply(getApplicationContext(), text);
        if (personal != null) {
            finishReply(generation, personal);
            return;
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
        request(text, previousUser, previousAssistant, false);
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
        if (result != RESULT_OK || data == null || data.getData() == null || pending) return;
        Uri uri = data.getData();
        if (!"content".equals(uri.getScheme())) return;
        if (request == 1) importModel(uri, null);
        else if (request == 2) importVoice(uri, null);
    }

    private void resetMic() {
        recording = null;
        voiceBusy = false;
        input.setVisibility(View.VISIBLE);
        wave.setVisibility(View.GONE);
        wave.reset();
        discard.setVisibility(View.GONE);
        micView.setColorFilter(ACCENT);
        micView.setScaleX(1);
        micView.setScaleY(1);
        drawMic();
    }

    private void drawMic() {
        Path mic = new Path();
        mic.addRoundRect(9, 2, 15, 15, 3, 3, Path.Direction.CW);
        mic.moveTo(5, 10);
        mic.lineTo(7, 10);
        mic.lineTo(7, 12);
        mic.cubicTo(7, 19, 17, 19, 17, 12);
        mic.lineTo(17, 10);
        mic.lineTo(19, 10);
        mic.lineTo(19, 12);
        mic.cubicTo(19, 16, 16, 19, 13, 19);
        mic.lineTo(13, 22);
        mic.lineTo(11, 22);
        mic.lineTo(11, 19);
        mic.cubicTo(8, 19, 5, 16, 5, 12);
        mic.close();
        voiceIcon(mic, "Dictate offline");
    }

    private void voiceIcon(Path path, String label) {
        ShapeDrawable icon = new ShapeDrawable(new PathShape(path, 24, 24));
        icon.setIntrinsicWidth(dp(24));
        icon.setIntrinsicHeight(dp(24));
        micView.setImageDrawable(icon);
        micView.setContentDescription(label);
    }

    private boolean allowed(String permission) {
        return checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        super.onRequestPermissionsResult(code, names, results);
        if (code != MIC_PERMISSION && code != NOTIFY_PERMISSION) return;
        boolean granted = results.length > 0 && results[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
        if (code == MIC_PERMISSION && !granted) {
            if (!isFinishing() && !isDestroyed()) showMicAccess(true);
            return;
        }
        String message = code == MIC_PERMISSION ? "Tap the mic to record."
                : (granted ? "Tap Send to schedule." : "Notifications off. Nothing scheduled.");
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void showMicAccess(boolean denied) {
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle(denied ? "Microphone is off" : "Enable offline dictation")
                .setMessage(denied
                        ? "In app settings, choose Permissions → Microphone. You can still type without it."
                        : "Allow microphone access, then tap the mic to record. Audio stays on this phone.")
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Settings", (d, i) -> {
                    try {
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + getPackageName())));
                    } catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
                        Toast.makeText(this, "Open Settings → Apps → Pocket Agent → Permissions.",
                                Toast.LENGTH_LONG).show();
                    }
                });
        if (!denied) dialog.setPositiveButton("Continue", (d, i) ->
                requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, MIC_PERMISSION));
        dialog.show();
    }

    private void onMic() {
        if (recording != null) {
            recording.finish(false);
            return;
        }
        if (partial != null) {
            int turn = generation;
            new AlertDialog.Builder(this)
                    .setTitle("Stop reply and dictate?")
                    .setMessage("Keep the answer so far and switch to the microphone.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Dictate", (d, i) -> {
                        if (generation != turn || isFinishing() || isDestroyed()) return;
                        if (partial != null) stopReply();
                        onMic();
                    }).show();
            return;
        }
        if (pending) {
            Toast.makeText(this, voiceBusy ? "Transcribing… Tap ■ to cancel." : "Wait for model verification.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        if (!LocalModel.voiceReady(getFilesDir())) {
            String name = LocalModel.audioFile(getFilesDir(), LocalModel.AUDIO).isFile()
                    ? "mmproj-LFM3-Audio-2B-Q4_K_M.gguf" : "LFM3-Audio-2B-Q4_K_M.gguf";
            new AlertDialog.Builder(this).setTitle("Add offline dictation")
                    .setMessage("Choose " + name + ". The two files need 1.27 GB together.")
                    .setNegativeButton("Cancel", null).setPositiveButton("Choose", (d, i) -> {
                        try {
                            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                                    .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                                    .putExtra(Intent.EXTRA_LOCAL_ONLY, true), 2);
                        } catch (android.content.ActivityNotFoundException absent) {
                            Toast.makeText(this, "File picker unavailable.", Toast.LENGTH_SHORT).show();
                        }
                    }).show();
            return;
        }
        if (!allowed(android.Manifest.permission.RECORD_AUDIO)) {
            showMicAccess(false);
            return;
        }
        Voice session = new Voice();
        showRecording(session);
        startWork("Tap mic to send · ■ to edit · 60s max", () -> {
            short[] pcm = session.record((level, elapsed) ->
                    runOnUiThread(() -> meter(session, level, elapsed)));
            if (pcm == null) return null;
            runOnUiThread(() -> {
                if (recording != session) return;
                recording = null;
                drawMic();
                micView.setContentDescription("Transcribing offline");
                micView.setColorFilter(ACCENT);
                micView.setScaleX(1);
                micView.setScaleY(1);
                wave.transcribing();
                discard.setVisibility(View.GONE);
                sendView.setContentDescription("Cancel transcription");
                ((TextView) pendingRow.getChildAt(0)).setText("Transcribing offline…");
            });
            return LocalModel.transcript(getFilesDir(), pcm, (bytes, p, n, rate) ->
                    previewTranscript(session, bytes));
        }, text -> completeVoice(session, text, spoken -> submit(spoken, true)));
    }

    void showRecording(Voice session) {
        input.clearFocus();
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(), 0);
        recording = session;
        voiceBusy = true;
        wave.reset();
        input.setVisibility(View.GONE);
        wave.setVisibility(View.VISIBLE);
        discard.setVisibility(View.VISIBLE);
        micView.setContentDescription("Finish and send voice message");
        meter(session, 0, 0);
    }

    void meter(Voice session, float level, int elapsed) {
        if (recording != session) return;
        wave.sample(level, elapsed);
        float scale = 1f + 0.12f * level;
        micView.setScaleX(scale);
        micView.setScaleY(scale);
        micView.setColorFilter(Color.rgb(255, 98 + (int) (95 * level), 99 + (int) (55 * level)));
    }

    private void previewTranscript(Voice session, byte[] bytes) {
        Thread source = Thread.currentThread();
        String text = new String(bytes, StandardCharsets.UTF_8);
        runOnUiThread(() -> {
            if (worker != source || !voiceBusy || pendingRow == null) return;
            boolean follow = !scroller.canScrollVertically(1);
            ((TextView) pendingRow.getChildAt(0)).setText((session.draft ? "Draft: " : "Sending: ") + text);
            if (follow) scrollDown();
        });
    }

    // Never send partial previews or a pre-existing typed draft.
    void completeVoice(Voice session, String text, java.util.function.Consumer<String> sendChat) {
        pending = false;
        setBusy(null);
        if (text == null || text.trim().isEmpty()) {
            Toast.makeText(this, "Couldn’t hear that. Try again.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!session.draft) {
            sendChat.accept(text);
            return;
        }
        if (input.length() != 0) input.append(" ");
        input.append(text);
        voiceDraft = true;
        input.setSelection(input.length());
        input.requestFocus();
    }

    private void importVoice(Uri uri, File stage) {
        File dir = getFilesDir();
        startWork("Checking offline voice…", () -> {
            for (String hash : new String[]{LocalModel.AUDIO, LocalModel.PROJECTOR}) {
                if (LocalModel.audioFile(dir, hash).isFile()) continue;
                File source = stage == null ? null : new File(stage,
                        hash.equals(LocalModel.AUDIO) ? "voice-import.part" : "projector-import.part");
                if (source != null && !source.isFile()) continue;
                try (InputStream in = source == null ? getContentResolver().openInputStream(uri)
                        : new FileInputStream(source)) {
                    if (in == null) return null;
                    LocalModel.install(dir, in, hash);
                }
                if (source == null) break;
                source.delete();
            }
            return LocalModel.voiceReady(dir) ? "Offline voice ready." : "Tap the mic to add the second file.";
        }, message -> {
            pending = false;
            setBusy(null);
            Toast.makeText(this, message == null ? "Voice import failed. Check file and free space." : message,
                    Toast.LENGTH_SHORT).show();
        });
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

    private void request(String text, String previousUser, String previousAssistant, boolean chatOnly) {
        partial = "";
        startWork("Thinking…", () -> chatOnly
                ? Agent.chat(getApplicationContext(), previousUser, previousAssistant, text, this::preview)
                : Agent.reply(getApplicationContext(), previousUser, previousAssistant, text, this::preview));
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
        startWork(label, task, answer -> finishReply(generation, answer));
    }

    private void startWork(String label, java.util.concurrent.Callable<String> task,
                           java.util.function.Consumer<String> done) {
        pending = true;
        setBusy(label);
        final int id = ++generation;
        final boolean voice = voiceBusy;
        worker = new Thread(() -> {
            String answer;
            try {
                answer = task.call();
                if (answer != null) answer = answer.trim();
            } catch (IllegalArgumentException tooLong) {
                answer = voice ? null : "That message exceeds the model’s context. Please send it in smaller parts.";
            } catch (Exception | LinkageError failed) {
                answer = null;
            }
            String result = answer;
            runOnUiThread(() -> {
                if (id != generation || isDestroyed() || isFinishing()) return;
                worker = null;
                if (LocalModel.weights(getFilesDir()).isFile()) addModel.setVisibility(View.GONE);
                done.accept(result);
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
        if (!busy) resetMic();
        input.setEnabled(!voiceBusy);
        sendView.setKeepScreenOn(replying || voiceBusy);
        setReplying(replying || voiceBusy);
        if (voiceBusy) sendView.setContentDescription("Stop and edit transcript");
        if (!busy) updateStats();
        sendView.setEnabled(!busy || replying || voiceBusy);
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
        String details = (ready ? "Offline · 1.13 GB · Text" : "Tap Add model to import LFM3.")
                + "\nLFM3 Audio 2B · " + (LocalModel.voiceReady(getFilesDir()) ? "Offline · 1.27 GB" : "Tap the mic to import")
                + "\n\n" + usage.getText() + "\n"
                + String.format(Locale.US, "%,d prompt + %,d reply tokens\n", promptTokens, replyTokens)
                + speed.getText() + " · generation only"
                + "\n\nOnly the last exchange is reused when it fits. You don’t need to clear older messages to free context.";
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setIcon(R.drawable.thinking_emoji)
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

    @Override protected void onPause() {
        if (voiceBusy) cancelWork();
        super.onPause();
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
