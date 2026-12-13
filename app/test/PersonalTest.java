package de.emin.agentphone;

import android.content.Context;
import android.content.SharedPreferences;

public final class PersonalTest {
    private static final String TEST_PREFS = "personal_test_notes";

    public static void run(Context context) {
        if (context == null) throw new AssertionError("No context");
        SharedPreferences store = context.getSharedPreferences(TEST_PREFS, Context.MODE_PRIVATE);
        store.edit().clear().commit();
        try {
            exercise(context, store);
        } finally {
            store.edit().clear().commit();
        }
    }

    private static void exercise(Context context, SharedPreferences store) {
        Fake clock = new Fake();

        // Ordinary chat and near misses must fall through to the model.
        for (String ordinary : new String[]{"What is the capital of France?", "hi",
                "remember the milk", "I will remember this: buy milk", "Recall the Alamo",
                "forget it", "remind me tomorrow", "please /remember this: buy milk", "/unknown"}) {
            if (Personal.reply(context, store, clock, ordinary) != null)
                throw new AssertionError("Handled ordinary text: " + ordinary);
        }
        if (clock.starts != 0) throw new AssertionError("Ordinary text reached Clock");

        must(Personal.reply(context, store, clock, "/recall"), "No saved notes yet", "empty recall");
        must(Personal.reply(context, store, clock, "/forget"), "Usage", "empty forget");
        must(Personal.reply(context, store, clock, "/forget all"), "No saved notes", "empty forget all");
        must(Personal.reply(context, store, clock, "/remember"), "Usage", "empty remember");
        must(Personal.reply(context, store, clock, "remember this:"), "Usage", "empty prefix");
        must(Personal.reply(context, store, clock, "remember this: " + repeat('x', 241)), "too long", "byte limit");
        must(Personal.reply(context, store, clock, "remember this: one\ntwo"), "one line", "multi-line note");
        if (store.getInt(Personal.KEY_COUNT, 0) != 0) throw new AssertionError("Rejected input was stored");

        must(Personal.reply(context, store, clock, "remember this: I prefer the aisle seat"),
                "Noted. 1 note", "English save");
        must(Personal.reply(context, store, clock, "Remember this: I prefer the aisle seat"),
                "Already noted. 1 note", "duplicate save");
        if (store.getInt(Personal.KEY_COUNT, 0) != 1) throw new AssertionError("Duplicate note stored");
        must(Personal.reply(context, store, clock, "recall: aisle"), "I prefer the aisle seat", "English recall");
        must(Personal.reply(context, store, clock, "/recall"), "1 note:", "list recall");
        must(Personal.reply(context, store, clock, "/recall window"), "No note matches", "missed recall");

        must(Personal.reply(context, store, clock, "merk dir: Ich sitze gern am Gang"),
                "Gemerkt. 2 Notizen", "German save");
        must(Personal.reply(context, store, clock, "erinnere dich: Gang"), "Ich sitze gern am Gang", "German recall");
        must(Personal.reply(context, store, clock, "/vergiss Gang"), "Gelöscht. 1 Notiz", "German forget");
        if (store.getInt(Personal.KEY_COUNT, 0) != 1) throw new AssertionError("German forget removed the wrong note");

        must(Personal.reply(context, store, clock, "/forget aisle"), "Deleted 1 note. No notes left", "English forget");
        if (store.getInt(Personal.KEY_COUNT, 0) != 0) throw new AssertionError("Forget left a note behind");

        for (int i = 1; i <= Personal.MAX_NOTES; i++) {
            String added = Personal.reply(context, store, clock, "/remember cap " + i);
            if (added == null || !added.contains("Noted")) throw new AssertionError("Save " + i + ": " + added);
        }
        must(Personal.reply(context, store, clock, "/remember cap overflow"), "Notes full (50)", "bounded store");
        if (store.getInt(Personal.KEY_COUNT, 0) != Personal.MAX_NOTES)
            throw new AssertionError("Store grew past the limit");
        String list = Personal.reply(context, store, clock, "/recall");
        if (list == null || !list.startsWith("50 notes:")) throw new AssertionError("Full list: " + list);
        String many = Personal.reply(context, store, clock, "/recall cap 4");
        must(many, "11 matches:", "many matches");
        must(many, "… and 6 more.", "bounded matches");
        must(Personal.reply(context, store, clock, "/forget cap 4"), "Multiple matches", "ambiguous forget");
        must(Personal.reply(context, store, clock, "/forget all"), "confirm", "confirm clear");
        if (store.getInt(Personal.KEY_COUNT, 0) != 50) throw new AssertionError("Confirmation bypassed");
        must(Personal.reply(context, store, clock, "/forget all confirm"), "All notes deleted", "clear all");
        if (store.getInt(Personal.KEY_COUNT, 0) != 0) throw new AssertionError("Clear all left notes");

        clock.reset();
        String single = Personal.reply(context, store, clock, "/remind 10 Check the oven");
        must(single, "10 min", "minutes reply");
        must(single, "Check the oven", "minutes text");
        must(single, "cancel 7", "cancel syntax");
        if (clock.starts != 1 || clock.seconds != 600 || !"Check the oven".equals(clock.text))
            throw new AssertionError("Minutes were parsed wrong: " + clock.seconds + " / " + clock.text);

        clock.reset();
        must(Personal.reply(context, store, clock, "/remind 1m 1 Check the oven"), "1 min", "Pi syntax reply");
        if (clock.starts != 1 || clock.seconds != 60 || !"Check the oven".equals(clock.text))
            throw new AssertionError("Pi syntax was parsed wrong: " + clock.seconds + " / " + clock.text);

        clock.reset();
        must(Personal.reply(context, store, clock, "/remind 2h Review"), "120 min", "hours reply");
        if (clock.starts != 1 || clock.seconds != 7200) throw new AssertionError("Hours were parsed wrong");

        clock.reset();
        must(Personal.reply(context, store, clock, "/remind 5m 3 Water plants"), "5 min × 3",
                "repeat honesty");
        if (clock.starts != 1 || clock.seconds != 300 || clock.count != 3) throw new AssertionError("Repeat reminder was misrouted");

        clock.reset();
        must(Personal.reply(context, store, clock, "/remind 1m 31 Tea"), "Repeat count is 1-30", "repeat limit");
        if (clock.starts != 0) throw new AssertionError("Rejected repeat reached Clock");

        clock.reset();
        must(Personal.reply(context, store, clock, "/remind 100d Renew"), "99 days", "long reminder");
        if (clock.starts != 0) throw new AssertionError("Out-of-range reminder reached Clock");

        clock.reset();
        must(Personal.reply(context, store, clock, "/remind 0 Nope"), "at least one minute", "zero reminder");
        if (clock.starts != 0) throw new AssertionError("Zero reminder reached Clock");

        clock.reset();
        must(Personal.reply(context, store, clock, "/remind"), "Usage", "bare remind");
        must(Personal.reply(context, store, clock, "/remind 10"), "Usage", "textless remind");
        must(Personal.reply(context, store, clock, "/remind cancel abc"), "Usage", "bad cancel");
        if (clock.starts != 0) throw new AssertionError("Usage text reached Clock");

        clock.reset();
        clock.available = false;
        must(Personal.reply(context, store, clock, "/remind 1m Tea"), "Nothing scheduled", "no notifications");

        must(Personal.reply(context, store, clock, "merk dir: Testnotiz"), "Gemerkt. 1 Notiz", "late save");
        must(Personal.reply(context, store, clock, "/vergiss alles bestätigen"), "Alle Notizen gelöscht", "German clear all");
        if (store.getInt(Personal.KEY_COUNT, 0) != 0)
            throw new AssertionError("German clear all left notes");

        if ("agent_chat".equals(Personal.PREFS)) throw new AssertionError("Notes share the chat store");
    }

    private static String must(String reply, String part, String label) {
        if (reply == null || !reply.contains(part))
            throw new AssertionError(label + ": " + reply);
        return reply;
    }

    private static String repeat(char c, int count) {
        StringBuilder text = new StringBuilder(count);
        for (int i = 0; i < count; i++) text.append(c);
        return text.toString();
    }

    private static final class Fake implements Personal.Timer {
        int starts, count;
        long seconds = -1;
        String text;
        boolean available = true;

        @Override
        public int start(Context app, long seconds, int count, String text) {
            this.count = count;
            starts++;
            this.seconds = seconds;
            this.text = text;
            return available ? 7 : 0;
        }

        void reset() {
            starts = 0;
            seconds = -1;
            text = null;
        }
    }
}
