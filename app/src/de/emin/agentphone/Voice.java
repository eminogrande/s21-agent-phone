package de.emin.agentphone;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.function.BiConsumer;

/**
 * One foreground recording. Audio streams into private, unlinked scratch storage; the microphone
 * is released before the speech model runs. Long takes are transcribed in bounded windows so the
 * model never receives more than its audio limit and no tail is dropped.
 */
final class Voice {
    private static final int RATE = 16000;
    // LocalModel accepts at most 60 s. Keep first windows near half a minute and let the last
    // window take up to 40 s so a few trailing samples never become a separate model call.
    private static final int WINDOW = 30 * RATE;
    private static final int FINAL_MAX = 40 * RATE;
    private static final int MIN_AUDIO = 4800;
    private static final int QUIET = 5 * RATE;
    private static final int FRAME = RATE / 50;
    private static final long RESERVE = 64L * 1024 * 1024;
    private static final int SILENT = 220;
    private static final int AUDIBLE = 160;

    private volatile boolean finish;
    boolean draft, tooLong;

    // UI thread only. A second tap may not turn a stopped draft into a send.
    void finish(boolean edit) {
        if (finish) return;
        draft = edit;
        finish = true;
    }

    static float level(short[] pcm, int offset, int count) {
        double power = 0;
        for (int i = offset; i < offset + count; i++) power += (double) pcm[i] * pcm[i];
        // Map microphone RMS from -55 to -10 dBFS. Silence stays flat.
        if (power == 0 || count == 0) return 0;
        double db = 10 * Math.log10(power / count / (32768.0 * 32768.0));
        return (float) Math.max(0, Math.min(1, (db + 55) / 45));
    }

    /**
     * Capture until {@link #finish(boolean)} or the remaining disk reserve is exhausted, then
     * release the microphone, run {@code captured} once and transcribe offline.
     */
    String record(File dir, BiConsumer<Float, Integer> meter, Runnable captured,
                  LocalModel.Preview preview) throws IOException {
        if (dir == null || Thread.currentThread().isInterrupted()) return null;
        long space = dir.getUsableSpace() - RESERVE;
        if (space < 2L * MIN_AUDIO) throw new IOException("Not enough free space");
        try (RandomAccessFile pcm = scratch(dir)) {
            if (!capture(dir, pcm, meter) || Thread.currentThread().isInterrupted()) return null;
            captured.run();
            return transcribe(dir, pcm, preview);
        }
    }

