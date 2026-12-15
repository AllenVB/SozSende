package com.prova.scoring;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Turkish cardinal and ordinal number words. Pure, no locale lookups. */
public final class NumberToWords {

    private static final String[] ONES = {"", "bir", "iki", "üç", "dört", "beş", "altı", "yedi", "sekiz", "dokuz"};
    private static final String[] TENS = {"", "on", "yirmi", "otuz", "kırk", "elli", "altmış", "yetmiş", "seksen",
            "doksan"};
    private static final String[] SCALES = {"", "bin", "milyon", "milyar", "trilyon"};

    private static final Map<String, String> ORDINALS = Map.ofEntries(
            Map.entry("sıfır", "sıfırıncı"), Map.entry("bir", "birinci"), Map.entry("iki", "ikinci"),
            Map.entry("üç", "üçüncü"), Map.entry("dört", "dördüncü"), Map.entry("beş", "beşinci"),
            Map.entry("altı", "altıncı"), Map.entry("yedi", "yedinci"), Map.entry("sekiz", "sekizinci"),
            Map.entry("dokuz", "dokuzuncu"), Map.entry("on", "onuncu"), Map.entry("yirmi", "yirminci"),
            Map.entry("otuz", "otuzuncu"), Map.entry("kırk", "kırkıncı"), Map.entry("elli", "ellinci"),
            Map.entry("altmış", "altmışıncı"), Map.entry("yetmiş", "yetmişinci"), Map.entry("seksen", "sekseninci"),
            Map.entry("doksan", "doksanıncı"), Map.entry("yüz", "yüzüncü"), Map.entry("bin", "bininci"),
            Map.entry("milyon", "milyonuncu"), Map.entry("milyar", "milyarıncı"), Map.entry("trilyon", "trilyonuncu"));

    private NumberToWords() {
    }

    /** Cardinal words for a non-negative integer, e.g. 2024 → [iki, bin, yirmi, dört]. */
    public static List<String> cardinal(long value) {
        if (value < 0) {
            List<String> words = new ArrayList<>();
            words.add("eksi");
            words.addAll(cardinal(-value));
            return words;
        }
        if (value == 0) {
            return List.of("sıfır");
        }
        List<List<String>> groups = new ArrayList<>();
        long rest = value;
        int scale = 0;
        while (rest > 0) {
            int group = (int) (rest % 1000);
            if (group != 0) {
                List<String> words = new ArrayList<>(threeDigits(group));
                if (scale > 0) {
                    // Turkish says "bin", not "bir bin"; other scales keep "bir milyon".
                    if (scale == 1 && group == 1) {
                        words.clear();
                    }
                    words.add(SCALES[scale]);
                }
                groups.addFirst(words);
            }
            rest /= 1000;
            scale++;
        }
        List<String> result = new ArrayList<>();
        groups.forEach(result::addAll);
        return result;
    }

    /** Ordinal words, e.g. 3 → [üçüncü], 21 → [yirmi, birinci]. */
    public static List<String> ordinal(long value) {
        List<String> words = new ArrayList<>(cardinal(value));
        String last = words.removeLast();
        words.add(ORDINALS.getOrDefault(last, last));
        return words;
    }

    private static List<String> threeDigits(int n) {
        List<String> words = new ArrayList<>();
        int hundreds = n / 100;
        int tens = (n / 10) % 10;
        int ones = n % 10;
        if (hundreds > 0) {
            if (hundreds > 1) {
                words.add(ONES[hundreds]);
            }
            words.add("yüz");
        }
        if (tens > 0) {
            words.add(TENS[tens]);
        }
        if (ones > 0) {
            words.add(ONES[ones]);
        }
        return words;
    }
}
