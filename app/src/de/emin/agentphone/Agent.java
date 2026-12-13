package de.emin.agentphone;

import android.content.Context;
import android.os.BatteryManager;
import java.util.Locale;

final class Agent {
    private static String normalize(String input) {
        return input.trim().toLowerCase(Locale.ROOT).replaceFirst("[?!.]+$", "");
    }

    static String[] launchTarget(String input) {
        String request = normalize(input);
        if (request.startsWith("open ")) request = request.substring(5);
        switch (request) {
            case "browser":
            case "brave": return new String[]{"Brave", "com.brave.browser"};
            case "app store": return new String[]{"App Store", "app.grapheneos.apps"};
            case "signal": return new String[]{"Signal", "org.thoughtcrime.securesms"};
            case "whatsapp": return new String[]{"WhatsApp", "com.whatsapp"};
            case "fdroid":
            case "f-droid": return new String[]{"F-Droid", "org.fdroid.fdroid"};
            case "tarkh": return new String[]{"Tarkh", "dev.quanta.quanta_app"};
            default: return null;
        }
    }

    // Only a direct user command can invoke a tool. History and generated text are inert.
    static String reply(Context app, String user, String answer, String input, LocalModel.Preview preview) {
        String request = normalize(input);
        switch (request) {
            case "battery":
            case "battery level":
            case "show my battery":
            case "what's my battery level":
            case "akku":
            case "akkustand":
                BatteryManager battery = app.getSystemService(BatteryManager.class);
                int level = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                if (level < 0 || level > 100) return "Battery level unavailable.";
                return "Battery: " + level + "%" + (battery.isCharging() ? " · charging" : "");
            case "what can you do":
            case "help":
                return "I can chat offline, read the battery and open Brave, Signal, WhatsApp, " +
                        "App Store, F-Droid or Tarkh. Tap the mic to record and again to send. Use ■ for a draft. " +
                        "Tap + for text, PDF text, offline audio or image previews. Type “Remember this: tea”, " +
                        "“Recall: tea” or “/remind 10 Check the oven”. Voice drafts are chat only.";
            default:
                return chat(app, user, answer, input, preview);
        }
    }

    static String chat(Context app, String user, String answer, String input, LocalModel.Preview preview) {
        String question = normalize(input).replaceAll("\\s+", " ");
        // Only intercept direct capability checks, not discussions of photography.
        boolean image = question.matches(".*\\b(?:images?|photos?|pictures?|screenshots?)\\b.*");
        if (image && (question.matches("(?:hey,? )?can you (?:actually )?(?:see|read|view|understand|process(?: and understand)?|analy[sz]e) (?:the |this |my |a )?(?:images?|photos?|pictures?|screenshots?)(?: i (?:just )?sen[dt] you(?: on [a-z]+)?)?")
                || question.endsWith("can you see it")
                || question.matches("what (?:does|do|can) .{1,100} (?:in|on) (?:this|the|my) \\w+(?: say)?"))) {
            return "I can only read text or captions you paste here, not images.";
        }
        if (question.matches("kannst du (?:eigentlich )?(?:das |mein |meine |die )?(?:bild(?:er)?|fotos?|screenshots?) (?:hier )?(?:sehen|anschauen|erkennen|lesen|analysieren)(?:, die ich dir hier schicke)?")) {
            return "Ich kann nur den Text zum Bild lesen, nicht das Bild sehen.";
        }
        if (question.matches("(?:check|open|show|read) (?:the |my )?.{0,80}private repo(?:sitory)?(?:[. ].*)?")) {
            return "I can’t access private repositories. Paste the text here and I can review it.";
        }
        return LocalModel.reply(LocalModel.weights(app.getFilesDir()), user, answer, input, preview);
    }
}
