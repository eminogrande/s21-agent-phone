package de.emin.agentphone;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import java.util.Arrays;

/** One foreground recording. Microphone is released before loading the model. */
final class Voice {
    private static final int RATE = 16000;
    volatile boolean finish;

    short[] record() {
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
                offset += got;
            }
        } finally {
            mic.release();
        }
        return Thread.currentThread().isInterrupted() ? null : Arrays.copyOf(pcm, offset);
    }
}
