package de.emin.agentphone;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.*;

/** Minimal Markdown styling for finalized assistant replies. */
final class Markdown {
    private static final int CODE_BG = 0x22808080;

    static CharSequence render(String source) {
        String text = source == null ? "" : source.replace("\r\n", "\n").replace('\r', '\n');
        SpannableStringBuilder out = new SpannableStringBuilder();
        int i = 0, n = text.length(), codeStart = -1;
        while (i < n) {
            int e = text.indexOf('\n', i);
            if (e < 0) e = n;
            String line = text.substring(i, e);
            String trimmed = line.trim();
            if (trimmed.startsWith("```") && trimmed.indexOf("```", 3) < 0) {
                if (codeStart < 0) codeStart = out.length();
                else { codeStyle(out, codeStart); codeStart = -1; }
                i = e + 1;
                continue;
            }
            if (codeStart >= 0) out.append(line); else appendLine(out, line);
            if (e < n) out.append('\n');
            i = e + 1;
        }
        if (codeStart >= 0) codeStyle(out, codeStart);
        return out;
    }

    private static void appendLine(SpannableStringBuilder out, String line) {
        int h = 0;
        while (h < line.length() && h < 6 && line.charAt(h) == '#') h++;
        if (h > 0 && (h == line.length() || line.charAt(h) == ' ')) {
            String body = line.substring(h);
            if (body.startsWith(" ")) body = body.substring(1);
            int from = out.length();
            inline(body, out, 0);
            int to = out.length();
            if (to > from) {
                out.setSpan(new StyleSpan(Typeface.BOLD), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new RelativeSizeSpan(h == 1 ? 1.3f : h == 2 ? 1.18f : 1.08f),
                        from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            return;
        }
        int b = 0;
        while (b < line.length() && (line.charAt(b) == ' ' || line.charAt(b) == '\t')) b++;
        if (b + 1 < line.length() && "-*+•".indexOf(line.charAt(b)) >= 0 && line.charAt(b + 1) == ' ') {
            out.append(line, 0, b).append("• ");
            inline(line.substring(b + 2), out, 0);
        } else {
            inline(line, out, 0);
        }
    }

    // Underscores are deliberately inert so names like snake_case survive.
    private static void inline(String s, SpannableStringBuilder out, int depth) {
        if (depth > 8) { out.append(s); return; }
        int i = 0, n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (c == '`') {
                int width = s.startsWith("```", i) ? 3 : 1;
                int j = s.indexOf(width == 3 ? "```" : "`", i + width);
                if (j > i + width) {
                    int from = out.length();
                    out.append(s, i + width, j);
                    codeStyle(out, from);
                    i = j + width;
                    continue;
                }
            } else if (c == '*') {
                boolean bold = i + 1 < n && s.charAt(i + 1) == '*';
                int open = i + (bold ? 2 : 1);
                int j = s.indexOf(bold ? "**" : "*", open);
                if (j > open && !Character.isWhitespace(s.charAt(open))
                        && !Character.isWhitespace(s.charAt(j - 1))) {
                    int from = out.length();
                    inline(s.substring(open, j), out, depth + 1);
                    int to = out.length();
                    if (to > from) {
                        out.setSpan(new StyleSpan(bold ? Typeface.BOLD : Typeface.ITALIC),
                                from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    i = j + (bold ? 2 : 1); continue;
                }
            }
            int start = i++;
            while (i < n && s.charAt(i) != '*' && s.charAt(i) != '`') i++;
            out.append(s, start, i);
        }
    }

    private static void codeStyle(SpannableStringBuilder out, int from) {
        int to = out.length(); if (to <= from) return;
        out.setSpan(new TypefaceSpan(Typeface.MONOSPACE), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        out.setSpan(new BackgroundColorSpan(CODE_BG), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
}
