package de.emin.agentphone;

import android.content.Context;
import android.content.SharedPreferences;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Only explicit typed commands reach this private note store and reminder scheduler. */
final class Personal {
    static final String PREFS = "agent_notes";
    static final String KEY_COUNT = "count";
    static final int MAX_NOTES = 50;

    private static final String KEY_NOTE = "note.";
    private static final int MAX_NOTE_BYTES = 240, MAX_SHOWN = 5, MAX_INPUT = 32768,
            MAX_REMIND_CHARS = 1000;
    private static final long MAX_SECONDS = 99L * 86400;

    // Pi syntax "/remind 1h 3 Call Sam" and the shorter "/remind 10 Call Sam".
    private static final Pattern WITH_UNIT =
            Pattern.compile("^(\\d{1,4})([mhd])(?:\\s+(\\d{1,2}))?\\s+(\\S[^\\r\\n]*)$");
    private static final Pattern MINUTES_ONLY = Pattern.compile("^(\\d{1,4})\\s+(\\S[^\\r\\n]*)$");

    interface Timer {
        int start(Context app, long seconds, int count, String text);
    }

    static String reply(Context app, String input) {
        return reply(app, app.getSharedPreferences(PREFS, Context.MODE_PRIVATE), Reminder::schedule, input);
    }

    // Package-private for tests: explicit store and scheduler, so real notes stay untouched.
    static String reply(Context app, SharedPreferences store, Timer timer, String input) {
        if (store == null || timer == null || input == null) return null;
        String text = input.trim();
        if (text.isEmpty() || text.length() > MAX_INPUT) return null;

        String rest;
        if ((rest = after(text, "remember this:")) != null) return remember(store, rest, false);
        if ((rest = after(text, "merk dir:")) != null) return remember(store, rest, true);
        if ((rest = after(text, "recall:")) != null) return recall(store, rest, false);
        if ((rest = after(text, "erinnere dich:")) != null) return recall(store, rest, true);
        if (text.charAt(0) != '/') return null;

        String[] parts = text.split("\\s+", 2);
        String command = parts[0].toLowerCase(Locale.ROOT);
        rest = parts.length > 1 ? parts[1].trim() : "";
        switch (command) {
            case "/remember": return remember(store, rest, false);
            case "/recall": return recall(store, rest, false);
            case "/forget": return forget(store, rest, false);
            case "/vergiss": return forget(store, rest, true);
            case "/remind": return remind(app, timer, rest);
            default: return null;
        }
    }

    private static String after(String text, String prefix) {
        return text.regionMatches(true, 0, prefix, 0, prefix.length())
                ? text.substring(prefix.length()).trim() : null;
    }

    private static synchronized String remember(SharedPreferences store, String text, boolean german) {
        if (text.isEmpty()) return german ? "Nutze: merk dir: <Text> (eine Zeile, 240 Bytes)."
                : "Usage: remember this: <text> (one line, 240 bytes).";
        if (text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0)
            return german ? "Notizen sind eine Zeile." : "Notes are one line.";
        if (text.getBytes(StandardCharsets.UTF_8).length > MAX_NOTE_BYTES)
            return german ? "Notiz zu lang (max. 240 Bytes)." : "Note is too long (240 bytes max).";
        List<String> notes = read(store);
        for (String note : notes) {
            if (note.equals(text))
                return (german ? "Schon gemerkt. " : "Already noted. ") + count(notes.size(), german) + ".";
        }
        if (notes.size() >= MAX_NOTES)
            return german ? "Notizen voll (50). Lösche eine mit /vergiss <Wort>."
                    : "Notes full (50). Forget one with /forget <word>.";
        notes.add(text);
        write(store, notes);
        return (german ? "Gemerkt. " : "Noted. ") + count(notes.size(), german) + ".";
    }