    private boolean capture(File dir, RandomAccessFile pcm,
                            BiConsumer<Float, Integer> meter) throws IOException {
        int mono = AudioFormat.CHANNEL_IN_MONO, format = AudioFormat.ENCODING_PCM_16BIT;
        int min = AudioRecord.getMinBufferSize(RATE, mono, format);
        if (min <= 0) return false;
        short[] block = new short[800];
        byte[] bytes = new byte[block.length * 2];
        AudioRecord mic = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,
                RATE, mono, format, Math.max(min, RATE));
        long total = 0;
        try {
            if (mic.getState() != AudioRecord.STATE_INITIALIZED || finish
                    || Thread.currentThread().isInterrupted()) return false;
            mic.startRecording();
            if (mic.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) return false;
            long checkAt = RATE * 10;
            while (!finish && !Thread.currentThread().isInterrupted()) {
                if (total >= checkAt) {
                    if (dir.getUsableSpace() < RESERVE + 1024 * 1024)
                        throw new IOException("Storage low. Recording stopped.");
                    checkAt = total + RATE * 10;
                }
                int got = mic.read(block, 0, block.length);
                if (got <= 0) return false;
                for (int i = 0; i < got; i++) {
                    int sample = block[i];
                    bytes[2 * i] = (byte) sample;
                    bytes[2 * i + 1] = (byte) (sample >> 8);
                }
                pcm.write(bytes, 0, got * 2);
                total += got;
                if (meter != null) {
                    meter.accept(level(block, 0, got),
                            (int) Math.min(Integer.MAX_VALUE, total * 1000 / RATE));
                }
            }
            return !Thread.currentThread().isInterrupted();
        } finally {
            mic.release();
        }
    }

    /** Open an unlinked, private 16 kHz mono PCM16 scratch file in {@code dir}. */
    static RandomAccessFile scratch(File dir) throws IOException {
        if (dir == null || (!dir.isDirectory() && !dir.mkdirs()))
            throw new IOException("No scratch directory");
        File path = File.createTempFile("voice-pcm-", ".part", dir);
        RandomAccessFile pcm = null;
        try {
            pcm = new RandomAccessFile(path, "rw");
            // The open handle stays valid after the directory entry disappears.
            if (!path.delete() && path.exists()) throw new IOException("Cannot unlink scratch");
            return pcm;
        } catch (IOException | RuntimeException failed) {
            close(pcm);
            path.delete();
            throw failed;
        }
    }

    /**
     * Transcribe 16 kHz mono PCM16 from the start of {@code pcm} in bounded windows. The caller
     * keeps ownership of the file and must close it afterwards. Returns null on interruption,
     * silence or failure, never a partial transcript.
     */
    static String transcribe(File dir, RandomAccessFile pcm, LocalModel.Preview preview)
            throws IOException {
        if (pcm == null) return null;
        long total = pcm.length() / 2;
        if (total < MIN_AUDIO) return null;
        StringBuilder text = new StringBuilder();
        int generated = 0;
        long offset = 0;
        while (offset < total) {
            if (Thread.currentThread().isInterrupted()) return null;
            long remaining = total - offset;
            boolean longTake = remaining > FINAL_MAX;
            // The rest becomes one final window, so at least ten seconds remain after a split.
            int want = longTake ? WINDOW : (int) remaining;
            short[] window = new short[want];
            read(pcm, offset, window);
            int length = want;
            if (longTake) {
                int split = quietSplit(window);
                if (split > 0 && split < length) {
                    length = split;
                    window = Arrays.copyOf(window, length);
                }
            }
            if (length <= 0) return null;
            offset += length;
            if (silent(window)) continue;

            // Don't redraw an hour of prior speech for every new token.
            int start = Math.max(0, text.length() - 1800);
            if (start > 0 && Character.isLowSurrogate(text.charAt(start))) start++;
            final String before = start == 0 ? text.toString() : "… " + text.substring(start);
            final int base = generated;
            final int[] produced = new int[1];
            LocalModel.Preview forward = preview == null ? null :
                    (bytes, prompt, count, rate) -> {
                        produced[0] = count;
                        String partial = new String(bytes, StandardCharsets.UTF_8).trim();
                        if (partial.isEmpty()) return;
                        StringBuilder joined = new StringBuilder(before);
                        if (joined.length() > 0) joined.append(' ');
                        joined.append(partial);
                        preview.update(joined.toString().getBytes(StandardCharsets.UTF_8),
                                prompt, base + count, rate);
                    };
            String part = LocalModel.transcript(dir, window, forward);
            if (part == null) return null;
            generated = base + produced[0];
            if (text.length() > 0) text.append(' ');
            text.append(part);
        }
        if (Thread.currentThread().isInterrupted() || text.length() == 0) return null;
        return text.toString();
    }

    // Split in the last quiet 20 ms frame near the end, or the quietest frame if speech fills it.
    private static int quietSplit(short[] pcm) {
        int from = Math.max(0, pcm.length - QUIET);
        int best = -1;
        double quietest = Double.MAX_VALUE;
        double floor = (double) FRAME * 500 * 500;
        for (int start = from; start + FRAME <= pcm.length; start += FRAME) {
            double power = 0;
            for (int i = start; i < start + FRAME; i++) power += (double) pcm[i] * pcm[i];
            if (power < quietest) {
                quietest = power;
                best = start + FRAME / 2;
            }
            if (power <= floor) best = start + FRAME / 2;
        }
        return best;
    }

    private static void read(RandomAccessFile pcm, long offset, short[] samples)
            throws IOException {
        byte[] bytes = new byte[samples.length * 2];
        pcm.seek(offset * 2);
        pcm.readFully(bytes);
        for (int i = 0; i < samples.length; i++) {
            samples[i] = (short) ((bytes[2 * i] & 255) | (bytes[2 * i + 1] << 8));
        }
    }

    private static boolean silent(short[] pcm) {
        int audible = 0;
        for (short sample : pcm) {
            if (Math.abs((int) sample) > SILENT && ++audible >= AUDIBLE) return false;
        }
        return true;
    }

    private static void close(RandomAccessFile pcm) {
        if (pcm == null) return;
        try {
            pcm.close();
        } catch (IOException ignored) {
        }
    }
}
