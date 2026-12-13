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
            case "signal": return new String[]{"Signal", "org.thoughtcrime.securesms"};
            case "whatsapp": return new String[]{"WhatsApp", "com.whatsapp"};
            case "fdroid":
            case "f-droid": return new String[]{"F-Droid", "org.fdroid.fdroid"};
            case "tarkh": return new String[]{"Tarkh", "dev.quanta.quanta_app"};
            default: return null;
        }
    }

    // Only a direct user command can invoke a tool. History and generated text are inert.
    static String reply(Context app, String user, String answer, String input) {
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
                return "I can chat offline, read the battery and open Signal, WhatsApp, F-Droid " +
                        "or Tarkh. Say Install F-Droid to reach its official website.";
            default:
                return LocalModel.reply(LocalModel.weights(app.getFilesDir()), user, answer, input);
        }
    }
}
