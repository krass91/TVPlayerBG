package com.tvplayerbg.app.model;

import com.tvplayerbg.app.util.TextUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Parsed XMLTV guide with channel matching. */
public class EpgFeed {
    public String source;
    public final Map<String, String> channelNames = new LinkedHashMap<>();
    public final Map<String, List<Programme>> programmes = new HashMap<>();
    public final Map<String, String> index = new HashMap<>();
    private final Map<String, String> matchCache = new HashMap<>();

    public void finish() {
        for (List<Programme> list : programmes.values()) {
            list.sort((a, b) -> Long.compare(a.start, b.start));
        }
        index.clear();
        for (Map.Entry<String, String> e : channelNames.entrySet()) {
            String id = e.getKey();
            addIndex(TextUtil.normalize(id), id);
            addIndex(TextUtil.normalize(e.getValue()), id);
            addIndex(TextUtil.canonical(e.getValue()), id);
            addIndex(TextUtil.canonical(id), id);
        }
        for (String id : programmes.keySet()) {
            addIndex(TextUtil.normalize(id), id);
            if (!channelNames.containsKey(id)) addIndex(TextUtil.canonical(id), id);
        }
        matchCache.clear();
    }

    private void addIndex(String key, String id) {
        if (key == null || key.isEmpty()) return;
        String slot = "n:" + key;
        String current = index.get(slot);
        if (current == null) {
            index.put(slot, id);
        } else if (!current.equals(id)) {
            index.put(slot, "");
        }
        String canonical = TextUtil.canonical(key);
        if (!canonical.isEmpty()) {
            String cslot = "c:" + canonical;
            String ccurrent = index.get(cslot);
            if (ccurrent == null) index.put(cslot, id);
            else if (!ccurrent.equals(id)) index.put(cslot, "");
        }
    }

    public String match(Channel channel) {
        if (channel == null) return null;
        String cacheKey = channel.key() + "|" + channel.safeName();
        if (matchCache.containsKey(cacheKey)) return matchCache.get(cacheKey);
        String found = null;
        for (String id : new String[]{channel.epgId, channel.tvgId}) {
            if (id != null && !id.trim().isEmpty() && programmes.containsKey(id.trim())) {
                found = id.trim();
                break;
            }
        }
        if (found == null) {
            for (String name : new String[]{channel.tvgName, channel.name}) {
                if (name == null || name.trim().isEmpty()) continue;
                String hit = index.get("n:" + TextUtil.normalize(name));
                if (hit == null) hit = index.get("c:" + TextUtil.canonical(name));
                if (hit != null && !hit.isEmpty()) {
                    found = hit;
                    break;
                }
            }
        }
        matchCache.put(cacheKey, found);
        return found;
    }

    public List<Programme> programmesFor(Channel channel, int offsetMinutes) {
        String id = match(channel);
        List<Programme> list = id == null ? null : programmes.get(id);
        if (list == null) return Collections.emptyList();
        if (offsetMinutes == 0) return list;
        List<Programme> shifted = new ArrayList<>(list.size());
        long delta = offsetMinutes * 60000L;
        for (Programme p : list) {
            Programme copy = new Programme(p.channelKey, p.title, p.start - delta, p.end - delta);
            copy.description = p.description;
            copy.archive = p.archive;
            copy.id = p.id;
            shifted.add(copy);
        }
        return shifted;
    }

    public Programme now(Channel channel, int offsetMinutes, long now) {
        List<Programme> list = programmesFor(channel, offsetMinutes);
        for (Programme p : list) {
            if (p.start <= now && p.end > now) return p;
        }
        return null;
    }

    public Programme next(Channel channel, int offsetMinutes, long now) {
        List<Programme> list = programmesFor(channel, offsetMinutes);
        for (Programme p : list) {
            if (p.start > now) return p;
        }
        return null;
    }

    public Programme at(Channel channel, int offsetMinutes, long time) {
        List<Programme> list = programmesFor(channel, offsetMinutes);
        for (Programme p : list) {
            if (p.start <= time && p.end > time) return p;
        }
        return null;
    }

    public static String label(String id) {
        if (id == null) return "";
        return id.replace('_', ' ').replace('.', ' ').trim();
    }

    public int channelCount() {
        return programmes.size();
    }

    public int programmeCount() {
        int n = 0;
        for (List<Programme> list : programmes.values()) n += list.size();
        return n;
    }
}
