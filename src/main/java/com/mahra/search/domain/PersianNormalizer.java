package com.mahra.search.domain;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Makes Persian, Arabic and Latin text comparable: unifies look-alike letters (ي/ی, ك/ک, ة/ه, أإآ/ا), removes
 * diacritics, tatweel and zero-width joiners (so "می‌خواهم" equals "میخواهم"), converts all digit systems to ASCII,
 * lower-cases Latin and turns every other character into a space. Applied to indexed text and to queries alike.
 */
public final class PersianNormalizer {
    private PersianNormalizer() {}

    public static String normalize(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String s = Normalizer.normalize(input, Normalizer.Form.NFKC);
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\u200C', '\u200D', '\u0640' -> { /* ZWNJ, ZWJ, tatweel: dropped */ }
                case '\u064A', '\u0649', '\u0626' -> sb.append('\u06CC');           // ي ى ئ -> ی
                case '\u0643' -> sb.append('\u06A9');                               // ك -> ک
                case '\u0629', '\u06C0' -> sb.append('\u0647');                     // ة ۀ -> ه
                case '\u0623', '\u0625', '\u0622', '\u0671' -> sb.append('\u0627'); // أ إ آ ٱ -> ا
                case '\u0624' -> sb.append('\u0648');                               // ؤ -> و
                default -> {
                    if ((c >= '\u064B' && c <= '\u065F') || c == '\u0670') {
                        break; // Arabic diacritics
                    }
                    if (Character.isDigit(c)) {
                        sb.append((char) ('0' + Character.digit(c, 10)));
                    } else if (Character.isLetter(c)) {
                        sb.append(Character.toLowerCase(c));
                    } else {
                        sb.append(' ');
                    }
                }
            }
        }
        return sb.toString().trim().replaceAll("\\s+", " ");
    }

    /** Normalized words of the text; safe to embed in a tsquery because they contain only letters and digits. */
    public static String[] tokens(String input) {
        String n = normalize(input);
        return n.isEmpty() ? new String[0] : n.split(" ");
    }

    static String lower(String s) {
        return s.toLowerCase(Locale.ROOT);
    }
}