    private static synchronized String recall(SharedPreferences store, String term, boolean german) {
        List<String> notes = read(store);
        if (notes.isEmpty()) return german ? "Noch keine Notizen." : "No saved notes yet.";
        if (term.isEmpty()) {
            int from = Math.max(0, notes.size() - MAX_SHOWN);
            StringBuilder out = new StringBuilder(count(notes.size(), german)).append(":");
            for (int i = from; i < notes.size(); i++)
                out.append('\n').append(i - from + 1).append(". ").append(notes.get(i));
            if (from > 0)
                out.append('\n').append(german ? "… und " + from + " ältere." : "… and " + from + " older.");
            return out.toString();
        }
        String needle = term.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String note : notes) {
            if (note.toLowerCase(Locale.ROOT).contains(needle)) matches.add(note);
        }
        if (matches.isEmpty())
            return (german ? "Keine Notiz passt zu \"" : "No note matches \"") + term + "\".";
        StringBuilder out = new StringBuilder();
        out.append(german ? matches.size() + " Treffer:" :
                matches.size() + (matches.size() == 1 ? " match:" : " matches:"));
        int shown = Math.min(matches.size(), MAX_SHOWN);
        for (int i = 0; i < shown; i++) out.append('\n').append(i + 1).append(". ").append(matches.get(i));
        if (matches.size() > shown)
            out.append('\n').append(german ? "… und " + (matches.size() - shown) + " weitere."
                    : "… and " + (matches.size() - shown) + " more.");
        return out.toString();
    }

    private static synchronized String forget(SharedPreferences store, String term, boolean german) {
        if (term.isEmpty())
            return german ? "Nutze: /vergiss <Wort> oder /vergiss alles."
                    : "Usage: /forget <word> or /forget all.";
        List<String> notes = read(store);
        if (notes.isEmpty()) return german ? "Keine Notizen gespeichert." : "No saved notes.";
        if (term.equalsIgnoreCase("all") || term.equalsIgnoreCase("alle")
                || term.equalsIgnoreCase("alles")) {
            return german ? "Alle löschen: /vergiss alles bestätigen" : "To delete all notes: /forget all confirm";
        }
        if (term.equalsIgnoreCase("all confirm") || term.equalsIgnoreCase("alles bestätigen")) {
            write(store, new ArrayList<String>());
            return german ? "Alle Notizen gelöscht." : "All notes deleted.";
        }
        String needle = term.toLowerCase(Locale.ROOT);
        int before = notes.size();
        for (int i = notes.size() - 1; i >= 0; i--) {
            if (notes.get(i).toLowerCase(Locale.ROOT).contains(needle)) notes.remove(i);
        }
        int removed = before - notes.size();
        if (removed == 0)
            return (german ? "Keine Notiz passt zu \"" : "No note matches \"") + term + "\".";
        if (removed > 1) return german ? "Mehrere Treffer. Nutze einen genaueren Begriff."
                : "Multiple matches. Use a more specific term.";
        write(store, notes);
        if (german) return notes.isEmpty() ? "Alle passenden Notizen gelöscht."
                : "Gelöscht. " + count(notes.size(), true) + " übrig.";
        return notes.isEmpty() ? "Deleted " + count(removed, false) + ". No notes left."
                : "Deleted " + count(removed, false) + ". " + count(notes.size(), false) + " left.";
    }

    private static String remind(Context app, Timer timer, String argument) {
        if (argument.isEmpty())
            return "Usage: /remind 10 Check the oven or /remind 1m 1 Check the oven.";
        String first = argument.split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        if (first.equals("cancel")) {
            if (!argument.matches("(?i)cancel +#?[1-9][0-9]{0,8}")) return "Usage: /remind cancel <number>.";
            int id = Integer.parseInt(argument.replaceAll("[^0-9]", ""));
            return Reminder.cancel(app, id) ? "Cancelled reminder #" + id + "." : "No pending reminder #" + id + ".";
        }

        long seconds;
        int sends = 1;
        String text;
        Matcher unit = WITH_UNIT.matcher(argument);
        Matcher minutes = MINUTES_ONLY.matcher(argument);
        if (unit.matches()) {
            long amount = Long.parseLong(unit.group(1));
            String kind = unit.group(2);
            seconds = amount * (kind.equals("m") ? 60 : kind.equals("h") ? 3600 : 86400);
            if (unit.group(3) != null) sends = Integer.parseInt(unit.group(3));
            text = unit.group(4).trim();
        } else if (minutes.matches()) {
            seconds = Long.parseLong(minutes.group(1)) * 60;
            text = minutes.group(2).trim();
        } else {
            return "Usage: /remind 10 Check the oven or /remind 1m 1 Check the oven.";
        }
        if (seconds < 60) return "Reminders need at least one minute.";
        if (seconds > MAX_SECONDS) return "Reminders support up to 99 days.";
        if (text.length() > MAX_REMIND_CHARS) return "Reminder text is limited to 1000 characters.";
        if (sends < 1 || sends > 30) return "Repeat count is 1-30: /remind 1h 3 Call Sam.";
        try {
            int id = timer.start(app, seconds, sends, text);
            if (id == 0) return "Allow notifications first. Nothing scheduled.";
            return "Reminder #" + id + ": " + text + " · " + (seconds / 60) + " min" +
                    (sends > 1 ? " × " + sends : "") +
                    ". Android may delay it. Reboot cancels it. Stop: /remind cancel " + id;
        } catch (RuntimeException unavailable) {
            return "Android couldn’t schedule this reminder.";
        }
    }

    private static String count(int notes, boolean german) {
        if (german) return notes + (notes == 1 ? " Notiz" : " Notizen");
        return notes + (notes == 1 ? " note" : " notes");
    }

    private static List<String> read(SharedPreferences store) {
        int count = Math.max(0, Math.min(MAX_NOTES, store.getInt(KEY_COUNT, 0)));
        List<String> notes = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String note = store.getString(KEY_NOTE + i, null);
            if (note != null && !note.isEmpty()) notes.add(note);
        }
        return notes;
    }

    private static void write(SharedPreferences store, List<String> notes) {
        SharedPreferences.Editor editor = store.edit();
        for (int i = 0; i < MAX_NOTES; i++) {
            if (i < notes.size()) editor.putString(KEY_NOTE + i, notes.get(i));
            else editor.remove(KEY_NOTE + i);
        }
        editor.putInt(KEY_COUNT, notes.size()).apply();
    }
}
