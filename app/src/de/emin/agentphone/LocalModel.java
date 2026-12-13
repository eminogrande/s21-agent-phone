package de.emin.agentphone;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** One pinned, private LFM3 model. No daemon or network client. */
final class LocalModel {
    private static final String SHA256 = "b22df65673b54ed326f18f74826d76f3b65dadc237ffd6306cd52be04544827d";
    private static final long SIZE = 1_132_208_000L;

    static File weights(File dir) {
        return new File(dir, "lfm3-" + SHA256 + ".gguf");
    }

    static void install(File dir, InputStream in) throws IOException {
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
                    if (total > SIZE || cancelled()) throw new IOException("Import interrupted");
                    sha.update(block, 0, n);
                    out.write(block, 0, n);
                }
                out.getFD().sync();
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : sha.digest()) hex.append(String.format("%02x", b & 255));
            if (total != SIZE || !SHA256.contentEquals(hex)) throw new IOException("Wrong model");
            if (!temp.renameTo(weights(dir))) throw new IOException("Cannot save model");
        } finally {
            temp.delete();
        }
    }

    private static String turn(String role, String text) {
        return "<|im_start|>" + role + "\n" + text.replace("<|", "< |") + "<|im_end|>\n";
    }

    // Text-only subset of the embedded LFM3 template, with thinking disabled.
    static String prompt(String user, String answer, String input) {
        String prefix = "<|startoftext|>" + turn("system",
                "You are a concise offline phone assistant. Reply in the user's language. " +
                "You cannot perform actions. Never claim to have changed anything.");
        if (!user.isEmpty() && !answer.isEmpty()) {
            prefix += turn("user", user) + turn("assistant", "<think></think>" + answer);
        }
        return prefix + turn("user", input) + "<|im_start|>assistant\n<think></think>";
    }

    static final int CONTEXT = 8192;

    interface Preview {
        void update(byte[] snapshot, int promptTokens, int generatedTokens, double tokensPerSecond);
    }

    static int chatTokens(File file, String[] messages) {
        if (messages.length == 0) return 0;
        if (file.length() != SIZE) return -1;
        System.loadLibrary("agentchat");
        byte[][] rows = new byte[messages.length][];
        for (int i = 0; i < rows.length; i++) rows[i] = messages[i].getBytes(StandardCharsets.UTF_8);
        return countChat(file.getAbsolutePath(), rows);
    }

    private static native int countChat(String path, byte[][] rows);

    static synchronized String reply(File file, String user, String answer, String input, Preview preview) {
        if (cancelled()) return null;
        if (file.length() != SIZE) return "Tap Add model and choose the LFM3 file to chat offline.";
        System.loadLibrary("agentchat");
        // Never drop part of the current question to make room for history.
        String previous = answer.replace("\n\n[Reply limit reached. Type “continue” for more.]", "");
        byte[] result;
        try {
            result = generate(file.getAbsolutePath(),
                    prompt(user, previous, input).getBytes(StandardCharsets.UTF_8), 1024, preview);
        } catch (IllegalArgumentException tooLong) {
            if (user.isEmpty() || previous.isEmpty()) throw tooLong;
            if (input.trim().equalsIgnoreCase("continue")) {
                // A full prior prompt may no longer fit together with its answer.
                user = "Continue the previous answer where it ended.";
            } else {
                user = "";
            }
            result = generate(file.getAbsolutePath(),
                    prompt(user, previous, input).getBytes(StandardCharsets.UTF_8), 1024, preview);
        }
        return result == null ? null : new String(result, StandardCharsets.UTF_8);
    }

    private static boolean cancelled() {
        return Thread.currentThread().isInterrupted();
    }

    static native byte[] generate(String path, byte[] prompt, int limit, Preview preview);
}
