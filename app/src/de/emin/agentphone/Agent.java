package de.emin.agentphone;

import android.content.Context;
import android.os.BatteryManager;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Agent {
    private static String normalize(String input) {
        return input.trim().toLowerCase(Locale.ROOT).replaceFirst("[?!.]+$", "");
    }

    // LFM3 can print its tool template even when no tools are supplied. Never dispatch it.
    private static final Pattern CONTROL = Pattern.compile(
            "(?i)<(/?)(tool_calls?|tool_response|tool_result|tools|additional_tools|function_call|function|parameter|think)"
                    + "(?=[\\s=>/]|$)[^<>]*+>?");

    static String visibleReply(String raw, boolean streaming) {
        if (raw == null || raw.indexOf('<') < 0) return raw;
        Matcher tags = CONTROL.matcher(raw);
        StringBuilder visible = new StringBuilder();
        String hidden = null;
        boolean call = false;
        int pos = 0;
        while (tags.find()) {
            boolean closing = !tags.group(1).isEmpty();
            String name = tags.group(2);
            if (hidden == null) {
                visible.append(raw, pos, tags.start());
                if (!closing && !tags.group().endsWith("/>")) hidden = name;
                if (!name.equalsIgnoreCase("think")) call = true;
            } else if (closing && hidden.equalsIgnoreCase(name)) {
                hidden = null;
            }
            pos = tags.end();
        }
        if (hidden == null) {
            int end = raw.length(), last = raw.lastIndexOf('<');
            // A cumulative snapshot may stop halfway through a tag. Hold only that suffix.
            if (streaming && last >= pos && !tags.region(last, end).lookingAt() && tags.hitEnd())
                end = last;
            visible.append(raw, pos, end);
        }
        String text = visible.toString().trim();
        if (streaming) return text;
        if (call) {
            String notice = raw.toLowerCase(Locale.ROOT).contains("browser")
                    ? "Nothing ran. Type “Open Brave” to open the browser."
                    : "No action was taken.";
            if (text.matches("(?s)```\\w*\\s*```")) text = "";
            return text.isEmpty() ? notice : text + "\n\n" + notice;
        }
        return text.isEmpty() ? "No visible answer. Try again." : text;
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
        // Answer capability questions locally. A URL in chat is not a connected service.
        if (question.matches("(?:(?:do you have|can you list) (?:a list of )?(?:your )?tools,? and )?"
                + "(?:can|could|do) you (?:search|browse) (?:the )?(?:web|internet)(?: for example)?"))
            return "I can’t search the web here. Type “Open Brave” to browse. I can also take notes and set reminders by text.";
        if (question.matches("kannst du (?:im internet suchen|das (?:web|internet) durchsuchen)"))
            return "Ich kann hier nicht im Web suchen. Tippe „Open Brave“, um den Browser zu öffnen.";
        if (question.matches("(?:(?:can|could|would) you )?(?:please )?(?:install|connect|enable|add) "
                + "(?:(?:a|an|the|this|that|another|new|external) ){0,3}tools?(?: please)?")
                || question.matches("(?:can|could|do) you (?:use|access|connect to|install) (?:the )?"
                + "(?:https?://)?[a-z0-9.-]+\\.[a-z]{2,}(?:/\\S*)?(?: tool)?(?: please)?"))
            return "I can’t connect or install external tools here. Don’t share private details.";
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
