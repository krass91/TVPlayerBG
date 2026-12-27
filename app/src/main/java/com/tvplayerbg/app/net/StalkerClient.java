package com.tvplayerbg.app.net;

import android.net.Uri;

import com.tvplayerbg.app.model.Category;
import com.tvplayerbg.app.model.Channel;
import com.tvplayerbg.app.model.Profile;
import com.tvplayerbg.app.model.Programme;
import com.tvplayerbg.app.store.Prefs;
import com.tvplayerbg.app.util.TextUtil;
import com.tvplayerbg.app.util.TimeUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** MAG / Stalker portal client. Implements the same JS API calls as the desktop app. */
public class StalkerClient {
    public static class Result {
        public final List<Channel> channels = new ArrayList<>();
        public final List<Category> categories = new ArrayList<>();
        public String subscription;
        public String endpoint;
        public boolean methodChanged;
    }

    private static final Pattern URL_IN_TEXT = Pattern.compile("https?://[^\\s\"'<>]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern PROGRAMME_ID = Pattern.compile("^[0-9A-Za-z_-]{1,100}$");
    private static final String TIMEZONE = "Asia%2FJerusalem";

    private final Profile profile;
    private final Prefs prefs;
    private final Net net;
    private final Map<String, String> cookies = new LinkedHashMap<>();
    private String endpoint;
    private String token;
    private int lastStatus;
    private boolean methodChanged;

    public StalkerClient(Profile profile, Prefs prefs, Net net) {
        this.profile = profile;
        this.prefs = prefs;
        this.net = net;
        this.endpoint = profile.resolvedUrl != null && !profile.resolvedUrl.isEmpty()
                ? profile.resolvedUrl : null;
    }

    public String endpoint() {
        return endpoint;
    }

    /** Opens a handshake without reloading the whole catalog. */
    public void ensureSession() throws Exception {
        if (token == null || token.isEmpty() || endpoint == null || endpoint.isEmpty()) {
            probe();
        }
    }

    public boolean methodChanged() {
        return methodChanged;
    }

    // ---------------------------------------------------------------- connect

    public Result connect() throws Exception {
        probe();
        Result result = new Result();
        result.endpoint = endpoint;
        result.methodChanged = methodChanged;
        try {
            JSONObject profileReply = deviceProfile();
            String subscription = subscriptionFrom(profileReply);
            if (subscription == null) subscription = mainInfoSubscription();
            if (subscription != null) {
                profile.subscription = subscription;
                result.subscription = subscription;
            }
        } catch (Exception ignored) {
            // Some portals reject get_profile but still serve channels.
        }
        try {
            loadGenres();
        } catch (Exception ignored) {
        }
        List<Channel> channels = loadChannels();
        if (channels == null || channels.isEmpty()) throw new Exception("no_channels");
        result.channels.addAll(channels);
        result.categories.addAll(buildCategories(channels));
        profile.resolvedUrl = endpoint;
        profile.updatedAt = System.currentTimeMillis();
        return result;
    }

    private void probe() throws Exception {
        List<String> candidates = candidates(profile.url);
        if (candidates.isEmpty()) throw new Exception("invalid_url");
        OkHttpClient probeClient = net.client(profile.insecureTls).newBuilder()
                .callTimeout(11, TimeUnit.SECONDS)
                .build();
        for (String candidate : candidates) {
            String configured = profile.usesPost() ? "POST" : "GET";
            if (tryHandshake(probeClient, candidate, configured)) {
                endpoint = candidate;
                return;
            }
            String alternate = "POST".equals(configured) ? "GET" : "POST";
            if (tryHandshake(probeClient, candidate, alternate)) {
                endpoint = candidate;
                profile.httpMethod = alternate;
                methodChanged = true;
                return;
            }
        }
        throw new Exception("handshake_failed");
    }

    private boolean tryHandshake(OkHttpClient client, String candidate, String method) {
        endpoint = candidate;
        token = null;
        cookies.clear();
        try {
            Object root = request(client, method, "stb", "handshake", new String[]{"token", ""}, false);
            String found = tokenFrom(root);
            if (found != null && !found.trim().isEmpty() && !"0".equals(found)) {
                token = found;
                return true;
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private JSONObject deviceProfile() throws Exception {
        String mac = normalizeMac(profile.mac);
        String sn = sha256(mac).toUpperCase(Locale.US);
        String metrics = "{\"mac\":\"" + mac + "\",\"sn\":\"" + sn + "\",\"model\":\"MAG250\",\"type\":\"STB\",\"uid\":\"\",\"random\":\"\"}";
        String[] args = {
                "stb_type", "MAG250",
                "hd", "1",
                "num_banks", "2",
                "sn", sn,
                "client_type", "STB",
                "image_version", "218",
                "video_out", "hdmi",
                "device_id", "",
                "device_id2", "",
                "signature", "",
                "auth_second_step", "1",
                "hw_version", "1.7-BD-00",
                "not_valid_token", "0",
                "metrics", metrics,
                "hw_version_2", sha256(sn),
                "timestamp", String.valueOf(System.currentTimeMillis() / 1000L),
                "api_signature", "",
                "prehash", ""
        };
        Object root = request("stb", "get_profile", args, true);
        JSONObject obj = asObject(root);
        if (obj == null) {
            Object decoded = decode(root, "get_profile");
            obj = asObject(decoded);
        }
        if (obj == null) throw new Exception("profile_rejected");
        checkBlocked(obj);
        return obj;
    }

    private String mainInfoSubscription() {
        try {
            Object root = request("account_info", "get_main_info", new String[0], true);
            return subscriptionFrom(root);
        } catch (Exception e) {
            return null;
        }
    }

    private void checkBlocked(JSONObject obj) throws Exception {
        Object val = find(obj, 0, "blocked");
        if (val != null) {
            String s = String.valueOf(val);
            if ("1".equals(s) || "true".equalsIgnoreCase(s)) throw new Exception("profile_rejected");
        }
    }

    private String subscriptionFrom(Object value) {
        Object date = find(value, 0,
                "end_date", "expire_billing_date", "expire_date", "expiry_date", "expiry",
                "exp_date", "account_expire_date", "tariff_expire_date");
        long millis = TimeUtil.parseEpochAny(date);
        if (millis > 0) {
            return new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(new Date(millis));
        }
        if (date != null) {
            String s = String.valueOf(date).trim();
            if (!s.isEmpty() && !"null".equalsIgnoreCase(s) && !s.startsWith("0000-00-00")
                    && !s.startsWith("1970-01-01") && !"0".equals(s)) {
                return s;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- catalog

    private final Map<String, String> genres = new LinkedHashMap<>();

    private void loadGenres() throws Exception {
        Object root = request("itv", "get_genres", new String[0], true);
        Object decoded = decode(root, "get_genres");
        Object data = dataOf(decoded);
        parseGenres(data);
        if (genres.isEmpty()) {
            Object fallback = dataOf(root);
            parseGenres(fallback);
        }
    }

    private void parseGenres(Object data) {
        if (data instanceof JSONObject) {
            JSONObject obj = (JSONObject) data;
            if (obj.has("data")) {
                parseGenres(obj.opt("data"));
                return;
            }
            java.util.Iterator<String> it = obj.keys();
            while (it.hasNext()) {
                String key = it.next();
                Object value = obj.opt(key);
                if (value instanceof JSONObject) {
                    JSONObject g = (JSONObject) value;
                    String id = firstText(g, "id", "genre_id");
                    String name = firstText(g, "title", "name");
                    if (id == null) id = key;
                    if (id != null && name != null && !name.trim().isEmpty()) genres.put(id, name.trim());
                } else if (value != null) {
                    String name = String.valueOf(value).trim();
                    if (!name.isEmpty()) genres.put(key, name);
                }
            }
        } else if (data instanceof JSONArray) {
            JSONArray arr = (JSONArray) data;
            for (int i = 0; i < arr.length(); i++) {
                Object item = arr.opt(i);
                if (item instanceof JSONObject) {
                    JSONObject g = (JSONObject) item;
                    String id = firstText(g, "id", "genre_id");
                    String name = firstText(g, "title", "name");
                    if (id != null && name != null && !name.trim().isEmpty()) genres.put(id, name.trim());
                }
            }
        }
    }

    private List<Channel> loadChannels() throws Exception {
        List<Channel> channels = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        try {
            Object root = request("itv", "get_all_channels", new String[0], true);
            Object decoded = decode(root, "get_all_channels");
            Object data = dataOf(decoded);
            parseChannelArray(data, channels, seen, null);
        } catch (Exception ignored) {
        }
        if (channels.isEmpty()) {
            try {
                channels.addAll(loadOrdered("*", seen));
            } catch (Exception ignored) {
            }
        }
        if (channels.isEmpty()) {
            if (genres.isEmpty()) {
                try {
                    loadGenres();
                } catch (Exception ignored) {
                }
            }
            for (String genre : new ArrayList<>(genres.keySet())) {
                if (channels.size() > 30000) break;
                try {
                    channels.addAll(loadOrdered(genre, seen));
                } catch (Exception ignored) {
                }
            }
        }
        if (channels.isEmpty()) throw new Exception("no_channels");
        return channels;
    }

    private List<Channel> loadOrdered(String genre, Set<String> seen) throws Exception {
        List<Channel> out = new ArrayList<>();
        int page = 1;
        int previous = -1;
        int total = -1;
        while (page <= 200) {
            Object root = request("itv", "get_ordered_list",
                    new String[]{"genre", genre, "p", String.valueOf(page), "sortby", "number"}, true);
            Object decoded = decode(root, "get_ordered_list");
            Object data = dataOf(decoded);
            int before = seen.size();
            parseChannelArray(data, out, seen, genre);
            JSONObject obj = asObject(root);
            if (obj != null) {
                int t = obj.optInt("total_items", -1);
                if (t < 0) {
                    Object js = obj.opt("js");
                    JSONObject jso = asObject(js);
                    if (jso != null) t = jso.optInt("total_items", -1);
                }
                if (t >= 0) total = t;
            }
            int count = data instanceof JSONArray ? ((JSONArray) data).length() : 0;
            if (count == 0) break;
            if (total > 0 && seen.size() >= total) break;
            if (seen.size() == before && seen.size() == previous) break;
            previous = seen.size();
            page++;
        }
        return out;
    }

    private void parseChannelArray(Object data, List<Channel> out, Set<String> seen, String genreId) {
        if (data instanceof JSONObject) {
            JSONObject obj = (JSONObject) data;
            if (obj.has("data")) {
                parseChannelArray(obj.opt("data"), out, seen, genreId);
                return;
            }
            java.util.Iterator<String> it = obj.keys();
            while (it.hasNext()) {
                JSONObject o = obj.optJSONObject(it.next());
                if (o == null) continue;
                Channel channel = channelFrom(o, genreId);
                if (!channel.key().isEmpty() && seen.add(channel.key())) out.add(channel);
            }
            return;
        }
        if (!(data instanceof JSONArray)) return;
        JSONArray arr = (JSONArray) data;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Channel channel = channelFrom(o, genreId);
            if (channel.key().isEmpty()) continue;
            if (seen.add(channel.key())) out.add(channel);
        }
    }

    private Channel channelFrom(JSONObject o, String genreId) {
        Channel c = new Channel();
        c.id = firstText(o, "id", "channel_id", "ch_id");
        c.cmd = firstText(o, "cmd", "command", "url");
        if ((c.id == null || c.id.isEmpty()) && c.cmd != null && !c.cmd.isEmpty()) {
            c.id = "cmd-" + sha256(c.cmd);
        }
        c.name = firstText(o, "name", "title");
        if (c.name == null || c.name.trim().isEmpty()) c.name = "Channel";
        c.number = firstText(o, "number", "chno", "channel_number", "num");
        c.logo = firstText(o, "logo", "tv_logo", "icon", "logo_url");
        c.groupId = firstText(o, "tv_genre_id", "genre_id", "category_id");
        if (c.groupId == null || c.groupId.isEmpty()) c.groupId = genreId;
        if (c.groupId != null && genres.containsKey(c.groupId)) c.group = genres.get(c.groupId);
        if (c.group == null || c.group.isEmpty()) {
            c.group = firstText(o, "genre", "category", "tv_genre_title");
        }
        if (c.group == null || c.group.isEmpty()) c.group = "Other";
        c.tvgId = firstText(o, "xmltv_id", "tvg_id", "epg_id");
        c.epgId = c.tvgId;
        c.tvgName = firstText(o, "tvg_name");
        if (c.tvgName == null) c.tvgName = c.name;
        c.catchupSource = firstText(o, "catchup_source", "catchup");
        int hours = 0;
        Object enabled = find(o, 0, "enable_tv_archive");
        if (enabled == null) enabled = find(o, 0, "archive", "tv_archive");
        if (enabled != null && flag(enabled)) {
            hours = intValue(find(o, 0, "tv_archive_duration", "archive_duration"), 0);
            if (hours > 8784) hours = 8784;
        }
        c.archiveHours = Math.max(0, hours);
        c.catchupDays = c.archiveHours / 24;
        if (c.logo != null && c.logo.startsWith("/")) {
            try {
                Uri base = Uri.parse(endpoint);
                c.logo = base.getScheme() + "://" + base.getAuthority() + c.logo;
            } catch (Exception ignored) {
            }
        }
        if (c.cmd != null) {
            String direct = extractUrl(c.cmd);
            if (direct != null) c.url = direct;
        }
        return c;
    }

    private List<Category> buildCategories(List<Channel> channels) {
        LinkedHashMap<String, Integer> counts = new LinkedHashMap<>();
        Map<String, String> names = new LinkedHashMap<>();
        for (Channel c : channels) {
            String id = c.groupKey();
            if (id == null || id.isEmpty()) id = "other";
            counts.put(id, counts.getOrDefault(id, 0) + 1);
            String name = c.group;
            if (name == null || name.trim().isEmpty()) name = genres.get(id);
            if (name == null || name.trim().isEmpty()) name = "Other";
            names.put(id, name);
        }
        List<Category> out = new ArrayList<>();
        Category all = new Category(Category.ALL, "All channels");
        all.count = channels.size();
        out.add(all);
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            Category cat = new Category(e.getKey(), names.getOrDefault(e.getKey(), e.getKey()));
            cat.count = e.getValue();
            out.add(cat);
        }
        out.sort((a, b) -> {
            if (a.id.equals(Category.ALL)) return -1;
            if (b.id.equals(Category.ALL)) return 1;
            return a.name.compareToIgnoreCase(b.name);
        });
        return out;
    }

    // ---------------------------------------------------------------- guide

    public List<Programme> shortEpg(Channel channel, int size) throws Exception {
        List<Programme> out = new ArrayList<>();
        if (channel == null || channel.id == null || channel.id.isEmpty()) return out;
        Object root = request("itv", "get_short_epg",
                new String[]{"ch_id", channel.id, "size", String.valueOf(Math.max(1, Math.min(400, size)))}, true);
        Object decoded = decode(root, "get_short_epg");
        Object data = dataOf(decoded);
        parseProgrammes(data, channel, out);
        if (out.isEmpty()) {
            JSONObject obj = asObject(root);
            if (obj != null) parseProgrammes(dataOf(obj), channel, out);
        }
        out.sort((a, b) -> Long.compare(a.start, b.start));
        return out;
    }

    public List<Programme> archiveTable(Channel channel, Calendar day) throws Exception {
        List<Programme> out = new ArrayList<>();
        if (channel == null || channel.id == null || channel.id.isEmpty()) return out;
        SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        String date = df.format(day.getTime());
        int page = 1;
        int totalPages = 1;
        while (page <= 120 && page <= totalPages) {
            Object root = request("epg", "get_simple_data_table",
                    new String[]{"ch_id", channel.id, "date", date, "p", String.valueOf(page)}, true);
            Object decoded = decode(root, "get_simple_data_table");
            Object data = dataOf(decoded);
            parseProgrammes(data, channel, out);
            JSONObject obj = asObject(root);
            if (obj != null && !obj.has("total_items")) {
                JSONObject js = asObject(obj.opt("js"));
                if (js != null) obj = js;
            }
            if (obj == null) obj = asObject(decoded);
            if (obj != null) {
                int total = obj.optInt("total_items", -1);
                int perPage = obj.optInt("max_page_items", -1);
                if (total > 0 && perPage > 0) totalPages = (int) Math.ceil(total / (double) perPage);
                if (totalPages > 120) totalPages = 120;
            }
            if (!(data instanceof JSONArray) || ((JSONArray) data).length() == 0) break;
            page++;
        }
        out.sort((a, b) -> Long.compare(a.start, b.start));
        return out;
    }

    private void parseProgrammes(Object data, Channel channel, List<Programme> out) {
        if (data instanceof JSONObject) {
            JSONObject obj = (JSONObject) data;
            if (obj.has("data")) {
                parseProgrammes(obj.opt("data"), channel, out);
                return;
            }
            java.util.Iterator<String> it = obj.keys();
            while (it.hasNext()) {
                Object value = obj.opt(it.next());
                if (value instanceof JSONObject) parseProgrammes(new JSONArray().put(value), channel, out);
            }
            return;
        }
        if (!(data instanceof JSONArray)) return;
        JSONArray arr = (JSONArray) data;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            long start = TimeUtil.parseEpochAny(find(o, 0, "start_timestamp", "start", "start_time", "time"));
            long end = TimeUtil.parseEpochAny(find(o, 0, "stop_timestamp", "stop", "end", "end_time", "time_end"));
            if (start <= 0 || end <= start) continue;
            Programme p = new Programme(channel.key(), firstText(o, "name", "title"), start, end);
            p.id = firstText(o, "id", "programme_id");
            p.description = firstText(o, "descr", "description", "short_desc");
            Object archive = find(o, 0, "mark_archive", "archive", "tv_archive", "is_archive");
            p.archive = archive != null && flag(archive);
            p.cmd = firstText(o, "cmd");
            out.add(p);
        }
    }

    // ---------------------------------------------------------------- stream

    public StreamInfo resolve(Channel channel) throws Exception {
        if (channel == null) throw new Exception("no_channel");
        if (channel.url != null && !channel.url.isEmpty()) {
            // Try the portal first (it may sign or refresh the URL), then the direct URL.
            try {
                StreamInfo info = createLiveLink(channel.cmd);
                if (info != null) return info;
            } catch (Exception ignored) {
            }
            return stream(channel.url);
        }
        String cmd = channel.cmd;
        if (cmd == null || cmd.isEmpty()) {
            if (channel.id != null && !channel.id.isEmpty()) {
                cmd = "ffmpeg http://localhost/ch/" + channel.id + "_";
            }
        }
        StreamInfo info = createLiveLink(cmd);
        if (info != null) return info;
        throw new Exception("no_stream");
    }

    private StreamInfo createLiveLink(String cmd) throws Exception {
        if (cmd == null || cmd.isEmpty()) return null;
        Object root;
        try {
            root = request("itv", "create_link", new String[]{
                    "cmd", cmd,
                    "series", "",
                    "forced_storage", "undefined",
                    "disable_ad", "0",
                    "download", "0"
            }, true);
        } catch (Exception e) {
            root = request("itv", "create_link", new String[]{"cmd", cmd}, true);
        }
        Object decoded = decode(root, "create_link");
        JSONObject obj = asObject(decoded);
        if (obj == null) obj = asObject(root);
        if (obj != null && obj.has("cmd")) {
            String value = String.valueOf(obj.opt("cmd"));
            String url = extractUrl(value);
            if (url != null && !isLoopback(url)) return stream(url);
        }
        return null;
    }

    public StreamInfo resolveArchive(Channel channel, Programme programme) throws Exception {
        if (channel == null || programme == null) throw new Exception("no_programme");
        String id = programme.id;
        if (id == null || !PROGRAMME_ID.matcher(id).matches()) {
            String direct = extractUrl(programme.cmd);
            if (direct != null) return stream(direct);
            throw new Exception("invalid_programme");
        }
        Object root = request("tv_archive", "create_link", new String[]{
                "cmd", "auto /media/" + id + ".mpg",
                "series", "0",
                "forced_storage", "",
                "disable_ad", "false",
                "download", "false"
        }, true);
        Object decoded = decode(root, "create_link");
        JSONObject obj = asObject(decoded);
        if (obj == null) obj = asObject(root);
        if (obj != null) {
            String value = String.valueOf(obj.opt("cmd"));
            String url = extractUrl(value);
            if (url != null && !isLoopback(url)) return stream(url);
        }
        String direct = extractUrl(programme.cmd);
        if (direct != null) return stream(direct);
        throw new Exception("no_stream");
    }

    private StreamInfo stream(String url) throws Exception {
        String clean = extractUrl(url);
        if (clean == null) clean = url == null ? null : url.trim();
        if (clean == null || clean.isEmpty()) throw new Exception("no_stream");
        Uri uri = Uri.parse(clean);
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https")
                || scheme.equalsIgnoreCase("rtsp") || scheme.equalsIgnoreCase("rtmp"))) {
            throw new Exception("unsupported_stream");
        }
        StreamInfo info = new StreamInfo(clean);
        info.headers.put("User-Agent", userAgent());
        info.headers.put("X-User-Agent", "Model: MAG250; Link: Ethernet");
        try {
            info.headers.put("Referer", referer(endpoint));
        } catch (Exception ignored) {
        }
        if (token != null && !token.isEmpty()) {
            info.headers.put("Authorization", "Bearer " + token);
        }
        String cookie = cookieHeader();
        if (!cookie.isEmpty()) info.headers.put("Cookie", cookie);
        return info;
    }

    // ---------------------------------------------------------------- transport

    private Object request(String type, String action, String[] args, boolean retry) throws Exception {
        OkHttpClient client = net.client(profile.insecureTls);
        return request(client, profile.usesPost() ? "POST" : "GET", type, action, args, retry);
    }

    private Object request(OkHttpClient client, String method, String type, String action,
                           String[] args, boolean retry) throws Exception {
        if (endpoint == null || endpoint.isEmpty()) throw new Exception("no_endpoint");
        StringBuilder query = new StringBuilder("?type=").append(enc(type))
                .append("&action=").append(enc(action))
                .append("&JsHttpRequest=1-xml");
        if (args != null) {
            for (int i = 0; i + 1 < args.length; i += 2) {
                if (args[i] == null) continue;
                query.append('&').append(enc(args[i])).append('=').append(enc(args[i + 1] == null ? "" : args[i + 1]));
            }
        }
        String url = endpoint;
        Request.Builder builder = new Request.Builder();
        if ("POST".equals(method)) {
            builder.url(url).post(RequestBody.create(
                    MediaType.parse("application/x-www-form-urlencoded"),
                    query.substring(1)));
        } else {
            builder.url(url + query);
        }
        builder.header("User-Agent", userAgent())
                .header("X-User-Agent", "Model: MAG250; Link: Ethernet")
                .header("Accept", "*/*")
                .header("Referer", referer(endpoint));
        String cookie = cookieHeader();
        if (!cookie.isEmpty()) builder.header("Cookie", cookie);
        if (token != null && !token.isEmpty()) builder.header("Authorization", "Bearer " + token);
        Response response = null;
        try {
            response = client.newCall(builder.build()).execute();
            lastStatus = response.code();
            ResponseBody body = response.body();
            String text = body == null ? "" : body.string();
            for (String setCookie : response.headers("Set-Cookie")) parseCookie(setCookie);
            if (response.code() == 401 || response.code() == 403) {
                if (retry && !"handshake".equals(action)) {
                    handshakeAgain(client);
                    return request(client, method, type, action, args, false);
                }
                throw new AuthException("HTTP " + response.code());
            }
            if (!response.isSuccessful()) throw new IOException("HTTP " + response.code());
            Object root = parseBody(text, action);
            if (isError(root)) {
                String message = errorText(root);
                if (retry && looksLikeAuth(message) && !"handshake".equals(action)) {
                    handshakeAgain(client);
                    return request(client, method, type, action, args, false);
                }
                throw new Exception(message);
            }
            return root;
        } finally {
            if (response != null) response.close();
        }
    }

    private void handshakeAgain(OkHttpClient client) throws Exception {
        token = null;
        Object root = request(client, profile.usesPost() ? "POST" : "GET", "stb", "handshake",
                new String[]{"token", ""}, false);
        String found = tokenFrom(root);
        if (found == null || found.isEmpty()) throw new Exception("handshake_failed");
        token = found;
    }

    private Object parseBody(String body, String action) throws Exception {
        if (body == null) throw new Exception("empty_body");
        String text = body.trim();
        if (text.startsWith("\uFEFF")) text = text.substring(1).trim();
        text = stripWarnings(text);
        if (text.isEmpty()) {
            if ("create_link".equals(action)) return new JSONObject();
            throw new Exception("empty_body");
        }
        if (text.startsWith("<")) throw new Exception("html_reply");
        try {
            if (text.startsWith("[")) return new JSONArray(text);
            return new JSONObject(text);
        } catch (Exception e) {
            throw new Exception("invalid_json");
        }
    }

    private static String stripWarnings(String text) {
        String s = text;
        for (int i = 0; i < 12; i++) {
            String lower = s.toLowerCase(Locale.US);
            if (lower.startsWith("<br") || lower.startsWith("<b>warning") || lower.startsWith("warning:")
                    || lower.startsWith("notice:") || lower.startsWith("deprecated:")
                    || lower.startsWith("<b>notice") || lower.startsWith("<b>deprecated")) {
                int nl = s.indexOf('\n');
                if (nl < 0) break;
                s = s.substring(nl + 1).trim();
            } else {
                break;
            }
        }
        return s;
    }

    private boolean isError(Object root) {
        JSONObject obj = asObject(root);
        if (obj == null) return false;
        Object error = obj.opt("error");
        if (error != null) {
            String text = String.valueOf(error).trim();
            if (!text.isEmpty() && !"0".equals(text) && !"false".equalsIgnoreCase(text)) return true;
        }
        Object js = obj.opt("js");
        JSONObject jso = asObject(js);
        if (jso != null) {
            Object e2 = jso.opt("error");
            if (e2 != null) {
                String text = String.valueOf(e2).trim();
                return !text.isEmpty() && !"0".equals(text) && !"false".equalsIgnoreCase(text);
            }
        }
        return false;
    }

    private String errorText(Object root) {
        JSONObject obj = asObject(root);
        if (obj != null) {
            String text = firstText(obj, "error", "error_message", "message");
            if (text != null && !text.isEmpty()) return text;
            Object js = obj.opt("js");
            JSONObject jso = asObject(js);
            if (jso != null) {
                text = firstText(jso, "error", "error_message", "message");
                if (text != null && !text.isEmpty()) return text;
            }
        }
        return "portal_error";
    }

    private static boolean looksLikeAuth(String message) {
        if (message == null) return false;
        String m = message.toLowerCase(Locale.US);
        return m.contains("auth") || m.contains("token") || m.contains("access denied")
                || m.contains("unauthorized") || m.contains("forbidden") || m.contains("login");
    }

    // ---------------------------------------------------------------- decode

    private Object decode(Object root, String action) {
        JSONObject obj = asObject(root);
        if (obj == null) return root;
        Object js = obj.opt("js");
        if (js != null) {
            if ("handshake".equals(action)) {
                JSONObject jso = asObject(js);
                if (jso != null) {
                    Object data = jso.opt("data");
                    if (data != null) return data;
                }
                return js;
            }
            return js;
        }
        return root;
    }

    private String tokenFrom(Object root) {
        JSONObject obj = asObject(root);
        if (obj == null) return null;
        String token = firstText(obj, "token");
        if (token != null && !token.isEmpty()) return token;
        Object js = obj.opt("js");
        JSONObject jso = asObject(js);
        if (jso != null) {
            token = firstText(jso, "token");
            if (token != null && !token.isEmpty()) return token;
            JSONObject data = asObject(jso.opt("data"));
            if (data != null) {
                token = firstText(data, "token");
                if (token != null && !token.isEmpty()) return token;
            }
        }
        return null;
    }

    private Object dataOf(Object decoded) {
        JSONObject obj = asObject(decoded);
        if (obj != null && obj.has("data")) return obj.opt("data");
        return decoded;
    }

    private static JSONObject asObject(Object value) {
        return value instanceof JSONObject ? (JSONObject) value : null;
    }

    private static String firstText(JSONObject o, String... keys) {
        if (o == null) return null;
        for (String key : keys) {
            if (!o.has(key)) continue;
            Object value = o.opt(key);
            if (value == null || value == JSONObject.NULL) continue;
            String text = String.valueOf(value).trim();
            if (!text.isEmpty() && !"null".equalsIgnoreCase(text)) return text;
        }
        return null;
    }

    private static Object find(Object value, int depth, String... keys) {
        if (value == null || depth > 5) return null;
        if (value instanceof JSONObject) {
            JSONObject obj = (JSONObject) value;
            for (String key : keys) {
                if (obj.has(key)) {
                    Object v = obj.opt(key);
                    if (v != null && v != JSONObject.NULL && !String.valueOf(v).trim().isEmpty()) return v;
                }
            }
            java.util.Iterator<String> it = obj.keys();
            while (it.hasNext()) {
                Object found = find(obj.opt(it.next()), depth + 1, keys);
                if (found != null) return found;
            }
        } else if (value instanceof JSONArray) {
            JSONArray arr = (JSONArray) value;
            for (int i = 0; i < Math.min(arr.length(), 25); i++) {
                Object found = find(arr.opt(i), depth + 1, keys);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static boolean flag(Object value) {
        if (value == null) return false;
        String s = String.valueOf(value).trim();
        return "1".equals(s) || "true".equalsIgnoreCase(s) || "yes".equalsIgnoreCase(s);
    }

    private static int intValue(Object value, int fallback) {
        if (value == null) return fallback;
        try {
            return (int) Double.parseDouble(String.valueOf(value));
        } catch (Exception e) {
            return fallback;
        }
    }

    // ---------------------------------------------------------------- helpers

    public static String normalizeMac(String mac) {
        if (mac == null) return "";
        StringBuilder hex = new StringBuilder();
        for (int i = 0; i < mac.length(); i++) {
            char c = mac.charAt(i);
            if ((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F')) {
                hex.append(Character.toUpperCase(c));
            }
        }
        if (hex.length() != 12) return mac.trim().toUpperCase(Locale.US);
        StringBuilder out = new StringBuilder(17);
        for (int i = 0; i < 12; i += 2) {
            if (i > 0) out.append(':');
            out.append(hex, i, i + 2);
        }
        return out.toString();
    }

    public static boolean validMac(String mac) {
        return normalizeMac(mac).matches("(?i)([0-9a-f]{2}:){5}[0-9a-f]{2}");
    }

    public static String randomMac() {
        java.util.Random random = new java.util.Random();
        StringBuilder sb = new StringBuilder("00:1A:79");
        for (int i = 0; i < 3; i++) {
            sb.append(':').append(String.format(Locale.US, "%02X", random.nextInt(256)));
        }
        return sb.toString();
    }

    private String userAgent() {
        if (profile.userAgent != null && !profile.userAgent.trim().isEmpty()) return profile.userAgent.trim();
        return prefs.userAgent();
    }

    private String cookieHeader() {
        StringBuilder sb = new StringBuilder();
        if (profile.mac != null && !profile.mac.isEmpty()) {
            sb.append("mac=").append(normalizeMac(profile.mac));
        }
        appendCookie(sb, "stb_lang", "en");
        appendCookie(sb, "timezone", TIMEZONE);
        for (Map.Entry<String, String> e : cookies.entrySet()) appendCookie(sb, e.getKey(), e.getValue());
        if (token != null && !token.isEmpty()) appendCookie(sb, "token", token);
        return sb.toString();
    }

    private static void appendCookie(StringBuilder sb, String key, String value) {
        if (value == null) return;
        if (sb.length() > 0) sb.append("; ");
        sb.append(key).append('=').append(value);
    }

    private void parseCookie(String header) {
        if (header == null) return;
        int semi = header.indexOf(';');
        String pair = semi >= 0 ? header.substring(0, semi) : header;
        int eq = pair.indexOf('=');
        if (eq <= 0) return;
        String name = pair.substring(0, eq).trim();
        String value = pair.substring(eq + 1).trim();
        if (!name.isEmpty() && !value.isEmpty()) cookies.put(name, value);
    }

    private static String enc(String value) {
        try {
            return URLEncoder.encode(value == null ? "" : value, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return "";
        }
    }

    private static String referer(String endpoint) {
        Uri uri = Uri.parse(endpoint);
        String path = uri.getPath();
        if (path == null) path = "/";
        int slash = path.lastIndexOf('/');
        String directory = slash >= 0 ? path.substring(0, slash + 1) : "/";
        if (directory.toLowerCase(Locale.US).endsWith("/server/")) {
            directory = directory.substring(0, directory.length() - 8);
        }
        if (directory.endsWith("/c/")) {
            return uri.getScheme() + "://" + uri.getAuthority() + directory;
        }
        return uri.getScheme() + "://" + uri.getAuthority() + directory + "c/";
    }

    private static String extractUrl(String value) {
        if (value == null) return null;
        String s = value.trim();
        s = s.replaceFirst("(?i)^(ffmpeg|ffrt|auto)\\s+", "").trim();
        Matcher m = URL_IN_TEXT.matcher(s);
        if (m.find()) return m.group().replace("\\/", "/");
        if (s.startsWith("\"") && s.endsWith("\"") && s.length() > 2) s = s.substring(1, s.length() - 1);
        return null;
    }

    private static boolean isLoopback(String url) {
        try {
            Uri uri = Uri.parse(url);
            String host = uri.getHost();
            return host == null || host.equalsIgnoreCase("localhost") || host.startsWith("127.")
                    || host.equals("0.0.0.0") || host.equals("::1");
        } catch (Exception e) {
            return true;
        }
    }

    public static String sha256(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest((value == null ? "" : value).getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format(Locale.US, "%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    /** Candidate portal endpoints, ordered by likelihood. */
    public static List<String> candidates(String input) {
        List<String> out = new ArrayList<>();
        if (input == null) return out;
        String raw = input.trim();
        if (raw.isEmpty()) return out;
        if (!raw.toLowerCase(Locale.US).startsWith("http://") && !raw.toLowerCase(Locale.US).startsWith("https://")) {
            raw = "http://" + raw;
        }
        int q = raw.indexOf('?');
        if (q >= 0) raw = raw.substring(0, q);
        while (raw.endsWith("/")) raw = raw.substring(0, raw.length() - 1);
        Uri uri = Uri.parse(raw);
        String scheme = uri.getScheme();
        String authority = uri.getAuthority();
        if (scheme == null || authority == null) return out;
        String origin = scheme + "://" + authority;
        String path = uri.getPath();
        if (path == null) path = "";
        String lower = path.toLowerCase(Locale.US);
        boolean php = lower.endsWith(".php");
        String dir = path;
        if (php) {
            int slash = dir.lastIndexOf('/');
            dir = slash >= 0 ? dir.substring(0, slash) : "";
        }
        while (dir.endsWith("/")) dir = dir.substring(0, dir.length() - 1);
        if (dir.toLowerCase(Locale.US).endsWith("/server")) {
            dir = dir.substring(0, dir.length() - 7);
        }
        Set<String> prefixes = new LinkedHashSet<>();
        if (php) {
            // exact endpoint first
            out.add(origin + path);
            int slash = path.lastIndexOf('/');
            String file = slash >= 0 ? path.substring(slash + 1) : path;
            String baseDir = slash >= 0 ? path.substring(0, slash) : "";
            out.add(origin + baseDir + "/portal.php");
            out.add(origin + baseDir + "/server/load.php");
            if (file.equalsIgnoreCase("portal.php")) out.add(origin + baseDir + "/server/load.php");
            if (file.equalsIgnoreCase("load.php")) out.add(origin + baseDir + "/portal.php");
        }
        prefixes.add(dir);
        prefixes.add("");
        prefixes.add("/c");
        prefixes.add("/stalker_portal");
        prefixes.add("/stalker_portal/c");
        prefixes.add("/portalstb/c");
        prefixes.add("/magLoadbalancer/c");
        prefixes.add("/ministra");
        prefixes.add("/ministra/c");
        for (String prefix : prefixes) {
            if (prefix == null) continue;
            String base = origin + prefix;
            out.add(base + "/portal.php");
            out.add(base + "/server/load.php");
        }
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String s : out) {
            String clean = s.replace("//portal.php", "/portal.php").replace("//server/load.php", "/server/load.php");
            if (!clean.isEmpty()) unique.add(clean);
        }
        return new ArrayList<>(unique);
    }

    private static class AuthException extends IOException {
        AuthException(String message) {
            super(message);
        }
    }
}
