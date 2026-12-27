package com.tvplayerbg.app.model;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;
import java.util.UUID;

/** A saved IPTV source (Stalker/MAG portal, M3U playlist or Xtream Codes account). */
public class Profile {
    public static final String TYPE_STALKER = "stalker";
    public static final String TYPE_M3U = "m3u";
    public static final String TYPE_XTREAM = "xtream";

    public String id;
    public String name;
    public String type;
    public String url;
    public String mac;
    public String username;
    public String password;
    public String epgUrl;
    public String httpMethod = "POST";
    public String resolvedUrl;
    public String playlistText;
    /** App-private file (relative to filesDir) holding a large or device-picked M3U playlist. */
    public String localPlaylist;
    public String localPlaylistName;
    public String userAgent;
    public int epgOffsetMinutes;
    public long updatedAt;
    public String subscription;
    public boolean insecureTls;

    public Profile() {
        id = UUID.randomUUID().toString().replace("-", "");
        type = TYPE_STALKER;
    }

    public static Profile create(String type) {
        Profile p = new Profile();
        p.type = type == null ? TYPE_STALKER : type;
        return p;
    }

    public boolean isStalker() {
        return TYPE_STALKER.equals(type);
    }

    public boolean isM3u() {
        return TYPE_M3U.equals(type);
    }

    public boolean isXtream() {
        return TYPE_XTREAM.equals(type);
    }

    public String typeLabel() {
        if (isM3u()) return "M3U";
        if (isXtream()) return "XTREAM";
        return "MAG";
    }

    public String displayName() {
        if (name != null && !name.trim().isEmpty()) return name.trim();
        try {
            if (url != null && !url.isEmpty()) {
                String host = android.net.Uri.parse(url).getHost();
                if (host != null && !host.isEmpty()) return host;
            }
        } catch (Exception ignored) {
        }
        return "Source";
    }

    public boolean usesPost() {
        return !"GET".equalsIgnoreCase(httpMethod);
    }

    public Profile copy() {
        Profile p = new Profile();
        p.id = id;
        p.name = name;
        p.type = type;
        p.url = url;
        p.mac = mac;
        p.username = username;
        p.password = password;
        p.epgUrl = epgUrl;
        p.httpMethod = httpMethod;
        p.resolvedUrl = resolvedUrl;
        p.playlistText = playlistText;
        p.localPlaylist = localPlaylist;
        p.localPlaylistName = localPlaylistName;
        p.userAgent = userAgent;
        p.epgOffsetMinutes = epgOffsetMinutes;
        p.updatedAt = updatedAt;
        p.subscription = subscription;
        p.insecureTls = insecureTls;
        return p;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("name", name == null ? "" : name);
            o.put("type", type);
            o.put("url", url == null ? "" : url);
            o.put("mac", mac == null ? "" : mac);
            o.put("username", username == null ? "" : username);
            o.put("password", password == null ? "" : password);
            o.put("epgUrl", epgUrl == null ? "" : epgUrl);
            o.put("httpMethod", httpMethod == null ? "POST" : httpMethod);
            o.put("resolvedUrl", resolvedUrl == null ? "" : resolvedUrl);
            o.put("playlistText", playlistText == null ? "" : playlistText);
            o.put("localPlaylist", localPlaylist == null ? "" : localPlaylist);
            o.put("localPlaylistName", localPlaylistName == null ? "" : localPlaylistName);
            o.put("userAgent", userAgent == null ? "" : userAgent);
            o.put("epgOffsetMinutes", epgOffsetMinutes);
            o.put("updatedAt", updatedAt);
            o.put("subscription", subscription == null ? "" : subscription);
            o.put("insecureTls", insecureTls);
        } catch (JSONException ignored) {
        }
        return o;
    }

    public static Profile fromJson(JSONObject o) {
        Profile p = new Profile();
        p.id = o.optString("id", p.id);
        p.name = o.optString("name", "");
        p.type = o.optString("type", TYPE_STALKER);
        p.url = o.optString("url", "");
        p.mac = o.optString("mac", "");
        p.username = o.optString("username", "");
        p.password = o.optString("password", "");
        p.epgUrl = o.optString("epgUrl", "");
        p.httpMethod = o.optString("httpMethod", "POST");
        p.resolvedUrl = o.optString("resolvedUrl", "");
        p.playlistText = o.optString("playlistText", "");
        p.localPlaylist = o.optString("localPlaylist", "");
        p.localPlaylistName = o.optString("localPlaylistName", "");
        p.userAgent = o.optString("userAgent", "");
        p.epgOffsetMinutes = o.optInt("epgOffsetMinutes", 0);
        p.updatedAt = o.optLong("updatedAt", 0);
        p.subscription = o.optString("subscription", "");
        p.insecureTls = o.optBoolean("insecureTls", false);
        if (p.type == null || p.type.isEmpty()) p.type = TYPE_STALKER;
        return p;
    }

    public String cacheKey() {
        return String.format(Locale.US, "%s-%s", type, id);
    }
}
