package com.tvplayerbg.app.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

public final class TextUtil {
    private static final Pattern QUALITY = Pattern.compile("(?i)(?:\\s|[._-])(?:fullhd|fhd|uhd|4k|hd|sd|vip|raw|hevc|h265|h264)(?=$|\\s|[._-])");
    private static final Pattern NON_ALNUM = Pattern.compile("[^\\p{L}\\p{N}]");
    private static final Pattern COUNTRY_PREFIX = Pattern.compile("(?i)^(?:gr|greece|greek|bg|bulgaria|bulgarian|ru|russia|uk|ukraine|arab|arabic|il|israel|hebrew)\\s*[|:_-]\\s*");

    private TextUtil() {
    }

    public static String clean(String value) {
        if (value == null) return "";
        return value.replace('\u0000', ' ').trim();
    }

    public static String emptyTo(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    public static String initials(String name) {
        if (name == null) return "?";
        String s = name.trim();
        if (s.isEmpty()) return "?";
        String[] parts = s.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length && sb.length() < 2; i++) {
            if (!parts[i].isEmpty()) sb.append(Character.toUpperCase(parts[i].charAt(0)));
        }
        return sb.length() == 0 ? "?" : sb.toString();
    }

    public static String normalize(String text) {
        String value = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        value = COUNTRY_PREFIX.matcher(value).replaceFirst("");
        value = QUALITY.matcher(value).replaceAll(" ");
        value = value.replaceAll("\\.gr$", "");
        value = Normalizer.normalize(value, Normalizer.Form.NFKD).replaceAll("\\p{M}+", "");
        return NON_ALNUM.matcher(value).replaceAll("");
    }

    public static String regionalKey(String text) {
        return normalize(text);
    }

    public static String canonical(String text) {
        String n = normalize(text);
        if (n.startsWith("novasports")) {
            String suffix = n.substring(10);
            if (suffix.equals("premierleague") || suffix.equals("premier")) suffix = "pl";
            if (suffix.matches("(?:[1-6]|[12]league|extra[1-4]|pl|prime|start|news)")) {
                return "novasports" + suffix;
            }
        }
        if (n.matches("(?:cosmotesport|magentasport)s?[1-9]")) {
            return n.replace("sports", "sport");
        }
        return n;
    }

    public static String safeFileName(String value) {
        String s = value == null ? "recording" : value;
        s = s.replaceAll("[\\\\/:*?\"<>|\\r\\n]+", "_").trim();
        if (s.isEmpty()) s = "recording";
        if (s.length() > 90) s = s.substring(0, 90);
        return s;
    }

    public static String ellipsize(String value, int max) {
        if (value == null) return "";
        if (value.length() <= max) return value;
        return value.substring(0, Math.max(0, max - 1)) + "…";
    }
}
