package id.dot.launcher;

import java.text.Normalizer;
import java.util.*;

/**
 * Pre-normalized per-app search; no Android dependencies. Lower scores rank first: exact name,
 * nickname (wa, ig), prefix, Indonesian/English synonym, substring, initials, word parts, package, typo.
 */
final class SearchIndex {
    private final String label, pkg, initials, compact, camelInitials;
    private final String[] words, parts;
    private static final Map<String,String> NICKNAMES=new HashMap<>();
    private static final List<String[]> SYNONYMS=new ArrayList<>();
    static {
        String[] nicks={"wa","whatsapp","ig","instagram","fb","facebook","yt","youtube","tt","tiktok","gm","gmail","tele","telegram","tw","twitter","gmaps","maps","ytm","youtube music","tokped","tokopedia"};
        for(int i=0;i<nicks.length;i+=2)NICKNAMES.put(nicks[i],nicks[i+1]);
        String[] groups={"kamera camera","galeri gallery foto photos album","pesan messages messaging sms","telepon telpon phone dialer","setelan pengaturan settings setting","jam clock alarm","kalender calendar","peta maps","musik music","catatan notes memo","berkas file files","kontak contacts","kalkulator calculator","cuaca weather","toko store market","internet browser chrome","surel email mail gmail","perekam recorder","senter flashlight","unduhan downloads download","kompas compass","penerjemah translate translator","keamanan security","tema themes"};
        for(String group:groups)SYNONYMS.add(group.split(" "));
    }
    SearchIndex(String label, String pkg) {
        this.label = normalize(label);
        this.pkg = normalize(pkg);
        words = this.label.split(" +");
        StringBuilder b = new StringBuilder();
        for (String w : words) if (!w.isEmpty()) b.append(w.charAt(0));
        initials = b.toString();
        compact = squash(this.label);
        // "WhatsApp" also reads as "whats app", so "wa" and "app" find it.
        String split = normalize((label == null ? "" : label).replaceAll("(?<=\\p{Ll})(?=\\p{Lu})", " ").replaceAll("[^\\p{L}\\p{M}\\p{N}]+", " "));
        parts = split.split(" +");
        StringBuilder c = new StringBuilder();
        for (String w : parts) if (!w.isEmpty()) c.append(w.charAt(0));
        camelInitials = c.toString();
    }
    private static String squash(String s){
        StringBuilder b=new StringBuilder(s.length());
        for(int i=0;i<s.length();i++){char ch=s.charAt(i);if(Character.isLetterOrDigit(ch)||Character.isSurrogate(ch))b.append(ch);}
        return b.toString();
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

    int score(Query q) { return score(q, 4); }
    /**
     * score() with typo tolerance from typoFrom letters a token (one edit, two from eight letters); 0 turns the typo
     * path off. The Drawer uses 4; Settings search uses 5 for titles and none for keywords.
     */
    int score(Query q, int typoFrom) {
        if (q.empty()) return 0;
        int best = direct(q);
        if (q.tokens.length == 1) {
            String nickname = NICKNAMES.get(q.text);
            if (nickname != null && compact.startsWith(squash(nickname))) best = better(best, 5);
            if (synonym(q.text)) best = better(best, 15);
        }
        if (best >= 0 || typoFrom <= 0) return best;
        int typos = typos(q, typoFrom);
        return typos < 0 ? -1 : 60 + typos;
    }
    private static int better(int current, int candidate) { return current < 0 ? candidate : Math.min(current, candidate); }

    private int direct(Query q) {
        if (label.equals(q.text)) return 0;
        String joined = squash(q.text);
        if (!joined.isEmpty() && compact.equals(joined)) return 1;
        if (label.startsWith(q.text)) return 10;
        if (joined.length() > 1 && compact.startsWith(joined)) return 11;
        if (label.contains(q.text)) return 20;
        if (joined.length() > 2 && compact.contains(joined)) return 21;
        if (q.tokens.length == 1 && (initials.length() > 1 && initials.equals(q.text)
                || camelInitials.length() > 1 && camelInitials.equals(q.text))) return 25;
        int score = 30;
        for (String token : q.tokens) {
            if (startsWord(words, token) || startsWord(parts, token)) continue;
            if (label.contains(token)) score = Math.max(score, 40);
            else if (pkg.contains(token)) score = 50;
            else return -1;
        }
        return score;
    }
    private static boolean startsWord(String[] list, String token) {
        for (String word : list) if (word.startsWith(token)) return true;
        return false;
    }
    /** True when the query (3+ letters, or a whole word) names a synonym of a word in the label. */
    private boolean synonym(String text) {
        for (String[] group : SYNONYMS) {
            boolean named = false;
            for (String term : group) if (term.equals(text) || text.length() >= 3 && term.startsWith(text)) { named = true; break; }
            if (!named) continue;
            for (String term : group) for (String word : words) if (word.equals(term)) return true;
        }
        return false;
    }
    /** Total edits when every token nearly matches the start of a word, or -1. Tokens shorter than from stay strict. */
    private int typos(Query q, int from) {
        int total = 0;
        for (String token : q.tokens) {
            int allowed = token.length() >= Math.max(8, from) ? 2 : token.length() >= from ? 1 : 0;
            int best = startsWord(words, token) ? 0 : allowed + 1;
            if (best > 0 && allowed > 0) {
                best = Math.min(best, prefixDistance(compact, token));
                for (String word : words) best = Math.min(best, prefixDistance(word, token));
                for (String word : parts) best = Math.min(best, prefixDistance(word, token));
            }
            if (best > allowed) return -1;
            total += best;
        }
        return total;
    }
    /** Edit distance (with adjacent swaps) from token to the closest prefix of word; first letters must agree. */
    static int prefixDistance(String word, String token) {
        if (word.isEmpty() || token.isEmpty() || word.charAt(0) != token.charAt(0) || token.length() > 40) return 99;
        int columns = Math.min(word.length(), token.length() + 2);
        int[] before = new int[columns + 1], previous = new int[columns + 1], current = new int[columns + 1];
        for (int j = 0; j <= columns; j++) previous[j] = j;
        for (int i = 1; i <= token.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= columns; j++) {
                int cost = token.charAt(i - 1) == word.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
                if (i > 1 && j > 1 && token.charAt(i - 1) == word.charAt(j - 2) && token.charAt(i - 2) == word.charAt(j - 1))
                    current[j] = Math.min(current[j], before[j - 2] + 1);
            }
            int[] swap = before; before = previous; previous = current; current = swap;
        }
        int best = 99;
        for (int j = 0; j <= columns; j++) best = Math.min(best, previous[j]);
        return best;
    }
}
