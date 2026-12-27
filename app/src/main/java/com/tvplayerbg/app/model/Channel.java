package com.tvplayerbg.app.model;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

/** A live channel. */
public class Channel {
    public String id;
    public String name;
    public String number;
    public String logo;
    public String group;
    public String groupId;
    public String url;
    public String cmd;
    public String tvgId;
    public String tvgName;
    public String epgId;
    public String catchupSource;
    public int archiveHours;
    public int catchupDays;
    public boolean favorite;

    public Channel() {
    }

    public String key() {
        if (id != null && !id.isEmpty()) return id;
        if (cmd != null && !cmd.isEmpty()) return cmd;
        if (url != null && !url.isEmpty()) return url;
        return name == null ? "" : name.toLowerCase(Locale.ROOT);
    }

    public String safeName() {
        if (name != null && !name.trim().isEmpty()) return name.trim();
        return "Channel";
    }

    public String groupKey() {
        if (groupId != null && !groupId.isEmpty()) return groupId;
        if (group != null && !group.trim().isEmpty()) return group.trim();
        return "";
    }

    public Channel copy() {
        Channel c = new Channel();
        c.id = id;
        c.name = name;
        c.number = number;
        c.logo = logo;
        c.group = group;
        c.groupId = groupId;
        c.url = url;
        c.cmd = cmd;
        c.tvgId = tvgId;
        c.tvgName = tvgName;
        c.epgId = epgId;
        c.catchupSource = catchupSource;
        c.archiveHours = archiveHours;
        c.catchupDays = catchupDays;
        c.favorite = favorite;
        return c;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id == null ? "" : id);
            o.put("name", name == null ? "" : name);
            o.put("number", number == null ? "" : number);
            o.put("logo", logo == null ? "" : logo);
            o.put("group", group == null ? "" : group);
            o.put("groupId", groupId == null ? "" : groupId);
            o.put("url", url == null ? "" : url);
            o.put("cmd", cmd == null ? "" : cmd);
            o.put("tvgId", tvgId == null ? "" : tvgId);
            o.put("tvgName", tvgName == null ? "" : tvgName);
            o.put("epgId", epgId == null ? "" : epgId);
            o.put("catchupSource", catchupSource == null ? "" : catchupSource);
            o.put("archiveHours", archiveHours);
            o.put("catchupDays", catchupDays);
        } catch (JSONException ignored) {
        }
        return o;
    }

    public static Channel fromJson(JSONObject o) {
        Channel c = new Channel();
        c.id = o.optString("id", "");
        c.name = o.optString("name", "");
        c.number = o.optString("number", "");
        c.logo = o.optString("logo", "");
        c.group = o.optString("group", "");
        c.groupId = o.optString("groupId", "");
        c.url = o.optString("url", "");
        c.cmd = o.optString("cmd", "");
        c.tvgId = o.optString("tvgId", "");
        c.tvgName = o.optString("tvgName", "");
        c.epgId = o.optString("epgId", "");
        c.catchupSource = o.optString("catchupSource", "");
        c.archiveHours = o.optInt("archiveHours", 0);
        c.catchupDays = o.optInt("catchupDays", 0);
        return c;
    }
}
