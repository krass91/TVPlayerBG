package com.tvplayerbg.app.util;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TimeUtil {
    private static final Pattern XMLTV = Pattern.compile("^(\\d{14})(?:\\s*([+-])(\\d{2})(\\d{2}))?$");

    private TimeUtil() {
    }

    public static String clock(long millis) {
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(millis));
    }

    public static String clockWithSeconds(long millis) {
        return new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date(millis));
    }

    public static String date(long millis) {
        return new SimpleDateFormat("dd MMM", Locale.getDefault()).format(new Date(millis));
    }

    public static String fullDate(long millis) {
        return new SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(new Date(millis));
    }

    public static String dateTime(long millis) {
        return new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(new Date(millis));
    }

    public static String duration(long millis) {
        long total = Math.max(0, millis) / 1000L;
        long h = total / 3600;
        long m = (total % 3600) / 60;
        if (h > 0) return String.format(Locale.getDefault(), "%d:%02d", h, m);
        return String.format(Locale.getDefault(), "%d min", m);
    }

    public static String durationClock(long millis) {
        long total = Math.max(0, millis) / 1000L;
        long h = total / 3600;
        long m = (total % 3600) / 60;
        long s = total % 60;
        if (h > 0) return String.format(Locale.getDefault(), "%d:%02d:%02d", h, m, s);
        return String.format(Locale.getDefault(), "%02d:%02d", m, s);
    }

    public static long startOfDay(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    public static long addDays(long millis, int days) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        c.add(Calendar.DAY_OF_MONTH, days);
        return c.getTimeInMillis();
    }

    public static String dayLabel(long millis) {
        long today = startOfDay(System.currentTimeMillis());
        long day = startOfDay(millis);
        long diff = Math.round((day - today) / 86400000.0);
        if (diff == 0) return "TODAY";
        if (diff == -1) return "YESTERDAY";
        if (diff == 1) return "TOMORROW";
        return new SimpleDateFormat("EEE dd/MM", Locale.getDefault()).format(new Date(millis));
    }

    public static long parseXmltv(String value) {
        if (value == null) return 0;
        Matcher m = XMLTV.matcher(value.trim());
        if (!m.matches()) return 0;
        try {
            String base = m.group(1);
            SimpleDateFormat f = new SimpleDateFormat("yyyyMMddHHmmss", Locale.US);
            f.setLenient(false);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date date = f.parse(base);
            if (date == null) return 0;
            long millis = date.getTime();
            if (m.group(2) != null) {
                int hours = Integer.parseInt(m.group(3));
                int minutes = Integer.parseInt(m.group(4));
                if (hours > 14 || minutes > 59) return 0;
                long offset = (hours * 60L + minutes) * 60000L;
                millis -= m.group(2).equals("+") ? offset : -offset;
            }
            return millis;
        } catch (Exception e) {
            return 0;
        }
    }

    public static long epochSeconds(String value) {
        if (value == null || value.trim().isEmpty()) return 0;
        try {
            long n = Long.parseLong(value.trim());
            if (n > 1000000000000L) n /= 1000L;
            return n * 1000L;
        } catch (Exception e) {
            return 0;
        }
    }

    public static long parseEpochAny(Object value) {
        if (value == null) return 0;
        String s = String.valueOf(value).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) return 0;
        try {
            double d = Double.parseDouble(s);
            long n = (long) d;
            if (n > 1000000000000L) return n;
            return n * 1000L;
        } catch (Exception ignored) {
        }
        long parsed = parseXmltv(s);
        if (parsed > 0) return parsed;
        String[] formats = {"yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd", "dd.MM.yyyy HH:mm:ss", "dd.MM.yyyy"};
        for (String fmt : formats) {
            try {
                SimpleDateFormat f = new SimpleDateFormat(fmt, Locale.US);
                Date d = f.parse(s);
                if (d != null) return d.getTime();
            } catch (Exception ignored) {
            }
        }
        return 0;
    }
}
