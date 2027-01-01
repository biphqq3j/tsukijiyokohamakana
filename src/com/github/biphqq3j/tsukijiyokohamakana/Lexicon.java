package com.github.biphqq3j.tsukijiyokohamakana;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** Read-only after publication. Exact matches, then a short phrase, then literal forms. */
final class Lexicon {
    private final Map<String, List<String>> words = new HashMap<>();
    private int longest;

    void read(InputStream in) throws IOException {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"))) {
            for (String line; (line = r.readLine()) != null;) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] items = line.split(" ");
                if (items.length < 2) throw new IOException("Missing entry");
                List<String> values = words.get(items[0]);
                if (values == null) {
                    values = new ArrayList<>();
                    words.put(items[0], values);
                }
                for (int i = 1; i < items.length; i++) {
                    if (!items[i].isEmpty() && !values.contains(items[i])) values.add(items[i]);
                }
                longest = Math.max(longest, items[0].length());
            }
        }
    }

    String suggestion(String reading) {
        List<String> values = words.get(reading);
        return values == null ? "" : values.get(0);
    }

    List<String> candidates(String reading) {
        LinkedHashSet<String> results = new LinkedHashSet<>();
        List<String> exact = words.get(reading);
        if (exact != null) results.addAll(exact);
        if (reading.length() >= 3 && exact == null) {
            String candidate = phrase(reading);
            if (!candidate.equals(reading)) results.add(candidate);
        }
        StringBuilder katakana = new StringBuilder();
        for (char c : reading.toCharArray()) {
            katakana.append(c >= 'ぁ' && c <= 'ゖ' ? (char) (c + 96) : c);
        }
        results.add(katakana.toString());
        results.add(reading);
        return new ArrayList<>(results);
    }

    // Keep particles and unknown text literal. Reward longer dictionary matches.
    private String phrase(String input) {
        int n = input.length();
        int[] score = new int[n + 1];
        String[] best = new String[n + 1];
        best[n] = "";
        for (int i = n - 1; i >= 0; i--) {
            score[i] = score[i + 1];
            best[i] = input.charAt(i) + best[i + 1];
            for (int j = i + 2; j <= Math.min(n, i + longest); j++) {
                String part = input.substring(i, j);
                List<String> found = words.get(part);
                int weight = (j - i) * 3 - 2 + score[j];
                if (found != null && weight > score[i]) {
                    best[i] = found.get(0) + best[j];
                    score[i] = weight;
                }
            }
        }
        return best[0];
    }
}
