package com.ab25cq.plotter;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class NumberText {
    private static final Pattern NUMBER = Pattern.compile(
            "(?<![\\p{L}\\p{N}.,+\\-])[+\\-]?(?:(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)"
                    + "(?:\\.[0-9]+)?|\\.[0-9]+)(?![0-9.,+\\-]|[eE][+\\-]?[0-9])");
    private static final Pattern SIGN_SPACING = Pattern.compile("(?<=[+\\-])\\p{Zs}+(?=[0-9.])");

    private NumberText() {}

    static List<String> findValues(String text) {
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFKC).replace('\u2212', '-');
        Matcher matches = NUMBER.matcher(SIGN_SPACING.matcher(normalized).replaceAll(""));
        List<String> values = new ArrayList<>();
        while (matches.find()) {
            values.add(matches.group().replace(",", ""));
        }
        return values;
    }
}
