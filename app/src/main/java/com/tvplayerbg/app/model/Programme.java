package com.tvplayerbg.app.model;

import org.json.JSONObject;

/** One programme in the guide. Times are UTC milliseconds. */
public class Programme {
    public String id;
    public String channelKey;
    public String title;
    public String description;
    public long start;
    public long end;
    public boolean archive;
    public String cmd;

    public Programme() {
    }

    public Programme(String channelKey, String title, long start, long end) {
        this.channelKey = channelKey;
        this.title = title;
        this.start = start;
        this.end = end;
    }

    public boolean liveAt(long now) {
        return start <= now && end > now;
    }

    public long duration() {
        return Math.max(0, end - start);
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id == null ? "" : id);
            o.put("channelKey", channelKey == null ? "" : channelKey);
            o.put("title", title == null ? "" : title);
            o.put("description", description == null ? "" : description);
            o.put("start", start);
            o.put("end", end);
            o.put("archive", archive);
            o.put("cmd", cmd == null ? "" : cmd);
        } catch (Exception ignored) {
        }
        return o;
    }

    public static Programme fromJson(JSONObject o) {
        Programme p = new Programme();
        p.id = o.optString("id", "");
        p.channelKey = o.optString("channelKey", "");
        p.title = o.optString("title", "");
        p.description = o.optString("description", "");
        p.start = o.optLong("start", 0);
        p.end = o.optLong("end", 0);
        p.archive = o.optBoolean("archive", false);
        p.cmd = o.optString("cmd", "");
        return p;
    }
}
