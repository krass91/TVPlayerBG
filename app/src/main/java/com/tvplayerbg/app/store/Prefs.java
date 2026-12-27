package com.tvplayerbg.app.store;

import android.content.Context;
import android.content.SharedPreferences;

import com.tvplayerbg.app.model.Channel;
import com.tvplayerbg.app.model.Profile;
import com.tvplayerbg.app.util.LocaleHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Local settings and source profiles. Everything stays on the device. */
public class Prefs {
    public static final String DEFAULT_EPG = "";
    public static final String BACKUP_EPG = "";
    public static final String DEFAULT_UA =
            "Mozilla/5.0 (QtEmbedded; U; Linux; C) AppleWebKit/533.3 (KHTML, like Gecko) MAG250 stbapp ver: 4 rev: 1812";

    private final SharedPreferences sp;

    public Prefs(Context context) {
        sp = context.getApplicationContext().getSharedPreferences("tvplayerbg", Context.MODE_PRIVATE);
    }

    public List<Profile> profiles() {
        List<Profile> out = new ArrayList<>();
        String raw = sp.getString("profiles", "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(Profile.fromJson(o));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public void saveProfiles(List<Profile> profiles) {
        JSONArray arr = new JSONArray();
        for (Profile p : profiles) arr.put(p.toJson());
        sp.edit().putString("profiles", arr.toString()).apply();
    }

    public Profile profile(String id) {
        if (id == null) return null;
        for (Profile p : profiles()) if (id.equals(p.id)) return p;
        return null;
    }

    public Profile activeProfile() {
        return profile(sp.getString("activeProfile", ""));
    }

    public void setActiveProfile(String id) {
        sp.edit().putString("activeProfile", id == null ? "" : id).apply();
    }

    public void upsertProfile(Profile profile) {
        if (profile == null) return;
        List<Profile> list = profiles();
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(profile.id)) {
                list.set(i, profile);
                found = true;
                break;
            }
        }
        if (!found) list.add(profile);
        saveProfiles(list);
    }

    public void deleteProfile(String id) {
        List<Profile> list = profiles();
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).id.equals(id)) list.remove(i);
        }
        saveProfiles(list);
        if (id != null && id.equals(sp.getString("activeProfile", ""))) {
            setActiveProfile(list.isEmpty() ? "" : list.get(0).id);
        }
        clearFavorites(id);
        sp.edit().remove("lastChannel:" + id).apply();
    }

    public String lastProfileId() {
        return sp.getString("activeProfile", "");
    }

    public void setLastChannel(String profileId, String channelKey) {
        if (profileId == null || channelKey == null) return;
        sp.edit().putString("lastChannel:" + profileId, channelKey).apply();
    }

    public String lastChannel(String profileId) {
        if (profileId == null) return "";
        return sp.getString("lastChannel:" + profileId, "");
    }

    /** Most recently watched channel keys, newest first. */
    public List<String> recentChannels(String profileId) {
        List<String> out = new ArrayList<>();
        if (profileId == null) return out;
        try {
            JSONArray arr = new JSONArray(sp.getString("recentChannels:" + profileId, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                String key = arr.optString(i, "");
                if (!key.isEmpty() && !out.contains(key)) out.add(key);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public void pushRecentChannel(String profileId, String channelKey) {
        if (profileId == null || channelKey == null || channelKey.isEmpty()) return;
        List<String> list = recentChannels(profileId);
        list.remove(channelKey);
        list.add(0, channelKey);
        while (list.size() > 24) list.remove(list.size() - 1);
        JSONArray arr = new JSONArray();
        for (String key : list) arr.put(key);
        sp.edit().putString("recentChannels:" + profileId, arr.toString()).apply();
    }

    public void clearRecentChannels(String profileId) {
        if (profileId == null) return;
        sp.edit().remove("recentChannels:" + profileId).apply();
    }

    public boolean isFavorite(Profile profile, Channel channel) {
        if (profile == null || channel == null) return false;
        return favorites().contains(profile.id + "\u0001" + channel.key());
    }

    public boolean toggleFavorite(Profile profile, Channel channel) {
        if (profile == null || channel == null) return false;
        String key = profile.id + "\u0001" + channel.key();
        Set<String> set = favorites();
        boolean added;
        if (set.contains(key)) {
            set.remove(key);
            added = false;
        } else {
            set.add(key);
            added = true;
        }
        sp.edit().putStringSet("favorites", set).apply();
        return added;
    }

    public Set<String> favorites() {
        Set<String> stored = sp.getStringSet("favorites", null);
        return stored == null ? new HashSet<>() : new HashSet<>(stored);
    }

    public Set<String> favoritesFor(String profileId) {
        Set<String> out = new HashSet<>();
        if (profileId == null) return out;
        String prefix = profileId + "\u0001";
        for (String key : favorites()) {
            if (key.startsWith(prefix)) out.add(key.substring(prefix.length()));
        }
        return out;
    }

    private void clearFavorites(String profileId) {
        if (profileId == null) return;
        String prefix = profileId + "\u0001";
        Set<String> set = favorites();
        set.removeIf(key -> key.startsWith(prefix));
        sp.edit().putStringSet("favorites", set).apply();
    }

    // ---------------------------------------------------------------- settings

    public String language() {
        return sp.getString("language", LocaleHelper.SYSTEM);
    }

    public void setLanguage(String value) {
        sp.edit().putString("language", value == null ? LocaleHelper.SYSTEM : value).apply();
    }

    public int bufferMs() {
        return sp.getInt("bufferMs", 1800);
    }

    public void setBufferMs(int value) {
        sp.edit().putInt("bufferMs", value).apply();
    }

    public int aspect() {
        return sp.getInt("aspect", 0);
    }

    public void setAspect(int value) {
        sp.edit().putInt("aspect", value).apply();
    }

    /** auto = ExoPlayer first, automatic MPV fallback; exo = ExoPlayer only; mpv = MPV for everything. */
    public String playbackEngine() {
        String value = sp.getString("playbackEngine", "auto");
        if (!"exo".equals(value) && !"mpv".equals(value)) value = "auto";
        return value;
    }

    public void setPlaybackEngine(String value) {
        String v = "exo".equals(value) || "mpv".equals(value) ? value : "auto";
        sp.edit().putString("playbackEngine", v).apply();
    }

    public boolean autoPlayLast() {
        return sp.getBoolean("autoPlayLast", false);
    }

    public void setAutoPlayLast(boolean value) {
        sp.edit().putBoolean("autoPlayLast", value).apply();
    }

    public boolean showNumbers() {
        return sp.getBoolean("showNumbers", true);
    }

    public void setShowNumbers(boolean value) {
        sp.edit().putBoolean("showNumbers", value).apply();
    }

    public boolean insecureTls() {
        return sp.getBoolean("insecureTls", false);
    }

    public void setInsecureTls(boolean value) {
        sp.edit().putBoolean("insecureTls", value).apply();
    }

    public String userAgent() {
        String ua = sp.getString("userAgent", "");
        return ua == null || ua.trim().isEmpty() ? DEFAULT_UA : ua;
    }

    public void setUserAgent(String value) {
        sp.edit().putString("userAgent", value == null ? "" : value).apply();
    }

    public String defaultEpg() {
        String value = sp.getString("defaultEpg", DEFAULT_EPG);
        return value == null ? "" : value;
    }

    public void setDefaultEpg(String value) {
        sp.edit().putString("defaultEpg", value == null ? "" : value).apply();
    }

    public boolean guideDirty() {
        return sp.getBoolean("guideDirty", false);
    }

    public void setGuideDirty(boolean value) {
        sp.edit().putBoolean("guideDirty", value).apply();
    }

    public void clearAll() {
        sp.edit().clear().apply();
    }
}
