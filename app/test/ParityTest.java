package de.emin.agentphone;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.os.Bundle;
import android.os.SystemClock;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** Disposable fictional cases only. No keyboard, microphone, messages, notifications or app launches. */
public final class ParityTest extends Instrumentation {
    private boolean cases;
    private String firstCase;
    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        cases = args != null && "yes".equals(args.getString("cases"));
        firstCase = args == null ? null : args.getString("firstCase");
        start();
    }

    private byte[] asset(String name) throws IOException {
        try (InputStream in = getContext().getAssets().open(name);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] block = new byte[8192];
            int n;
            while ((n = in.read(block)) != -1) out.write(block, 0, n);
            return out.toByteArray();
        }
    }

    private void hear(File dir, String lang, String expected, Bundle results) throws Exception {
        ByteBuffer raw = ByteBuffer.wrap(asset(lang + ".raw")).order(ByteOrder.LITTLE_ENDIAN);
        short[] pcm = new short[raw.remaining() / 2];
        raw.asShortBuffer().get(pcm);
        long start = SystemClock.elapsedRealtime();
        java.util.List<String> frames = new java.util.ArrayList<>();
        String draft = LocalModel.transcript(dir, pcm, (bytes, p, n, rate) ->
                frames.add(new String(bytes, java.nio.charset.StandardCharsets.UTF_8)));
        if (draft == null || frames.size() < 2 || !draft.equals(frames.get(frames.size() - 1).trim()))
            throw new AssertionError("Missing final voice preview");
        for (String frame : frames) {
            if (!draft.startsWith(frame.trim()) || frame.contains("\uFFFD"))
                throw new AssertionError("Broken transcript preview");
        }
        results.putInt(lang + "_frames", frames.size());
        results.putLong(lang + "_ms", SystemClock.elapsedRealtime() - start);
        if (draft == null || !draft.toLowerCase(Locale.ROOT).contains(expected))
            throw new AssertionError("Missing " + lang + " key phrase");
    }

    private void replay(Context app, Bundle result, int first) throws Exception {
        JSONArray prompts = new JSONArray(new String(asset("cases.json"), "UTF-8"));
        if (first < 1 || first > prompts.length()) throw new AssertionError("Invalid first case");
        for (int i = first - 1; i < prompts.length(); i++) {
            JSONObject item = prompts.getJSONObject(i);
            String input = item.getString("message");
            long start = SystemClock.elapsedRealtime();
            String answer = Agent.chat(app, "", "", input, null);
            if (answer == null || answer.isEmpty()) throw new AssertionError("No answer " + (i + 1));
            if (item.has("follow")) answer = Agent.chat(app, input, answer, item.getString("follow"), null);
            if (answer == null || answer.isEmpty()) throw new AssertionError("No follow-up " + (i + 1));
            Bundle row = new Bundle();
            row.putInt("scenario", i + 1);
            row.putLong("ms", SystemClock.elapsedRealtime() - start);
            row.putString("synthetic", answer.substring(0, Math.min(500, answer.length())).replace('\n',' '));
            sendStatus(1, row);
        }
        result.putInt("answered", prompts.length() - first + 1);
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            Context app = getTargetContext();
            // After a cooling break, resume synthetic chat only, without the audio stress test.
            if (firstCase != null) {
                replay(app, result, Integer.parseInt(firstCase));
                result.putBoolean("passed", true);
                finish(Activity.RESULT_OK, result);
                return;
            }
            File dir = app.getFilesDir();
            PersonalTest.run(app);
            result.putBoolean("personal", true);
            // Optional developer provisioning when Android hasn't resumed the app yet.
            for (String hash : new String[]{LocalModel.AUDIO, LocalModel.PROJECTOR}) {
                if (LocalModel.audioFile(dir, hash).exists()) continue;
                File stage = new File(app.getExternalFilesDir(null),
                        hash.equals(LocalModel.AUDIO) ? "voice-import.part" : "projector-import.part");
                if (!stage.isFile()) throw new AssertionError("Import both audio files first");
                try (InputStream input = new FileInputStream(stage)) {
                    LocalModel.install(dir, input, hash);
                }
                stage.delete();
            }
            if (!LocalModel.voiceReady(dir)) throw new AssertionError("Voice models unavailable");
            if (LocalModel.transcript(dir, new short[16000]) != null
                    || LocalModel.transcript(dir, new short[960001]) != null)
                throw new AssertionError("Silence or oversized input accepted");
            hear(dir, "en", "brown fox", result);
            hear(dir, "de", "fahrrad", result);
            AttachmentTest.run(app, getContext().getAssets());
            result.putBoolean("attachments", true);
            ByteBuffer raw = ByteBuffer.wrap(asset("en.raw")).order(ByteOrder.LITTLE_ENDIAN);
            short[] pcm = new short[raw.remaining() / 2];
            raw.asShortBuffer().get(pcm);
            long began = SystemClock.elapsedRealtime();
            LongVoiceTest.run(dir, pcm);
            result.putLong("long_voice_ms", SystemClock.elapsedRealtime() - began);
            if (cases) replay(app, result, 1);
            result.putBoolean("passed", true);
            finish(Activity.RESULT_OK, result);
        } catch (Throwable error) {
            result.putString("error", error.toString());
            finish(Activity.RESULT_CANCELED, result);
        }
    }
}
