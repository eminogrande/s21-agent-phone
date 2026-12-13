package de.emin.agentphone;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Pinned private weights. All inference and vocabulary scans share one lock. */
final class LocalModel {
    private static final String SHA256 = "b22df65673b54ed326f18f74826d76f3b65dadc237ffd6306cd52be04544827d";
    private static final long SIZE = 1_132_208_000L;

    static File weights(File dir) {
        return new File(dir, "lfm3-" + SHA256 + ".gguf");
    }

    static final String AUDIO = "9a773289bd321ed879cd3a76545f6aca506e403851a45fb315420aee45625be2";
    static final String PROJECTOR = "1a3a895160aad17c1f52117a6ee4cea8e68988651ea5a33c5b990539e8eae81d";

    static final String VISION = "621c455376cb96a20891697deb9975c6fb47dd5ea98ed3ad1f3b7e8f24f0b1e6";
    static final String VISION_PROJECTOR = "c5c5b58d544a18da919172d2d0368090ea1a4a351b6feb7f8a326a264a5918ab";
    static final int VISION_CONTEXT = 4096;

    static File visionFile(File dir, String hash) {
        return new File(dir, "vision-" + hash + ".gguf");
    }

    static boolean visionReady(File dir) {
        return visionFile(dir, VISION).length() == 1_049_615_648L
                && visionFile(dir, VISION_PROJECTOR).length() == 203_031_872L;
    }

    // Optional USB staging. Never remove a file picked via the document provider.
    static void importVision(File dir, File stage) throws IOException {
        for (String hash : new String[]{VISION, VISION_PROJECTOR}) {
            File source = new File(stage, hash.equals(VISION)
                    ? "vision-import.part" : "vision-projector-import.part");
            if (!source.isFile() || visionFile(dir, hash).isFile()) continue;
            try (InputStream in = new java.io.FileInputStream(source)) {
                install(dir, in, hash);
            }
            source.delete();
        }
    }

    static File audioFile(File dir, String hash) {
        return new File(dir, "voice-" + hash + ".gguf");
    }

    static boolean voiceReady(File dir) {
        return audioFile(dir, AUDIO).length() == 1_099_626_016L
                && audioFile(dir, PROJECTOR).length() == 172_418_048L;
    }

    static void install(File dir, InputStream in) throws IOException {
        install(dir, in, SHA256);
    }

