package com.prova.jobposting;

import java.util.regex.Pattern;

/**
 * Takes contact and identity details out of a CV before it leaves the server; questions do not need them. Pure.
 * It works by shape and label, so a name or a free-form address can remain; the app says so.
 */
final class PersonalDetails {

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    /** Whole lines such as "Doğum tarihi: 01.02.1995". */
    private static final Pattern LABELLED = Pattern.compile(
            "^[^\\p{L}\\n]*(?:ad[ıi]?(?: |-)?(?:soyad[ıi]?)?|isim|adres(?:i|im)?|ikamet|do[ğg]um (?:tarihi|yeri)|ya[şs]"
                    + "|medeni (?:hali|hal|durumu|durum)|cinsiyet|uyruk|askerlik(?: durumu)?|din|kan grubu"
                    + "|sa[ğg]l[ıi]k durumu|t\\.?c\\.?(?: kimlik)?(?: no)?|telefon|tel|gsm|cep|e-?posta|e-?mail)"
                    + "\\s*[:：].*$", FLAGS | Pattern.MULTILINE);
    private static final Pattern EMAIL = Pattern.compile("[\\p{L}\\p{N}._%+-]+@[\\p{L}\\p{N}.-]+\\.\\p{L}{2,}");
    private static final Pattern LINK = Pattern.compile(
            "(?:https?://|www\\.)\\S+|(?:[a-z]{2,3}\\.)?(?:linkedin|github|instagram|facebook|twitter|x)\\.com/\\S+", FLAGS);
    private static final Pattern NATIONAL_ID = Pattern.compile("(?<!\\d)[1-9]\\d{10}(?!\\d)");
    private static final Pattern FOREIGN_PHONE = Pattern.compile("\\+\\d[\\d ().-]{7,18}\\d");
    /** 3-3-2-2 digits with an area code, so year ranges such as 2019-2021 stay. */
    private static final Pattern PHONE = Pattern.compile(
            "(?<!\\d)(?:0[ .-]?)?\\(?0?[2-5]\\d{2}\\)?[ .-]?\\d{3}[ .-]?\\d{2}[ .-]?\\d{2}(?!\\d)");

    private PersonalDetails() {
    }

    static String remove(String text) {
        String out = text;
        for (Pattern p : new Pattern[] {LABELLED, EMAIL, LINK, NATIONAL_ID, FOREIGN_PHONE, PHONE}) {
            out = p.matcher(out).replaceAll(" ");
        }
        return out.strip();
    }

    static boolean present(String text) {
        for (Pattern p : new Pattern[] {EMAIL, LINK, NATIONAL_ID, FOREIGN_PHONE, PHONE}) {
            if (p.matcher(text).find()) {
                return true;
            }
        }
        return false;
    }
}
