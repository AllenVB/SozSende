package com.prova.scoring;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turkish text normalisation for alignment and syllable counting (SPEC 4.2).
 * Lower-cases with Turkish rules (I→ı, İ→i), strips punctuation, folds circumflex vowels and spells
 * numbers out, so that "2024'te" and "iki bin yirmi dörtte" compare equal.
 */
public final class TurkishText {

    public static final Locale TURKISH = Locale.forLanguageTag("tr");

    private static final Pattern THOUSANDS = Pattern.compile("^\\d{1,3}(\\.\\d{3})+$");
    private static final Pattern DECIMAL = Pattern.compile("^(\\d+),(\\d+)$");
    private static final Pattern NUMBER_WITH_SUFFIX = Pattern.compile("^(\\d+)([a-zçğıöşü]*)$");
    private static final Pattern PERCENT = Pattern.compile("^%(\\d+)$");
    private static final String SENTENCE_PUNCTUATION = ".,;:!?…";
    private static final String VOWELS = "aeıioöuüâîû";

    /** One spoken word after normalisation. */
    public record Token(String text, boolean followedByPunctuation) {
    }

    private TurkishText() {
    }

    public static String lower(String text) {
        return text.toLowerCase(TURKISH);
    }

    /** Tokenises and normalises text; punctuation is remembered on the preceding token. */
    public static List<Token> tokenize(String text) {
        List<Token> tokens = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return tokens;
        }
        String[] pieces = text.replace('-', ' ').replace('–', ' ').replace('—', ' ').trim().split("\\s+");
        for (int i = 0; i < pieces.length; i++) {
            String stripped = stripQuotes(lower(pieces[i]));
            boolean punctuated = endsWithPunctuation(stripped);
            String core = trimPunctuation(stripped).replace("'", "").replace("’", "");
            if (core.isEmpty()) {
                markLastPunctuated(tokens, punctuated);
                continue;
            }
            String next = i + 1 < pieces.length ? stripQuotes(pieces[i + 1]) : null;
            // "2. sırada" is an ordinal; "saat 5." at the end of a sentence is not.
            boolean ordinalDot = stripped.endsWith(".") && core.chars().allMatch(Character::isDigit)
                    && next != null && !next.isEmpty() && Character.isLowerCase(next.codePointAt(0));
            List<String> words = expand(core, ordinalDot);
            for (int w = 0; w < words.size(); w++) {
                String cleaned = clean(words.get(w));
                if (cleaned.isEmpty()) {
                    continue;
                }
                boolean last = w == words.size() - 1;
                tokens.add(new Token(cleaned, last && punctuated && !ordinalDot));
            }
        }
        return tokens;
    }

    /** Normalised words only. */
    public static List<String> words(String text) {
        return tokenize(text).stream().map(Token::text).toList();
    }

    /** Syllable count = vowel count of the normalised text (SPEC 4.2 tempo). */
    public static int syllables(String text) {
        int count = 0;
        for (String word : words(text)) {
            count += vowelCount(word);
        }
        return count;
    }

    public static int vowelCount(String word) {
        int count = 0;
        for (int i = 0; i < word.length(); i++) {
            if (VOWELS.indexOf(word.charAt(i)) >= 0) {
                count++;
            }
        }
        return count;
    }

    private static List<String> expand(String core, boolean ordinal) {
        Matcher percent = PERCENT.matcher(core);
        if (percent.matches()) {
            List<String> words = new ArrayList<>();
            words.add("yüzde");
            words.addAll(NumberToWords.cardinal(Long.parseLong(percent.group(1))));
            return words;
        }
        if (THOUSANDS.matcher(core).matches()) {
            return NumberToWords.cardinal(Long.parseLong(core.replace(".", "")));
        }
        Matcher decimal = DECIMAL.matcher(core);
        if (decimal.matches()) {
            List<String> words = new ArrayList<>(NumberToWords.cardinal(Long.parseLong(decimal.group(1))));
            words.add("virgül");
            words.addAll(NumberToWords.cardinal(Long.parseLong(decimal.group(2))));
            return words;
        }
        Matcher number = NUMBER_WITH_SUFFIX.matcher(core);
        if (number.matches() && number.group(1).length() <= 15) {
            long value = Long.parseLong(number.group(1));
            String suffix = number.group(2);
            List<String> words = new ArrayList<>(ordinal && suffix.isEmpty() ? NumberToWords.ordinal(value) : NumberToWords.cardinal(value));
            if (!suffix.isEmpty()) {
                words.add(words.removeLast() + suffix);
            }
            return words;
        }
        return List.of(core);
    }

    private static void markLastPunctuated(List<Token> tokens, boolean punctuated) {
        if (punctuated && !tokens.isEmpty()) {
            Token last = tokens.removeLast();
            tokens.add(new Token(last.text(), true));
        }
    }

    private static String stripQuotes(String raw) {
        return raw.replaceAll("^[\"“”«»(\\[]+", "").replaceAll("[\"“”«»)\\]]+$", "");
    }

    private static boolean endsWithPunctuation(String s) {
        return !s.isEmpty() && SENTENCE_PUNCTUATION.indexOf(s.charAt(s.length() - 1)) >= 0;
    }

    private static String trimPunctuation(String s) {
        int start = 0;
        int end = s.length();
        while (start < end && isPunctuation(s.charAt(start))) {
            start++;
        }
        while (end > start && isPunctuation(s.charAt(end - 1))) {
            end--;
        }
        return s.substring(start, end);
    }

    private static boolean isPunctuation(char c) {
        return SENTENCE_PUNCTUATION.indexOf(c) >= 0 || "\"'“”‘’«»()[]{}".indexOf(c) >= 0;
    }

    private static String clean(String word) {
        StringBuilder sb = new StringBuilder(word.length());
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            switch (c) {
                case 'â' -> sb.append('a');
                case 'î' -> sb.append('i');
                case 'û' -> sb.append('u');
                default -> {
                    if (Character.isLetter(c)) {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}
