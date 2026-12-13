package de.emin.agentphone;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import java.util.Arrays;

/** One foreground recording. Microphone is released before loading the model. */
final class Voice {
    private static final int RATE = 16000;
    private volatile boolean finish;
    boolean draft;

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

    short[] record(java.util.function.BiConsumer<Float, Integer> meter) {
        int mono = AudioFormat.CHANNEL_IN_MONO, format = AudioFormat.ENCODING_PCM_16BIT;
        int bytes = AudioRecord.getMinBufferSize(RATE, mono, format);
        if (bytes <= 0) return null;
        short[] pcm = new short[60 * RATE];
        AudioRecord mic = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,
                RATE, mono, format, Math.max(bytes, RATE));
        int offset = 0;
        try {
            if (mic.getState() != AudioRecord.STATE_INITIALIZED ||
                    Thread.currentThread().isInterrupted() || finish) return null;
            mic.startRecording();
            if (mic.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) return null;
            while (!finish && offset < pcm.length && !Thread.currentThread().isInterrupted()) {
                int got = mic.read(pcm, offset, Math.min(800, pcm.length - offset));
                if (got <= 0) return null;
                meter.accept(level(pcm, offset, got), (offset + got) * 1000 / RATE);
                offset += got;
            }
        } finally {
            mic.release();
        }
        return Thread.currentThread().isInterrupted() ? null : Arrays.copyOf(pcm, offset);
    }
}
