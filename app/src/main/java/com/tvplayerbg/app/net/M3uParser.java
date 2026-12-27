package com.tvplayerbg.app.net;

import com.tvplayerbg.app.model.Category;
import com.tvplayerbg.app.model.Channel;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parser for extended M3U / M3U8 playlists. */
public final class M3uParser {
    public static class Result {
        public final List<Channel> channels = new ArrayList<>();
        public final List<Category> categories = new ArrayList<>();
        public String error;
    }

    private static final Pattern ATTR = Pattern.compile("([A-Za-z0-9_.-]+)=\"([^\"]*)\"");
    private static final Pattern URL = Pattern.compile("^(https?|rtsp|rtmp|udp|rtp|file)://", Pattern.CASE_INSENSITIVE);

    private M3uParser() {
    }

    public static Result parse(byte[] bytes) {
        if (bytes != null && bytes.length > 2 && (bytes[0] & 0xff) == 0x1f && (bytes[1] & 0xff) == 0x8b) {
            try (java.util.zip.GZIPInputStream in = new java.util.zip.GZIPInputStream(new java.io.ByteArrayInputStream(bytes))) {
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[32768];
                int n;
                while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
                bytes = out.toByteArray();
            } catch (Exception e) {
                Result result = new Result();
                result.error = "playlist_gzip_failed";
                return result;
            }
        }
        String text = decode(bytes);
        return parse(text);
    }

    public static Result parse(String text) {
        Result result = new Result();
        if (text == null) {
            result.error = "empty_playlist";
            return result;
        }
        text = text.replace("\uFEFF", "").replace("\r\n", "\n").replace('\r', '\n');
        String[] lines = text.split("\n", -1);
        String pendingName = null;
        Map<String, String> pending = new LinkedHashMap<>();
        String pendingGroup = null;
        Set<String> seen = new LinkedHashSet<>();
        boolean hls = text.contains("#EXT-X-TARGETDURATION") || text.contains("#EXT-X-STREAM-INF");
        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#EXTINF:")) {
                String body = line.substring("#EXTINF:".length());
                int comma = commaOutsideQuotes(body);
                String meta = comma >= 0 ? body.substring(0, comma) : body;
                String title = comma >= 0 ? body.substring(comma + 1).trim() : "";
                pending.clear();
                Matcher m = ATTR.matcher(meta);
                while (m.find()) pending.put(m.group(1).toLowerCase(Locale.US), m.group(2));
                pendingName = !title.isEmpty() ? title : pending.get("tvg-name");
                if (pendingName == null || pendingName.isEmpty()) pendingName = "Channel";
            } else if (line.startsWith("#EXTGRP:")) {
                pendingGroup = line.substring("#EXTGRP:".length()).trim();
            } else if (line.startsWith("#EXT-X-")) {
                // HLS manifest markers are not channel entries.
            } else if (line.startsWith("#")) {
                // KODIPROP, EXTVLCOPT, VLC options and comments.
            } else {
                String url = line;
                if (!URL.matcher(url).find()) continue;
                if (pendingName == null) continue;
                Channel channel = new Channel();
                channel.url = url;
                channel.name = pendingName;
                channel.tvgId = pending.get("tvg-id");
                channel.tvgName = pending.get("tvg-name");
                channel.epgId = channel.tvgId;
                channel.logo = pending.get("tvg-logo");
                if (channel.logo == null) channel.logo = pending.get("logo");
                channel.group = pending.get("group-title");
                if (channel.group == null || channel.group.trim().isEmpty()) channel.group = pendingGroup;
                if (channel.group == null || channel.group.trim().isEmpty()) channel.group = "Other";
                channel.groupId = channel.group;
                channel.number = pending.get("tvg-chno");
                if (channel.number == null) channel.number = pending.get("channel-number");
                String id = pending.get("tvg-id");
                if (id == null || id.trim().isEmpty()) id = pending.get("channel-id");
                if (id == null || id.trim().isEmpty()) id = "m3u-" + hash(url);
                channel.id = id.trim();
                String catchup = pending.get("catchup");
                String source = pending.get("catchup-source");
                if (source == null) source = pending.get("catchup_source");
                channel.catchupSource = source;
                int days = intValue(pending.get("catchup-days"), intValue(pending.get("catchup_days"), 0));
                if (days <= 0) days = intValue(pending.get("timeshift"), 0);
                channel.catchupDays = Math.max(0, Math.min(days, 366));
                channel.archiveHours = channel.catchupDays * 24;
                boolean catchupOn = catchup != null && !catchup.isEmpty() && !"0".equals(catchup)
                        && !"false".equalsIgnoreCase(catchup);
                if (!catchupOn && channel.archiveHours <= 0) channel.archiveHours = 0;
                else if (channel.archiveHours <= 0) channel.archiveHours = 24;
                if (channel.catchupSource == null || channel.catchupSource.isEmpty()) {
                    // Some playlists use catchup="append" with a source on the same line.
                    channel.catchupSource = pending.get("catchup");
                    if ("append".equalsIgnoreCase(channel.catchupSource)
                            || "default".equalsIgnoreCase(channel.catchupSource)
                            || "shift".equalsIgnoreCase(channel.catchupSource)
                            || "flussonic".equalsIgnoreCase(channel.catchupSource)
                            || channel.catchupSource == null) {
                        channel.catchupSource = null;
                    }
                }
                if (channel.catchupSource == null || channel.catchupSource.trim().isEmpty()) {
                    channel.archiveHours = 0;
                    channel.catchupDays = 0;
                }
                if (seen.add(channel.id)) {
                    result.channels.add(channel);
                } else {
                    channel.id = "m3u-" + hash(url);
                    if (seen.add(channel.id)) result.channels.add(channel);
                }
                pendingName = null;
                pending.clear();
                pendingGroup = null;
            }
        }
        if (result.channels.isEmpty()) {
            result.error = hls ? "is_hls_stream" : "empty_playlist";
            return result;
        }
        buildCategories(result.channels, result.categories);
        return result;
    }

    private static void buildCategories(List<Channel> channels, List<Category> categories) {
        LinkedHashMap<String, Integer> counts = new LinkedHashMap<>();
        for (Channel c : channels) {
            String g = c.group == null || c.group.trim().isEmpty() ? "Other" : c.group.trim();
            c.group = g;
            c.groupId = g;
            counts.put(g, counts.getOrDefault(g, 0) + 1);
        }
        Category all = new Category(Category.ALL, "All channels");
        all.count = channels.size();
        categories.add(all);
        List<Category> rest = new ArrayList<>();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            Category c = new Category(e.getKey(), e.getKey());
            c.count = e.getValue();
            rest.add(c);
        }
        rest.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        categories.addAll(rest);
    }

    private static int commaOutsideQuotes(String value) {
        boolean quoted = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '"') quoted = !quoted;
            else if (c == ',' && !quoted) return i;
        }
        return -1;
    }

    private static int intValue(String value, int fallback) {
        if (value == null) return fallback;
        try {
            return (int) Double.parseDouble(value.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    public static String decode(byte[] bytes) {
        if (bytes == null) return "";
        String utf8 = new String(bytes, StandardCharsets.UTF_8);
        if (utf8.indexOf('\uFFFD') < 0) return utf8;
        return new String(bytes, StandardCharsets.ISO_8859_1);
    }

    public static String hash(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] hash = md.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format(Locale.US, "%02x", b));
            return sb.substring(0, 24);
        } catch (Exception e) {
            return Integer.toHexString(value.hashCode());
        }
    }
}
