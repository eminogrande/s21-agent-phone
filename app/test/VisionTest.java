package de.emin.agentphone;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.Bundle;
import android.os.SystemClock;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Synthetic receipt only. No UI history, dispatcher, real documents or voice input. */
public final class VisionTest extends Instrumentation {
    private String mode;
    private long start, switched, first;
    private int previews;
    private String last;

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        mode = args == null ? "direct" : args.getString("mode", "direct");
        start();
    }

    // Inspect only the presence of our own mappings. Never print paths or maps.
    private void mappings(boolean vision, boolean text) {
        File dir = getTargetContext().getFilesDir();
        String model = LocalModel.visionFile(dir, LocalModel.VISION).getName();
        String projector = LocalModel.visionFile(dir, LocalModel.VISION_PROJECTOR).getName();
        String chat = LocalModel.weights(dir).getName();
        boolean vl = false, encoder = false, lm = false;
        try (BufferedReader in = new BufferedReader(new FileReader("/proc/self/maps"))) {
            for (String line; (line = in.readLine()) != null;) {
                vl |= line.contains(model);
                encoder |= line.contains(projector);
                lm |= line.contains(chat);
            }
        } catch (IOException error) {
            throw new AssertionError("Cannot inspect model mappings");
        }
        if (vl != vision || lm != text || (!vision && encoder))
            throw new AssertionError("Wrong model mappings: VL=" + vl + " encoder=" + encoder + " text=" + lm);
    }

    // PSS is a sample; VmHWM includes the entire instrumented process since startup.
    private static void memory(Bundle result, String phase) {
        result.putLong(phase + "_pss_kib", android.os.Debug.getPss());
        try (BufferedReader in = new BufferedReader(new FileReader("/proc/self/status"))) {
            for (String line; (line = in.readLine()) != null;) {
                if (line.startsWith("VmHWM:")) {
                    result.putLong(phase + "_peak_rss_kib", Long.parseLong(line.trim().split("\\s+")[1]));
                    return;
                }
            }
        } catch (IOException ignored) {
            // Not every Android build exposes process high-water marks.
        }
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            File dir = getTargetContext().getFilesDir();
            if (!LocalModel.visionReady(dir)) {
                File stage = getTargetContext().getExternalFilesDir(null);
                if (stage != null) LocalModel.importVision(dir, stage);
            }
            if (!LocalModel.visionReady(dir)) throw new AssertionError("Missing verified vision pair");
            boolean handoff = "handoff".equals(mode) || "cancel".equals(mode);
            Attachment image = AttachmentTest.receipt(getTargetContext(), getContext().getAssets());
            if (image.width != 640 || image.height != 384 || image.history().pixels != null)
                throw new AssertionError("Wrong analysis image");
            mappings(false, false);
            String question = handoff
                    ? "Translate this receipt into English. Include the exact code and total."
                    : "Read the receipt. Give only the total including currency, the code exactly, and the color "
                      + "of the circle, separated by semicolons.";
            memory(result, "before");
            start = SystemClock.elapsedRealtime();
            String answer = Agent.image(dir, image.pixels, image.width, image.height, question, () -> {
                switched = SystemClock.elapsedRealtime() - start;
                mappings(false, false);
                memory(result, "handoff");
                if ("cancel".equals(mode)) Thread.currentThread().interrupt();
            }, (bytes, prompt, n, rate) -> {
                if (handoff && switched == 0) throw new AssertionError("Intermediate extraction leaked");
                if (bytes == null || bytes.length == 0) return;
                if (++previews == 1) {
                    first = SystemClock.elapsedRealtime() - start;
                    mappings(!handoff, handoff);
                    memory(result, "preview");
                    if ("stop".equals(mode)) Thread.currentThread().interrupt();
                }
                last = new String(bytes, StandardCharsets.UTF_8);
            });
            result.putLong("total_ms", SystemClock.elapsedRealtime() - start);
            result.putLong("switch_ms", switched);
            result.putLong("first_ms", first);
            result.putInt("previews", previews);
            boolean interrupted = Thread.interrupted();
            memory(result, "after");
            mappings(false, false);
            if (handoff != (switched > 0)) throw new AssertionError("Incorrect handoff");
            if ("cancel".equals(mode) || "stop".equals(mode)) {
                if (!interrupted || answer != null || previews != (handoff ? 0 : 1))
                    throw new AssertionError("Cancellation returned a result");
            } else {
                if (answer == null || last == null || !answer.equals(last.trim()))
                    throw new AssertionError("Incomplete vision reply");
                result.putString("synthetic", answer.substring(0, Math.min(240, answer.length())));
                if (!answer.contains("K7M-4082") || !answer.replace(',', '.').contains("6.40")
                        || (handoff ? !answer.contains("Tea") || !answer.contains("Bread") : !answer.contains("red")))
                    throw new AssertionError("Incorrect synthetic receipt");
            }
            result.putBoolean("passed", true);
            finish(Activity.RESULT_OK, result);
        } catch (Throwable failed) {
            Thread.interrupted();
            result.putString("error", failed.toString());
            finish(Activity.RESULT_CANCELED, result);
        }
    }
}