    static void install(File dir, InputStream in, String hash) throws IOException {
        long size;
        if (SHA256.equals(hash)) size = SIZE;
        else if (AUDIO.equals(hash)) size = 1_099_626_016L;
        else if (PROJECTOR.equals(hash)) size = 172_418_048L;
        else if (VISION.equals(hash)) size = 1_049_615_648L;
        else if (VISION_PROJECTOR.equals(hash)) size = 203_031_872L;
        else throw new IOException("Unknown model");
        File dest = SHA256.equals(hash) ? weights(dir) :
                VISION.equals(hash) || VISION_PROJECTOR.equals(hash) ? visionFile(dir, hash) : audioFile(dir, hash);
        MessageDigest sha;
        try {
            sha = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
        File temp = File.createTempFile("import-", ".part", dir);
        try {
            long total = 0;
            byte[] block = new byte[256 * 1024];
            try (FileOutputStream out = new FileOutputStream(temp)) {
                int n;
                while ((n = in.read(block)) != -1) {
                    total += n;
                    if (total > size || cancelled()) throw new IOException("Import interrupted");
                    sha.update(block, 0, n);
                    out.write(block, 0, n);
                }
                out.getFD().sync();
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : sha.digest()) hex.append(String.format("%02x", b & 255));
            if (total != size || !hash.contentEquals(hex)) throw new IOException("Wrong model");
            if (!temp.renameTo(dest)) throw new IOException("Cannot save model");
        } finally {
            temp.delete();
        }
    }

    private static String turn(String role, String text) {
        return "<|im_start|>" + role + "\n" + text.replace("<|", "< |") + "<|im_end|>\n";
    }

    // Text-only subset of the embedded LFM3 template, with thinking disabled.
    static String prompt(String user, String answer, String input) {
        return prompt(user, answer, input, null);
    }

    static String prompt(String user, String answer, String input, String[] photo) {
        String rules = SharedRules.CHAT;
        if (photo != null) {
            // The shared caption-only rule is for requests with no image reader.
            rules = rules.replace("For photos you only get the caption. No vision or live data.",
                    "Use the offline image report for photo questions. You have its text, not pixels. "
                    + "If a detail is missing, ask to reattach. No live data.");
        }
        String prefix = "<|startoftext|>" + turn("system", rules);
        // Preserve roles and order. A past caption is not part of the current request.
        if (photo != null) prefix += turn("user", photo[0]) + turn("assistant", "<think></think>" + photo[1]);
        if (!user.isEmpty() && !answer.isEmpty()) {
            prefix += turn("user", user) + turn("assistant", "<think></think>" + answer);
        }
        return prefix + turn("user", input) + "<|im_start|>assistant\n<think></think>";
    }

    static final int CONTEXT = 8192;

    interface Preview {
        void update(byte[] snapshot, int promptTokens, int generatedTokens, double tokensPerSecond);
    }

    static synchronized int chatTokens(File file, String[] messages) {
        if (messages.length == 0) return 0;
        if (file.length() != SIZE) return -1;
        System.loadLibrary("agentchat");
        byte[][] rows = new byte[messages.length][];
        for (int i = 0; i < rows.length; i++) rows[i] = messages[i].getBytes(StandardCharsets.UTF_8);
        return countChat(file.getAbsolutePath(), rows);
    }

    private static native int countChat(String path, byte[][] rows);

    static String reply(File file, String user, String answer, String input, Preview preview) {
        return reply(file, user, answer, input, null, preview);
    }

    static synchronized String reply(File file, String user, String answer, String input, String[] photo, Preview preview) {
        if (cancelled()) return null;
        if (file.length() != SIZE) return "Tap Add model and choose the LFM3 file to chat offline.";
        System.loadLibrary("agentchat");
        // Never drop part of the current question to make room for history.
        String previous = answer.replace("\n\n[Reply limit reached. Type “continue” for more.]", "");
        byte[] result;
        try {
            result = generate(file.getAbsolutePath(),
                    prompt(user, previous, input, photo).getBytes(StandardCharsets.UTF_8), 1024, preview);
        } catch (IllegalArgumentException tooLong) {
            if (user.isEmpty() || previous.isEmpty()) throw tooLong;
            if (photo == null && input.trim().equalsIgnoreCase("continue")) {
                // A full prior prompt may no longer fit together with its answer.
                user = "Continue the previous answer where it ended.";
            } else {
                user = "";
            }
            result = generate(file.getAbsolutePath(),
                    prompt(user, previous, input, photo).getBytes(StandardCharsets.UTF_8), 1024, preview);
        }
        return result == null ? null : new String(result, StandardCharsets.UTF_8);
    }

    private static boolean cancelled() {
        return Thread.currentThread().isInterrupted();
    }

    static String transcript(File dir, short[] pcm) {
        return transcript(dir, pcm, null);
    }

    static synchronized String transcript(File dir, short[] pcm, Preview preview) {
        if (!voiceReady(dir) || cancelled() || pcm.length < 4800 || pcm.length > 60 * 16000) return null;
        // Suppress silence before loading the model. Noise can still produce mistakes.
        int audible = 0;
        for (short sample : pcm) if (Math.abs((int) sample) > 220) audible++;
        if (audible < 160) return null;
        System.loadLibrary("agentchat");
        byte[] result = transcribe(audioFile(dir, AUDIO).getPath(), audioFile(dir, PROJECTOR).getPath(), pcm, preview);
        if (result == null || cancelled()) return null;
        String text = new String(result, StandardCharsets.UTF_8).trim();
        return text.isEmpty() || text.length() > 3500 ? null : text;
    }

    static String imagePrompt(String question) {
        // Only this wrapper contributes a media marker or turn delimiters.
        return "<|startoftext|>" + turn("user", "<__media__>\n"
                + question.replace("<__media__>", "< __media__>").replace('\0', ' '))
                + "<|im_start|>assistant\n<think></think>";
    }

    static synchronized String vision(File dir, int[] pixels, int width, int height,
                                      String question, Preview preview) {
        if (cancelled() || pixels == null || !visionReady(dir)) return null;
        System.loadLibrary("agentchat");
        byte[] result = see(visionFile(dir, VISION).getPath(), visionFile(dir, VISION_PROJECTOR).getPath(),
                pixels, width, height, imagePrompt(question).getBytes(StandardCharsets.UTF_8), preview);
        if (result == null || cancelled()) return null;
        String text = new String(result, StandardCharsets.UTF_8).trim();
        return text.isEmpty() ? null : text;
    }

    private static native byte[] see(String model, String projector, int[] pixels, int width, int height,
                                     byte[] prompt, Preview preview);

    private static native byte[] transcribe(String model, String projector, short[] pcm, Preview preview);

    static native byte[] generate(String path, byte[] prompt, int limit, Preview preview);
}
