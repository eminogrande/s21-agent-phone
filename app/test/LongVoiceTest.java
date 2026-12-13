package de.emin.agentphone;

import java.io.File;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Optional synthetic check for dictation longer than one model window. Repeats the supplied short
 * English sample on private scratch storage. Never opens the microphone or writes notes/messages.
 */
public final class LongVoiceTest {
    private static final int RATE = 16000;

    private LongVoiceTest() {
    }

    /** {@code example} is about 2.7 s of known 16 kHz mono English "quick brown fox" PCM. */
    public static void run(File dir, short[] example) throws Exception {
        if (example == null || example.length < RATE) throw new AssertionError("Example too short");
        if (!LocalModel.voiceReady(dir)) throw new AssertionError("Offline voice model unavailable");

        String[] before = listing(dir);
        RandomAccessFile pcm = Voice.scratch(dir);
        try {
            if (!Arrays.equals(before, listing(dir)))
                throw new AssertionError("Scratch file is visible in the directory");

            long want = 72L * RATE;
            int gap = RATE / 2;
            byte[] phrase = little(example);
            byte[] quiet = new byte[gap * 2];
            long written = 0;
            while (written < want) {
                pcm.write(phrase);
                written += example.length;
                if (written < want) {
                    pcm.write(quiet);
                    written += gap;
                }
            }
            if (written <= 60L * RATE) throw new AssertionError("Synthetic take is not long");

            List<String> frames = new ArrayList<>();
            String text = Voice.transcribe(dir, pcm, (bytes, prompt, generated, rate) ->
                    frames.add(new String(bytes, StandardCharsets.UTF_8)));
            if (text == null) throw new AssertionError("Long take was not transcribed");
            if (!text.toLowerCase(Locale.ROOT).contains("brown fox"))
                throw new AssertionError("Lost the key phrase: " + text);
            if (frames.size() < 2) throw new AssertionError("No cumulative preview");
            for (String frame : frames) {
                if (frame.contains("\uFFFD") || !text.startsWith(frame))
                    throw new AssertionError("Non-cumulative preview: " + frame);
            }
            if (!text.equals(frames.get(frames.size() - 1)))
                throw new AssertionError("Preview does not match the transcript");
        } finally {
            pcm.close();
        }

        // A silence-only take longer than one window must be skipped, not looped over.
        RandomAccessFile quiet = Voice.scratch(dir);
        try {
            quiet.setLength(61L * RATE * 2);
            if (Voice.transcribe(dir, quiet, null) != null)
                throw new AssertionError("Silence was transcribed");
        } finally {
            quiet.close();
        }
        if (!Arrays.equals(before, listing(dir))) throw new AssertionError("Scratch left behind");
    }

    private static byte[] little(short[] pcm) {
        byte[] bytes = new byte[pcm.length * 2];
        for (int i = 0; i < pcm.length; i++) {
            bytes[2 * i] = (byte) pcm[i];
            bytes[2 * i + 1] = (byte) (pcm[i] >> 8);
        }
        return bytes;
    }

    private static String[] listing(File dir) {
        String[] names = dir.list();
        if (names == null) return new String[0];
        Arrays.sort(names);
        return names;
    }
}
