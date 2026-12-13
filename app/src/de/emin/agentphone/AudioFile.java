package de.emin.agentphone;

import android.content.ContentResolver;
import android.content.res.AssetFileDescriptor;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Decodes one local SAF audio document to 16 kHz mono signed 16-bit little-endian PCM.
 *
 * <p>The document is opened through its content provider and must be a seekable file on this
 * device; pipes are rejected. M4A/AAC, MP3, Ogg and WAV are decoded
 * by the platform extractor and codec. Decoding is streamed through fixed-size buffers into
 * {@code output}, so long recordings are limited by free space rather than a duration cap.
 * {@code output} is truncated first, written from offset zero and left open for the caller.
 */
final class AudioFile {
    private static final int RATE = 16000, FRAMES = 8192;
    private static final long WAIT_US = 10_000,
            IDLE_STALL_NS = 30_000_000_000L, OUTPUT_STALL_NS = 60_000_000_000L,
            EOS_STALL_NS = 30_000_000_000L;
    // Keep the same headroom as Voice: a long import must not consume the last 64 MB.
    private static final long RESERVE = 64L * 1024 * 1024, SPACE_MIN = 2L * 1024 * 1024;

    private AudioFile() {}

    static void decode(ContentResolver resolver, Uri uri, File scratch, RandomAccessFile output)
            throws IOException {
        if (!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))
            throw new IOException("Choose a local audio document");
        try (AssetFileDescriptor source = resolver.openAssetFileDescriptor(uri, "r")) {
            decode(source, output, scratch);
        }
    }

    static void decode(AssetFileDescriptor source, RandomAccessFile output, File scratch)
            throws IOException {
        if (source == null || output == null) throw new IOException("Missing audio document");
        ParcelFileDescriptor descriptor = source.getParcelFileDescriptor();
        if (descriptor == null) throw new IOException("Could not open that audio document");
        if (descriptor.getStatSize() < 0) throw new IOException("Audio must be stored on this device");
        if (source.getDeclaredLength() == 0) throw new IOException("Empty audio document");
        if (Thread.currentThread().isInterrupted())
            throw new InterruptedIOException("Audio import interrupted");

        output.setLength(0);
        output.seek(0);
        requireSpace(scratch);
        new Decoder(source, output, scratch).run();
    }

    private static void requireSpace(File scratch) throws IOException {
        if (scratch != null && scratch.getUsableSpace() < RESERVE + SPACE_MIN)
            throw new IOException("Not enough free space for this audio");
    }

    private static void requireReserve(File scratch) throws IOException {
        if (scratch != null && scratch.getUsableSpace() < RESERVE)
            throw new IOException("Not enough free space for this audio");
    }

    private static final class Decoder {
        private final AssetFileDescriptor source;
        private final MediaExtractor extractor = new MediaExtractor();
        private final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        private final Emitter emitter;
        private final Resampler resampler;
        private final short[] mono = new short[FRAMES];

        private MediaCodec codec;
        private MediaFormat inputFormat;
        private int rate, channels, encoding, frameBytes;
        private boolean ready;
        private long lastInput, lastOutput, inputDoneAt;

        Decoder(AssetFileDescriptor source, RandomAccessFile output, File scratch) {
            this.source = source;
            this.emitter = new Emitter(output, scratch);
            this.resampler = new Resampler(emitter);
        }

        void run() throws IOException {
            try {
                setSource(source);
                int track = audioTrack(extractor);
                extractor.selectTrack(track);
                inputFormat = extractor.getTrackFormat(track);
                String mime = inputFormat.getString(MediaFormat.KEY_MIME);
                if (mime == null || !mime.startsWith("audio/"))
                    throw new IOException("No audio stream in this document");

                // Ask compressed decoders for ordinary PCM. The raw WAV decoder is a passthrough,
                // so leave its source depth to the downmixer instead of relabelling its samples.
                if (!"audio/raw".equals(mime))
                    inputFormat.setInteger(MediaFormat.KEY_PCM_ENCODING,
                            AudioFormat.ENCODING_PCM_16BIT);
                codec = MediaCodec.createDecoderByType(mime);
                codec.configure(inputFormat, null, null, 0);
                codec.start();
                configure(inputFormat);

                long now = System.nanoTime();
                lastInput = lastOutput = now;
                transcode();
                if (Thread.currentThread().isInterrupted())
                    throw new InterruptedIOException("Audio import interrupted");
                resampler.end();
                emitter.flush();
            } catch (MediaCodec.CryptoException | IllegalArgumentException |
                    IllegalStateException | SecurityException | UnsupportedOperationException e) {
                throw new IOException("Unsupported or damaged audio", e);
            } finally {
                release();
            }
        }

        private void setSource(AssetFileDescriptor file) throws IOException {
            ParcelFileDescriptor descriptor = file.getParcelFileDescriptor();
            if (descriptor == null) throw new IOException("Could not open that audio document");
            long size = descriptor.getStatSize();
            long start = file.getStartOffset();
            long length = file.getDeclaredLength();
            long available = size - start;
            if (size < 0) throw new IOException("Audio must be stored on this device");
            if (start < 0 || available <= 0) throw new IOException("Empty audio document");
            if (length < 0 || length > available) length = available;
            extractor.setDataSource(descriptor.getFileDescriptor(), start, length);
        }

        private static int audioTrack(MediaExtractor extractor) throws IOException {
            for (int i = 0, count = extractor.getTrackCount(); i < count; i++) {
                String mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) return i;
            }
            throw new IOException("No audio stream in this document");
        }

        private void transcode() throws IOException {
            boolean inputDone = false, outputDone = false;
            while (!outputDone) {
                if (Thread.currentThread().isInterrupted())
                    throw new InterruptedIOException("Audio import interrupted");

                if (!inputDone) {
                    int index = codec.dequeueInputBuffer(WAIT_US);
                    if (index >= 0) {
                        ByteBuffer in = codec.getInputBuffer(index);
                        if (in == null) throw new IOException("Audio decoder closed its input");
                        in.clear();
                        int size = extractor.readSampleData(in, 0);
                        if (size < 0) {
                            codec.queueInputBuffer(index, 0, 0, 0,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                            inputDoneAt = System.nanoTime();
                        } else {
                            if (size > in.capacity()) throw new IOException("Audio sample too large");
                            long time = extractor.getSampleTime();
                            codec.queueInputBuffer(index, 0, size, Math.max(0, time), 0);
                            lastInput = System.nanoTime();
                            extractor.advance();
                        }
                    }
                }

                int index = codec.dequeueOutputBuffer(info, WAIT_US);
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    configure(codec.getOutputFormat());
                    lastOutput = System.nanoTime();
                } else if (index >= 0) {
                    if (info.size > 0 && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        ByteBuffer out = codec.getOutputBuffer(index);
                        if (out == null) throw new IOException("Audio decoder closed its output");
                        write(out);
                        lastOutput = System.nanoTime();
                    }
                    boolean end = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                    codec.releaseOutputBuffer(index, false);
                    if (end) outputDone = true;
                }
                if (!outputDone) checkStall(inputDone);
            }
        }

        private void configure(MediaFormat format) throws IOException {
            int r = integer(format, MediaFormat.KEY_SAMPLE_RATE, 0);
            if (r <= 0) r = integer(inputFormat, MediaFormat.KEY_SAMPLE_RATE, 0);
            int c = integer(format, MediaFormat.KEY_CHANNEL_COUNT, 0);
            if (c <= 0) c = integer(inputFormat, MediaFormat.KEY_CHANNEL_COUNT, 0);
            int e = integer(format, MediaFormat.KEY_PCM_ENCODING, 0);
            if (e == 0) e = integer(inputFormat, MediaFormat.KEY_PCM_ENCODING,
                    AudioFormat.ENCODING_PCM_16BIT);
            if (e == 0) e = AudioFormat.ENCODING_PCM_16BIT;
            int bytes = sampleBytes(e);
            if (r < 4000 || r > 384000 || c < 1 || c > 8 || bytes == 0)
                throw new IOException("Unsupported audio stream");
            if (!ready || r != rate || c != channels || e != encoding) {
                rate = r;
                channels = c;
                encoding = e;
                frameBytes = bytes * c;
                resampler.reset(r);
                ready = true;
            }
        }

        private static int integer(MediaFormat format, String key, int fallback) {
            if (format == null || !format.containsKey(key)) return fallback;
            try {
                return format.getInteger(key);
            } catch (RuntimeException wrongType) {
                return fallback;
            }
        }

        private static int sampleBytes(int encoding) {
            if (encoding == AudioFormat.ENCODING_PCM_8BIT) return 1;
            if (encoding == AudioFormat.ENCODING_PCM_16BIT) return 2;
            if (encoding == AudioFormat.ENCODING_PCM_24BIT_PACKED) return 3;
            if (encoding == AudioFormat.ENCODING_PCM_32BIT ||
                    encoding == AudioFormat.ENCODING_PCM_FLOAT) return 4;
            return 0;
        }

        private void write(ByteBuffer buffer) throws IOException {
            if (!ready) configure(codec.getOutputFormat());
            int start = info.offset, size = info.size;
            if (start < 0 || size < 0 || (long) start + size > buffer.capacity())
                throw new IOException("Malformed audio data");
            if (frameBytes <= 0 || size % frameBytes != 0)
                throw new IOException("Malformed audio data");

            buffer.order(ByteOrder.LITTLE_ENDIAN);
            buffer.limit(start + size);
            int frames = size / frameBytes;
            for (int done = 0; done < frames; done += FRAMES) {
                int count = Math.min(FRAMES, frames - done);
                downmix(buffer, start + done * frameBytes, count);
                resampler.feed(mono, count);
            }
        }

        private static long roundDiv(long sum, int count) {
            if (sum >= 0) return (sum + count / 2) / count;
            return -((-sum + count / 2) / count);
        }

        private void downmix(ByteBuffer buffer, int offset, int count) {
            int channelCount = channels;
            int frame = frameBytes;
            if (encoding == AudioFormat.ENCODING_PCM_16BIT) {
                for (int i = 0; i < count; i++) {
                    int at = offset + i * frame, sum = 0;
                    for (int c = 0; c < channelCount; c++) sum += buffer.getShort(at + c * 2);
                    mono[i] = (short) roundDiv(sum, channelCount);
                }
            } else if (encoding == AudioFormat.ENCODING_PCM_8BIT) {
                for (int i = 0; i < count; i++) {
                    int at = offset + i * frame, sum = 0;
                    for (int c = 0; c < channelCount; c++)
                        sum += (buffer.get(at + c) & 0xff) - 128;
                    mono[i] = (short) (roundDiv(sum, channelCount) * 256);
                }
            } else if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
                for (int i = 0; i < count; i++) {
                    int at = offset + i * frame;
                    double sum = 0;
                    for (int c = 0; c < channelCount; c++)
                        sum += buffer.getFloat(at + c * 4);
                    double value = sum / channelCount * 32767.0;
                    mono[i] = (short) Math.max(-32768, Math.min(32767, Math.round(value)));
                }
            } else if (encoding == AudioFormat.ENCODING_PCM_24BIT_PACKED) {
                for (int i = 0; i < count; i++) {
                    int at = offset + i * frame;
                    long sum = 0;
                    for (int c = 0; c < channelCount; c++) {
                        int p = at + c * 3;
                        int value = (buffer.get(p) & 0xff) |
                                ((buffer.get(p + 1) & 0xff) << 8) | (buffer.get(p + 2) << 16);
                        sum += value >> 8;
                    }
                    mono[i] = (short) roundDiv(sum, channelCount);
                }
            } else {
                for (int i = 0; i < count; i++) {
                    int at = offset + i * frame;
                    long sum = 0;
                    for (int c = 0; c < channelCount; c++)
                        sum += buffer.getInt(at + c * 4) >> 16;
                    mono[i] = (short) roundDiv(sum, channelCount);
                }
            }
        }

        private void checkStall(boolean inputDone) throws IOException {
            long now = System.nanoTime();
            boolean idle = now - lastInput > IDLE_STALL_NS && now - lastOutput > IDLE_STALL_NS;
            if (idle || now - lastOutput > OUTPUT_STALL_NS
                    || (inputDone && now - inputDoneAt > EOS_STALL_NS))
                throw new IOException("Audio decoder stopped responding");
        }

        private void release() {
            MediaCodec current = codec;
            codec = null;
            if (current != null) {
                try {
                    current.stop();
                } catch (RuntimeException ignored) {
                    // The codec may already have failed; release still frees it.
                }
                try {
                    current.release();
                } catch (RuntimeException ignored) {
                    // Nothing else can be done with a broken codec.
                }
            }
            try {
                extractor.release();
            } catch (RuntimeException ignored) {
                // The extractor may never have been initialized.
            }
        }
    }

    /**
     * Converts mono source-rate samples to 16 kHz with linear interpolation and retains only the
     * one source sample needed across chunk boundaries.
     */
    private static final class Resampler {
        private final Emitter emitter;
        private static final double SAMPLE_EPSILON = 1e-6;
        private double step, position;
        private long base;
        private short previous;
        private boolean havePrevious, direct, fed;

        Resampler(Emitter emitter) {
            this.emitter = emitter;
        }

        void reset(int sourceRate) {
            step = sourceRate / (double) RATE;
            direct = sourceRate == RATE;
            position = 0;
            base = 0;
            havePrevious = false;
            fed = false;
        }

        void feed(short[] samples, int count) throws IOException {
            if (count <= 0) return;
            fed = true;
            if (direct) {
                for (int i = 0; i < count; i++) emitter.add(samples[i]);
                return;
            }
            while (position < base + count - 1) {
                long at = (long) Math.floor(position);
                int index = (int) (at - base), first, second;
                if (index < 0) {
                    if (!havePrevious) throw new IOException("Audio resampler lost its position");
                    first = previous;
                    second = samples[0];
                } else {
                    first = samples[index];
                    second = samples[index + 1];
                }
                double fraction = position - at;
                emitter.add((short) Math.round(first + (second - first) * fraction));
                position += step;
            }
            base += count;
            previous = samples[count - 1];
            havePrevious = true;
        }

        void end() throws IOException {
            if (direct || !fed) return;
            if (position < base - 1 - SAMPLE_EPSILON)
                throw new IOException("Audio resampler lost its position");
            // Finish the last fraction of a source sample by holding its value. This matters when
            // upsampling: several output samples can lie between the last source sample and the end.
            while (position < base - SAMPLE_EPSILON) {
                emitter.add(previous);
                position += step;
            }
        }
    }

    /** Buffers little-endian PCM16 writes so a long import never needs the whole result in memory. */
    private static final class Emitter {
        private static final long CHECK_BYTES = 1024 * 1024;
        private final RandomAccessFile file;
        private final File scratch;
        private final short[] samples = new short[FRAMES];
        private final byte[] bytes = new byte[FRAMES * 2];
        private int count;
        private long checked;

        Emitter(RandomAccessFile file, File scratch) {
            this.file = file;
            this.scratch = scratch;
        }

        void add(short sample) throws IOException {
            samples[count++] = sample;
            if (count == samples.length) flush();
        }

        void flush() throws IOException {
            if (count == 0) return;
            for (int i = 0; i < count; i++) {
                short sample = samples[i];
                bytes[i * 2] = (byte) sample;
                bytes[i * 2 + 1] = (byte) (sample >> 8);
            }
            int written = count * 2;
            file.write(bytes, 0, written);
            count = 0;
            checked += written;
            if (scratch != null && checked >= CHECK_BYTES) {
                checked = 0;
                requireReserve(scratch);
            }
        }
    }
}
