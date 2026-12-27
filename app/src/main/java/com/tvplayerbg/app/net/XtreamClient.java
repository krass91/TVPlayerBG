package com.tvplayerbg.app.net;

import android.content.Context;
import android.net.Uri;
import android.util.Base64;

import com.tvplayerbg.app.model.Category;
import com.tvplayerbg.app.model.Channel;
import com.tvplayerbg.app.model.Profile;
import com.tvplayerbg.app.model.Programme;
import com.tvplayerbg.app.store.Prefs;
import com.tvplayerbg.app.util.TimeUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** Xtream Codes player API client. */
public class XtreamClient {
    public static class Result {
        public final List<Channel> channels = new ArrayList<>();
        public final List<Category> categories = new ArrayList<>();
        public String subscription;
        public String base;
    }

    private final Context context;
    private final Prefs prefs;
    private final Profile profile;

    public XtreamClient(Context context, Profile profile) {
        this.context = context.getApplicationContext();
        this.prefs = new Prefs(context);
        this.profile = profile;
    }

    public Result load() throws Exception {
        String base = baseUrl(profile.url);
        if (base.isEmpty()) throw new Exception("invalid_url");
        JSONObject info = api(base, null);
        Result out = new Result();
        out.base = base;
        JSONObject userInfo = info.optJSONObject("user_info");
        if (userInfo != null) {
            String status = userInfo.optString("status", "");
            if ("Disabled".equalsIgnoreCase(status) || "Banned".equalsIgnoreCase(status)) {
                throw new Exception("account_inactive");
            }
            String exp = userInfo.optString("exp_date", "");
            long millis = TimeUtil.parseEpochAny(exp);
            if (millis > 0) {
                out.subscription = new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(new Date(millis));
                profile.subscription = out.subscription;
            } else if (!exp.isEmpty() && !"null".equalsIgnoreCase(exp)) {
                out.subscription = exp;
                profile.subscription = exp;
            }
        }
        Map<String, String> categories = new LinkedHashMap<>();
        try {
            JSONArray cats = apiArray(base, "get_live_categories");
            for (int i = 0; i < cats.length(); i++) {
                JSONObject c = cats.optJSONObject(i);
                if (c == null) continue;
                String id = c.optString("category_id", "");
                String name = c.optString("category_name", "Other");
                if (!id.isEmpty()) categories.put(id, name);
            }
        } catch (Exception ignored) {
        }
        JSONArray streams = apiArray(base, "get_live_streams");
        Map<String, Integer> counts = new LinkedHashMap<>();
        Map<String, String> groupNames = new LinkedHashMap<>();
        for (int i = 0; i < streams.length(); i++) {
            JSONObject s = streams.optJSONObject(i);
            if (s == null) continue;
            String streamId = s.optString("stream_id", "");
            if (streamId.isEmpty()) streamId = s.optString("id", "");
            if (streamId.isEmpty()) continue;
            Channel c = new Channel();
            c.id = "xc-" + streamId;
            c.cmd = streamId;
            c.name = s.optString("name", "Channel");
            c.number = s.optString("num", "");
            c.logo = s.optString("stream_icon", "");
            c.groupId = s.optString("category_id", "");
            c.group = categories.getOrDefault(c.groupId, "Other");
            c.epgId = s.optString("epg_channel_id", "");
            c.tvgId = c.epgId;
            c.tvgName = c.name;
            boolean archive = flag(s.opt("tv_archive"));
            int hours = archive ? s.optInt("tv_archive_duration", 0) : 0;
            if (hours > 8784) hours = 8784;
            c.archiveHours = Math.max(0, hours);
            c.catchupDays = c.archiveHours / 24;
            c.url = liveUrl(base, streamId, ".m3u8");
            c.catchupSource = liveUrl(base, streamId, ".ts");
            if (c.logo.startsWith("/")) {
                c.logo = base + c.logo;
            }
            // Category id must be the channel's groupKey() (category_id), with the readable category
            // name stored separately, otherwise filtering a category (Home / Channels / TV guide)
            // would not find the channels.
            String gid = c.groupId == null || c.groupId.trim().isEmpty() ? "other" : c.groupId.trim();
            counts.put(gid, counts.getOrDefault(gid, 0) + 1);
            groupNames.put(gid, c.group);
            out.channels.add(c);
        }
        if (out.channels.isEmpty()) throw new Exception("no_channels");
        Category all = new Category(Category.ALL, "All channels");
        all.count = out.channels.size();
        out.categories.add(all);
        List<Category> rest = new ArrayList<>();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            Category c = new Category(e.getKey(), groupNames.getOrDefault(e.getKey(), e.getKey()));
            c.count = e.getValue();
            rest.add(c);
        }
        rest.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        out.categories.addAll(rest);
        profile.resolvedUrl = base;
        profile.updatedAt = System.currentTimeMillis();
        return out;
    }

    public List<Programme> shortEpg(Channel channel, int limit) throws Exception {
        List<Programme> out = new ArrayList<>();
        if (channel == null || channel.cmd == null) return out;
        String base = baseUrl(profile.url);
        JSONObject obj = api(base, "get_short_epg", "stream_id", channel.cmd, "limit", String.valueOf(Math.max(1, Math.min(200, limit))));
        JSONArray arr = obj.optJSONArray("epg_listings");
        if (arr == null) {
            JSONArray all = obj.optJSONArray("data");
            arr = all;
        }
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject e = arr.optJSONObject(i);
            if (e == null) continue;
            long start = TimeUtil.parseEpochAny(first(e, "start_timestamp", "start"));
            long end = TimeUtil.parseEpochAny(first(e, "stop_timestamp", "end"));
            if (start <= 0 || end <= start) continue;
            Programme p = new Programme(channel.key(), decode(e.optString("title", "")), start, end);
            p.description = decode(e.optString("description", ""));
            p.archive = flag(e.opt("has_archive"));
            out.add(p);
        }
        out.sort((a, b) -> Long.compare(a.start, b.start));
        return out;
    }

    public StreamInfo resolve(Channel channel) throws Exception {
        if (channel == null) throw new Exception("no_channel");
        String base = baseUrl(profile.url);
        String id = channel.cmd != null && !channel.cmd.isEmpty() ? channel.cmd : stripPrefix(channel.id);
        StreamInfo info = new StreamInfo(liveUrl(base, id, ".m3u8"));
        info.headers.put("User-Agent", prefs.userAgent());
        info.alternatives.add(liveUrl(base, id, ".ts"));
        return info;
    }

    public StreamInfo resolveArchive(Channel channel, Programme programme) throws Exception {
        if (channel == null || programme == null) throw new Exception("no_programme");
        String base = baseUrl(profile.url);
        String id = channel.cmd != null && !channel.cmd.isEmpty() ? channel.cmd : stripPrefix(channel.id);
        long minutes = Math.max(1, (programme.end - programme.start) / 60000L);
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd:HH-mm", Locale.US);
        String stamp = f.format(new Date(programme.start));
        String root = base + "/timeshift/" + enc(profile.username) + "/" + enc(profile.password)
                + "/" + minutes + "/" + stamp + "/" + id;
        StreamInfo info = new StreamInfo(root + ".ts");
        info.headers.put("User-Agent", prefs.userAgent());
        info.alternatives.add(root + ".m3u8");
        return info;
    }

    public static String xmltvUrl(Profile profile) {
        if (profile == null || profile.url == null) return null;
        String base = baseUrl(profile.url);
        if (base.isEmpty()) return null;
        return base + "/xmltv.php?username=" + enc(profile.username) + "&password=" + enc(profile.password);
    }

    // ---------------------------------------------------------------- HTTP

    private Object apiRaw(String base, String action, String... args) throws Exception {
        StringBuilder url = new StringBuilder(base).append("/player_api.php?username=")
                .append(enc(profile.username)).append("&password=").append(enc(profile.password));
        if (action != null) url.append("&action=").append(enc(action));
        if (args != null) {
            for (int i = 0; i + 1 < args.length; i += 2) {
                url.append('&').append(enc(args[i])).append('=').append(enc(args[i + 1]));
            }
        }
        String body = get(url.toString());
        String trimmed = body == null ? "" : body.trim();
        try {
            if (trimmed.startsWith("[")) return new JSONArray(trimmed);
            return new JSONObject(trimmed);
        } catch (Exception e) {
            throw new Exception("invalid_reply");
        }
    }

    private JSONObject api(String base, String action, String... args) throws Exception {
        Object raw = apiRaw(base, action, args);
        if (raw instanceof JSONObject) return (JSONObject) raw;
        JSONObject wrap = new JSONObject();
        wrap.put("data", raw);
        return wrap;
    }

    private JSONArray apiArray(String base, String action) throws Exception {
        Object raw = apiRaw(base, action);
        if (raw instanceof JSONArray) return (JSONArray) raw;
        JSONObject obj = (JSONObject) raw;
        Object data = obj.opt("data");
        if (data instanceof JSONArray) return (JSONArray) data;
        JSONArray arr = obj.optJSONArray(action);
        if (arr != null) return arr;
        for (java.util.Iterator<String> it = obj.keys(); it.hasNext(); ) {
            Object value = obj.opt(it.next());
            if (value instanceof JSONArray) return (JSONArray) value;
        }
        return new JSONArray();
    }

    private String get(String url) throws Exception {
        Request request = new Request.Builder()
                .url(url)
                .header("User-Agent", prefs.userAgent())
                .header("Accept", "application/json,text/plain,*/*")
                .build();
        Response response = Net.get(context).execute(request, prefs.insecureTls());
        try {
            if (!response.isSuccessful()) throw new Exception("HTTP " + response.code());
            ResponseBody body = response.body();
            if (body == null) throw new Exception("empty_body");
            return body.string();
        } finally {
            response.close();
        }
    }

    // ---------------------------------------------------------------- helpers

    public static String baseUrl(String input) {
        if (input == null) return "";
        String s = input.trim();
        if (!s.toLowerCase(Locale.US).startsWith("http://") && !s.toLowerCase(Locale.US).startsWith("https://")) {
            s = "http://" + s;
        }
        try {
            Uri uri = Uri.parse(s);
            if (uri.getScheme() == null || uri.getAuthority() == null) return "";
            String origin = uri.getScheme() + "://" + uri.getAuthority();
            String path = uri.getPath();
            if (path == null || path.isEmpty() || "/".equals(path)) return origin;
            String lower = path.toLowerCase(Locale.US);
            String[] cut = {"/player_api.php", "/get.php", "/xmltv.php", "/panel_api.php", "/live/", "/timeshift/"};
            for (String marker : cut) {
                int i = lower.indexOf(marker);
                if (i >= 0) {
                    path = path.substring(0, i);
                    break;
                }
            }
            while (path.endsWith("/")) path = path.substring(0, path.length() - 1);
            return origin + path;
        } catch (Exception e) {
            return "";
        }
    }

    private String liveUrl(String base, String id, String ext) {
        return base + "/live/" + enc(profile.username) + "/" + enc(profile.password) + "/" + id + ext;
    }

    private static String enc(String value) {
        try {
            return Uri.encode(value == null ? "" : value, null);
        } catch (Exception e) {
            return "";
        }
    }

    private static String stripPrefix(String id) {
        if (id == null) return "";
        return id.startsWith("xc-") ? id.substring(3) : id;
    }

    private static boolean flag(Object value) {
        if (value == null) return false;
        String s = String.valueOf(value).trim();
        return "1".equals(s) || "true".equalsIgnoreCase(s) || "yes".equalsIgnoreCase(s);
    }

    private static String first(JSONObject obj, String... keys) {
        for (String key : keys) {
            String value = obj.optString(key, "");
            if (!value.isEmpty() && !"null".equalsIgnoreCase(value)) return value;
        }
        return "";
    }

    private static String decode(String value) {
        if (value == null || value.isEmpty()) return "";
        try {
            byte[] bytes = Base64.decode(value, Base64.DEFAULT);
            if (bytes.length == 0) return value;
            String decoded = new String(bytes, "UTF-8");
            if (decoded.isEmpty()) return value;
            int bad = 0;
            for (int i = 0; i < decoded.length(); i++) {
                char c = decoded.charAt(i);
                if (c < 9 || (c > 13 && c < 32)) bad++;
            }
            return bad > decoded.length() / 4 ? value : decoded;
        } catch (Exception e) {
            return value;
        }
    }
}
