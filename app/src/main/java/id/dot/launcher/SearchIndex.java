package id.dot.launcher;

import java.text.Normalizer;
import java.util.Locale;

/** Pre-normalized per-app search; no Android dependencies. */
final class SearchIndex {
    private final String label, pkg, initials;
    private final String[] words;
    SearchIndex(String label, String pkg) {
        this.label = normalize(label);
        this.pkg = normalize(pkg);
        words = this.label.split(" +");
        StringBuilder b = new StringBuilder();
        for (String w : words) if (!w.isEmpty()) b.append(w.charAt(0));
        initials = b.toString();
    }

    static String normalize(String s) {
        String lower = Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFKD)
                .toLowerCase(Locale.ROOT);
        StringBuilder b = new StringBuilder(lower.length());
        boolean space = true;
        for (int offset = 0; offset < lower.length();) {
            int c = lower.codePointAt(offset); offset += Character.charCount(c);
            int type = Character.getType(c);
            if (type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK
                    || type == Character.ENCLOSING_MARK) continue;
            if (Character.isWhitespace(c) || Character.isSpaceChar(c)) {
                if (!space) b.append(' ');
                space = true;
            } else {
                b.appendCodePoint(c); space = false;
            }
        }
        if (space && b.length() > 0) b.setLength(b.length() - 1);
        return b.toString();
    }

    static final class Query {
        final String text;
        final String[] tokens;
        Query(String s) {
            text = normalize(s);
            tokens = text.isEmpty() ? new String[0] : text.split(" +");
        }
        boolean empty() { return tokens.length == 0; }
    }

    // Score bands avoid package matches displacing exact label matches.
    int score(Query q) {
        if (q.empty()) return 0;
        if (label.equals(q.text)) return 0;
        if (label.startsWith(q.text)) return 10;
        if (label.contains(q.text)) return 20;
        if (q.tokens.length == 1 && initials.length() > 1 && initials.equals(q.text)) return 25;
        int score = 30;
        for (String token : q.tokens) {
            boolean wordPrefix = false;
            for (String word : words) if (word.startsWith(token)) { wordPrefix = true; break; }
            if (wordPrefix) continue;
            if (label.contains(token)) score = Math.max(score, 40);
            else if (pkg.contains(token)) score = 50;
            else return -1;
        }
        return score;
    }
}
