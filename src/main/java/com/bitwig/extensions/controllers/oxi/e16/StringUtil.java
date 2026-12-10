package com.bitwig.extensions.controllers.oxi.e16;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StringUtil {
    
    private static final char[] SPECIALS = {
        'ä', 'ü', 'ö', 'Ä', 'Ü', 'Ö', 'ß', 'é', 'è', 'ê', 'â', 'á', 'à', //
        'û', 'ú', 'ù', 'ô', 'ó', 'ò'
    };
    private static final String[] REPLACE = {
        "a", "u", "o", "A", "U", "O", "ss", "e", "e", "e", "a", "a", "a", //
        "u", "u", "u", "o", "o", "o"
    };
    
    public static String toAsciiDisplayFill(final String name, final int len) {
        final StringBuilder b = new StringBuilder();
        for (int i = 0; i < name.length() && b.length() < len; i++) {
            final char c = name.charAt(i);
            if (c < 128) {
                b.append(c);
            } else {
                final int replacement = getReplace(c);
                if (replacement >= 0) {
                    b.append(REPLACE[replacement]);
                }
            }
        }
        return b.toString();
    }
    
    
    public static String toAsciiDisplay(final String name, final int maxLen) {
        final StringBuilder b = new StringBuilder();
        for (int i = 0; i < name.length() && b.length() < maxLen; i++) {
            final char c = name.charAt(i);
            //            if (c == 32) {
            //                continue;
            //            }
            if (c < 128) {
                b.append(c);
            } else {
                final int replacement = getReplace(c);
                if (replacement >= 0) {
                    b.append(REPLACE[replacement]);
                }
            }
        }
        return b.toString();
    }
    
    private static int getReplace(final char c) {
        for (int i = 0; i < SPECIALS.length; i++) {
            if (c == SPECIALS[i]) {
                return i;
            }
        }
        return -1;
    }
    
    private static final Pattern SHORTEN_PATTERN = Pattern.compile(
        "(?i)[\\s._\\-]*(pt\\.?|part|vol\\.?|volume|ep\\.?|episode|no\\.?)?[\\s._\\-]*(\\d+|i{1,3}|iv|vi{0,"
            + "3}|ix)\\s*$");
    
    
    public static String shorten(String input, int n) {
        if (input == null || input.isEmpty() || input.length() <= n) {
            return input;
        }
        
        // --- Extract trailing number suffix (e.g. "Part 2", "Vol.3", "III", " 12") ---
        String base = input;
        String suffix = "";
        
        Matcher m = SHORTEN_PATTERN.matcher(input);

        if (m.find()) {
            suffix = m.group().trim();          // e.g. "Part 2" or "3"
            base = input.substring(0, m.start()).trim();
        }
        
        // Helper: fit base+suffix within n, compressing base if needed
        // We'll call this inline at each stage
        
        // Stage 1: Remove spaces from base
        String s1 = base.replaceAll("\\s+", "");
        if (fits(s1, suffix, n)) {
            return compose(s1, suffix);
        }
        if (overlap(s1, suffix, n) <= 3) {
            return compose(truncate(s1, n, suffix), suffix);
        }
        
        // Stage 2: Remove lowercase vowels (keep first char)
        String s2 = s1.isEmpty() ? "" : s1.charAt(0) + s1.substring(1).replaceAll("[aeiou]", "");
        if (fits(s2, suffix, n)) {
            return compose(s2, suffix);
        }
        if (overlap(s2, suffix, n) <= 3) {
            return compose(truncate(s2, n, suffix), suffix);
        }
        
        // Stage 3: CamelCase initials from original multi-word base
        String[] words = base.trim().split("[\\s_\\-]+");
        if (words.length > 1) {
            StringBuilder camel = new StringBuilder();
            for (String w : words) {
                if (!w.isEmpty()) {
                    camel.append(Character.toUpperCase(w.charAt(0)));
                }
            }
            String s3 = camel.toString();
            if (fits(s3, suffix, n)) {
                return compose(s3, suffix);
            }
            if (overlap(s3, suffix, n) <= 3) {
                return compose(truncate(s3, n, suffix), suffix);
            }
        }
        
        // Stage 4: Consonant skeleton of base (first char + all uppercase + consonants)
        String s4 = consonantSkeleton(base);
        if (fits(s4, suffix, n)) {
            return compose(s4, suffix);
        }
        if (overlap(s4, suffix, n) <= 3) {
            return compose(truncate(s4, n, suffix), suffix);
        }
        
        // Stage 5: Hard truncate — suffix takes priority, base gets remaining room
        return compose(truncate(s1, n, suffix), suffix);
    }
    
    // --- Helpers ---
    
    private static boolean fits(String base, String suffix, int n) {
        return compose(base, suffix).length() <= n;
    }
    
    private static int overlap(String base, String suffix, int n) {
        return compose(base, suffix).length() - n;
    }
    
    private static String compose(String base, String suffix) {
        return suffix.isEmpty() ? base : base + suffix;
    }
    
    /**
     * Truncates base so that base+suffix fits within n
     */
    private static String truncate(String base, int n, String suffix) {
        int room = n - suffix.length();
        if (room <= 0) {
            return suffix.substring(0, n); // suffix alone too long — hard cut
        }
        return base.substring(0, Math.min(room, base.length()));
    }
    
    /**
     * Keeps first char, all uppercase letters, and consonants; drops lowercase vowels
     */
    private static String consonantSkeleton(String s) {
        if (s.isEmpty()) {
            return s;
        }
        String vowels = "aeiouAEIOU";
        StringBuilder sb = new StringBuilder();
        sb.append(s.charAt(0));
        for (int i = 1; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isUpperCase(c) || Character.isDigit(c) || (Character.isLetter(c)
                && vowels.indexOf(c) == -1)) {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
