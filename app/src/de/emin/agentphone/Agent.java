package de.emin.agentphone;

import android.content.Context;
import android.os.BatteryManager;
import java.util.Locale;

final class Agent {
    // Only a direct user command can invoke a tool. History and generated text are inert.
    static String reply(Context app, String user, String answer, String input) {
        String request = input.trim().toLowerCase(Locale.ROOT).replaceFirst("[?!.]+$", "");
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
                return "I can chat offline, read the battery and help you choose a Home app. " +
                        "Ask for F-Droid to open its official website.";
            default:
                return LocalModel.reply(LocalModel.weights(app.getFilesDir()), user, answer, input);
        }
    }
}
