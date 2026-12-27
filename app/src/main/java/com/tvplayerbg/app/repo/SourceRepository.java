package com.tvplayerbg.app.repo;

import android.content.Context;

import com.tvplayerbg.app.model.Category;
import com.tvplayerbg.app.model.Channel;
import com.tvplayerbg.app.model.EpgFeed;
import com.tvplayerbg.app.model.Profile;
import com.tvplayerbg.app.model.Programme;
import com.tvplayerbg.app.model.SourceData;
import com.tvplayerbg.app.net.EpgStore;
import com.tvplayerbg.app.net.M3uClient;
import com.tvplayerbg.app.net.StreamInfo;
import com.tvplayerbg.app.net.StalkerClient;
import com.tvplayerbg.app.net.XtreamClient;
import com.tvplayerbg.app.store.Prefs;
import com.tvplayerbg.app.util.Async;
import com.tvplayerbg.app.util.TextUtil;
import com.tvplayerbg.app.util.TimeUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/** Loads the active source, guide data and resolves playable streams. */
public class SourceRepository {
    public interface ChannelsCallback {
        void done(SourceData data, boolean cached, String error);
    }

    public interface EpgCallback {
        void done(EpgFeed feed, String error);
    }

    public interface DayCallback {
        void done(List<Programme> programmes, String error);
    }

    public interface StreamCallback {
        void done(StreamInfo info, String error);
    }

    public interface Listener {
        void onGuideUpdated();

        void onProviderGuideUpdated();
    }

    public static class ProgrammeResult {
        public final Channel channel;
        public final Programme programme;

        public ProgrammeResult(Channel channel, Programme programme) {
            this.channel = channel;
            this.programme = programme;
        }
    }

    private static SourceRepository instance;

    private final Context context;
    private final Prefs prefs;
    private final EpgStore epgStore;
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();
    private final AtomicBoolean loadingChannels = new AtomicBoolean();
    private final AtomicBoolean loadingEpg = new AtomicBoolean();
    private final Map<String, List<Programme>> providerCache = new ConcurrentHashMap<>();
    private final Map<String, Long> providerCacheAt = new ConcurrentHashMap<>();
    private final Map<String, Long> providerAttempt = new ConcurrentHashMap<>();
    private final Set<String> providerLoading = ConcurrentHashMap.newKeySet();
    private final Map<String, List<Programme>> dayCache = new ConcurrentHashMap<>();
    private final Set<String> dayLoading = ConcurrentHashMap.newKeySet();

    private SourceData data;
    private EpgFeed feed;
    private StalkerClient stalker;
    private Profile inFlightProfile;

    private SourceRepository(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = new Prefs(context);
        this.epgStore = new EpgStore(context);
    }

    public static synchronized SourceRepository get(Context context) {
        if (instance == null) instance = new SourceRepository(context);
        return instance;
    }

    public static synchronized SourceRepository peek() {
        return instance;
    }

    public void addListener(Listener listener) {
        if (listener != null && !listeners.contains(listener)) listeners.add(listener);
    }

    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    public Prefs prefs() {
        return prefs;
    }

    public boolean isLoadingChannels() {
        return loadingChannels.get();
    }

    public EpgStore epgStore() {
        return epgStore;
    }

    public Profile profile() {
        return prefs.activeProfile();
    }

    public SourceData data() {
        return data;
    }

    public EpgFeed epg() {
        return feed;
    }

    public List<Channel> channels() {
        return data == null ? Collections.emptyList() : data.channels;
    }

    public List<Category> categories() {
        return data == null ? Collections.emptyList() : data.categories;
    }

    public Channel findChannel(String key) {
        if (key == null) return null;
        for (Channel c : channels()) if (key.equals(c.key())) return c;
        return null;
    }

    public List<Channel> channelsFor(String categoryId) {
        List<Channel> all = channels();
        if (categoryId == null || Category.ALL.equals(categoryId)) return new ArrayList<>(all);
        List<Channel> out = new ArrayList<>();
        if (Category.FAVOURITES.equals(categoryId)) {
            Set<String> favs = prefs.favoritesFor(profile() == null ? "" : profile().id);
            for (Channel c : all) if (favs.contains(c.key())) out.add(c);
            return out;
        }
        for (Channel c : all) {
            if (categoryId.equals(c.groupKey())) out.add(c);
        }
        return out;
    }

    public List<Channel> searchChannels(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.getDefault());
        if (q.isEmpty()) return new ArrayList<>(channels());
        List<Channel> out = new ArrayList<>();
        for (Channel c : channels()) {
            if (c.safeName().toLowerCase(Locale.getDefault()).contains(q)
                    || (c.group != null && c.group.toLowerCase(Locale.getDefault()).contains(q))) {
                out.add(c);
            }
        }
        return out;
    }

    public boolean toggleFavorite(Channel channel) {
        Profile p = profile();
        if (p == null || channel == null) return false;
        boolean added = prefs.toggleFavorite(p, channel);
        channel.favorite = added;
        return added;
    }

    public boolean isFavorite(Channel channel) {
        Profile p = profile();
        return p != null && channel != null && prefs.isFavorite(p, channel);
    }

    // ---------------------------------------------------------------- channels

    public void loadActive(boolean force, ChannelsCallback callback) {
        Profile profile = prefs.activeProfile();
        if (profile == null) {
            Async.ui(() -> callback.done(null, false, "no_profile"));
            return;
        }
        SourceData cached = readCache(profile);
        if (cached != null) {
            applyFavorites(cached);
            data = cached;
            notifyChannels(cached, true, null);
            Async.ui(() -> callback.done(cached, true, null));
        }
        if (!loadingChannels.compareAndSet(false, true)) return;
        inFlightProfile = profile;
        if (!force && cached != null && System.currentTimeMillis() - cached.updatedAt < 10L * 60L * 1000L) {
            loadingChannels.set(false);
            ensureEpg(false);
            return;
        }
        Async.io(() -> {
            SourceData loaded = null;
            String error = null;
            try {
                loaded = fetch(profile);
                if (loaded != null && !loaded.channels.isEmpty()) {
                    writeCache(profile, loaded);
                }
            } catch (Exception e) {
                error = e.getMessage() == null ? "source_failed" : e.getMessage();
            } finally {
                loadingChannels.set(false);
            }
            final SourceData result = loaded;
            final String err = error;
            if (result != null) {
                applyFavorites(result);
                data = result;
                prefs.upsertProfile(profile);
                Async.ui(() -> {
                    notifyChannels(result, false, null);
                    callback.done(result, false, null);
                });
                ensureEpg(false);
            } else {
                Async.ui(() -> callback.done(data, data != null, err == null ? "source_failed" : err));
            }
        });
    }

    private SourceData fetch(Profile profile) throws Exception {
        SourceData out = new SourceData(profile);
        if (profile.isStalker()) {
            StalkerClient client = new StalkerClient(profile, prefs, com.tvplayerbg.app.net.Net.get(context));
            StalkerClient.Result result = client.connect();
            stalker = client;
            out.channels.addAll(result.channels);
            out.categories.addAll(result.categories);
            out.subscription = result.subscription;
            if (profile.subscription == null || profile.subscription.isEmpty()) profile.subscription = result.subscription;
        } else if (profile.isM3u()) {
            M3uClient.LoadResult result = new M3uClient(context, profile).load();
            if (result.parsed == null) throw new Exception(result.error == null ? "playlist_failed" : result.error);
            out.channels.addAll(result.parsed.channels);
            out.categories.addAll(result.parsed.categories);
            if (out.channels.isEmpty()) throw new Exception("no_channels");
        } else if (profile.isXtream()) {
            XtreamClient.Result result = new XtreamClient(context, profile).load();
            out.channels.addAll(result.channels);
            out.categories.addAll(result.categories);
            out.subscription = result.subscription;
        } else {
            throw new Exception("invalid_source_type");
        }
        out.updatedAt = System.currentTimeMillis();
        out.fromCache = false;
        if (out.categories.isEmpty()) out.categories.addAll(categoriesFrom(out.channels));
        return out;
    }

    private void applyFavorites(SourceData source) {
        if (source == null || source.profile == null) return;
        Set<String> favs = prefs.favoritesFor(source.profile.id);
        for (Channel c : source.channels) c.favorite = favs.contains(c.key());
    }

    private void notifyChannels(SourceData source, boolean cached, String error) {
        for (Listener l : listeners) {
            // Activities can read the repository directly; this hook is only for future extensions.
        }
    }

    public static List<Category> categoriesFrom(List<Channel> channels) {
        LinkedHashMap<String, Integer> counts = new LinkedHashMap<>();
        Map<String, String> names = new LinkedHashMap<>();
        for (Channel c : channels) {
            String id = c.groupKey();
            if (id == null || id.isEmpty()) id = "other";
            counts.put(id, counts.getOrDefault(id, 0) + 1);
            String name = c.group == null || c.group.trim().isEmpty() ? "Other" : c.group.trim();
            names.put(id, name);
        }
        List<Category> out = new ArrayList<>();
        Category all = new Category(Category.ALL, "All channels");
        all.count = channels.size();
        out.add(all);
        List<Category> rest = new ArrayList<>();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            Category c = new Category(e.getKey(), names.getOrDefault(e.getKey(), e.getKey()));
            c.count = e.getValue();
            rest.add(c);
        }
        rest.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        out.addAll(rest);
        return out;
    }

    // ---------------------------------------------------------------- guide

    public void ensureEpg(boolean force) {
        Profile profile = prefs.activeProfile();
        if (profile == null) return;
        if (!force && feed != null && epgStore.cached(profile) == feed) return;
        if (!loadingEpg.compareAndSet(false, true)) return;
        epgStore.load(profile, force, (loaded, source, cached, error) -> {
            loadingEpg.set(false);
            if (loaded != null) feed = loaded;
            for (Listener l : listeners) l.onGuideUpdated();
        });
    }

    public void loadEpgForced(EpgCallback callback) {
        Profile profile = prefs.activeProfile();
        if (profile == null) {
            callback.done(null, "no_profile");
            return;
        }
        epgStore.load(profile, true, (loaded, source, cached, error) -> {
            if (loaded != null) feed = loaded;
            callback.done(loaded, error);
            for (Listener l : listeners) l.onGuideUpdated();
        });
    }

    public Programme now(Channel channel) {
        if (channel == null) return null;
        String key = channel.key();
        List<Programme> cached = providerCache.get(key);
        long now = System.currentTimeMillis();
        if (cached != null) {
            for (Programme p : cached) if (p.liveAt(now)) return p;
        }
        if (feed != null) {
            Profile p = profile();
            int offset = p == null ? 0 : p.epgOffsetMinutes;
            Programme programme = feed.now(channel, offset, now);
            if (programme != null) return programme;
        }
        requestProviderEpg(channel);
        return null;
    }

    public Programme next(Channel channel) {
        if (channel == null) return null;
        long now = System.currentTimeMillis();
        String key = channel.key();
        List<Programme> cached = providerCache.get(key);
        if (cached != null) {
            for (Programme p : cached) if (p.start > now) return p;
        }
        if (feed != null) {
            Profile p = profile();
            int offset = p == null ? 0 : p.epgOffsetMinutes;
            Programme programme = feed.next(channel, offset, now);
            if (programme != null) return programme;
        }
        return null;
    }

    public void requestProviderEpg(Channel channel) {
        Profile profile = prefs.activeProfile();
        if (channel == null || profile == null) return;
        if (!(profile.isStalker() || profile.isXtream())) return;
        String key = channel.key();
        Long at = providerCacheAt.get(key);
        if (at != null && System.currentTimeMillis() - at < 10L * 60L * 1000L) return;
        Long attempted = providerAttempt.get(key);
        if (attempted != null && System.currentTimeMillis() - attempted < 60L * 1000L) return;
        if (!providerLoading.add(key)) return;
        providerAttempt.put(key, System.currentTimeMillis());
        Async.io(() -> {
            List<Programme> list = null;
            try {
                if (profile.isStalker()) {
                    StalkerClient client = stalker;
                    if (client == null) {
                        client = new StalkerClient(profile, prefs, com.tvplayerbg.app.net.Net.get(context));
                        client.ensureSession();
                        stalker = client;
                    }
                    list = client.shortEpg(channel, 8);
                } else if (profile.isXtream()) {
                    list = new XtreamClient(context, profile).shortEpg(channel, 8);
                }
            } catch (Exception ignored) {
            } finally {
                providerLoading.remove(key);
            }
            if (list != null && !list.isEmpty()) {
                providerCache.put(key, list);
                providerCacheAt.put(key, System.currentTimeMillis());
                Async.ui(() -> {
                    for (Listener l : listeners) l.onProviderGuideUpdated();
                });
            }
        });
    }

    public void loadDay(Channel channel, Calendar day, DayCallback callback) {
        if (channel == null) {
            callback.done(Collections.emptyList(), "no_channel");
            return;
        }
        String key = channel.key() + "|" + new java.text.SimpleDateFormat("yyyyMMdd", Locale.US).format(day.getTime());
        List<Programme> cached = dayCache.get(key);
        if (cached != null) {
            callback.done(cached, null);
            return;
        }
        if (!dayLoading.add(key)) return;
        Profile profile = prefs.activeProfile();
        Async.io(() -> {
            List<Programme> result = new ArrayList<>();
            String error = null;
            try {
                if (profile != null && profile.isStalker()) {
                    StalkerClient client = stalker;
                    if (client == null) {
                        client = new StalkerClient(profile, prefs, com.tvplayerbg.app.net.Net.get(context));
                        client.ensureSession();
                        stalker = client;
                    }
                    result = client.archiveTable(channel, day);
                } else if (profile != null && profile.isXtream()) {
                    result = new XtreamClient(context, profile).shortEpg(channel, 200);
                    result = filterDay(result, day);
                } else {
                    EpgFeed current = feed;
                    if (current == null) {
                        try {
                            epgStore.load(profile, false, (loaded, source, isCached, err) -> {
                            });
                        } catch (Exception ignored) {
                        }
                        current = epgStore.cached(profile);
                    }
                    if (current != null) {
                        int offset = profile == null ? 0 : profile.epgOffsetMinutes;
                        result = filterDay(current.programmesFor(channel, offset), day);
                    }
                }
                if (result.isEmpty()) {
                    EpgFeed current = feed;
                    if (current != null && profile != null) {
                        result = filterDay(current.programmesFor(channel, profile.epgOffsetMinutes), day);
                    }
                }
            } catch (Exception e) {
                error = e.getMessage();
            } finally {
                dayLoading.remove(key);
            }
            if (!result.isEmpty()) {
                result.sort((a, b) -> Long.compare(a.start, b.start));
                dayCache.put(key, result);
            }
            final List<Programme> out = result;
            final String err = error;
            Async.ui(() -> {
                callback.done(out, err);
                for (Listener l : listeners) l.onProviderGuideUpdated();
            });
        });
    }

    private static List<Programme> filterDay(List<Programme> input, Calendar day) {
        long start = TimeUtil.startOfDay(day.getTimeInMillis());
        long end = TimeUtil.addDays(start, 1);
        List<Programme> out = new ArrayList<>();
        for (Programme p : input) {
            if (p.end > start && p.start < end) out.add(p);
        }
        return out;
    }

    public boolean archivePlayable(Channel channel, Programme programme) {
        Profile profile = prefs.activeProfile();
        if (channel == null || programme == null || profile == null) return false;
        long now = System.currentTimeMillis();
        if (programme.end > now) return false;
        if (profile.isStalker()) {
            return programme.archive && channel.archiveHours > 0
                    && programme.start >= now - channel.archiveHours * 3600000L;
        }
        if (profile.isXtream()) {
            return channel.archiveHours > 0
                    && programme.start >= now - channel.archiveHours * 3600000L;
        }
        if (profile.isM3u()) {
            return channel.catchupSource != null && !channel.catchupSource.isEmpty()
                    && (channel.catchupDays <= 0 || programme.start >= now - channel.catchupDays * 86400000L);
        }
        return false;
    }

    public List<ProgrammeResult> searchProgrammes(String query, int limit) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.getDefault());
        if (q.isEmpty()) return Collections.emptyList();
        List<ProgrammeResult> out = new ArrayList<>();
        EpgFeed current = feed;
        if (current == null) return out;
        Profile profile = prefs.activeProfile();
        int offset = profile == null ? 0 : profile.epgOffsetMinutes;
        for (Channel channel : channels()) {
            List<Programme> list = current.programmesFor(channel, offset);
            for (Programme p : list) {
                if (p.title != null && p.title.toLowerCase(Locale.getDefault()).contains(q)) {
                    out.add(new ProgrammeResult(channel, p));
                    if (out.size() >= limit) return out;
                }
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- streams

    public void resolveLive(Channel channel, StreamCallback callback) {
        Profile profile = prefs.activeProfile();
        if (profile == null || channel == null) {
            callback.done(null, "no_source");
            return;
        }
        Async.io(() -> {
            try {
                StreamInfo info;
                if (profile.isStalker()) {
                    StalkerClient client = stalker;
                    if (client == null) {
                        client = new StalkerClient(profile, prefs, com.tvplayerbg.app.net.Net.get(context));
                        client.ensureSession();
                        stalker = client;
                    }
                    info = client.resolve(channel);
                } else if (profile.isXtream()) {
                    info = new XtreamClient(context, profile).resolve(channel);
                } else {
                    info = new M3uClient(context, profile).resolve(channel);
                }
                final StreamInfo result = info;
                Async.ui(() -> callback.done(result, null));
            } catch (Exception e) {
                final String error = e.getMessage() == null ? "no_stream" : e.getMessage();
                Async.ui(() -> callback.done(null, error));
            }
        });
    }

    public void resolveArchive(Channel channel, Programme programme, StreamCallback callback) {
        Profile profile = prefs.activeProfile();
        if (profile == null || channel == null || programme == null) {
            callback.done(null, "no_source");
            return;
        }
        Async.io(() -> {
            try {
                StreamInfo info;
                if (profile.isStalker()) {
                    StalkerClient client = stalker;
                    if (client == null) {
                        client = new StalkerClient(profile, prefs, com.tvplayerbg.app.net.Net.get(context));
                        client.ensureSession();
                        stalker = client;
                    }
                    info = client.resolveArchive(channel, programme);
                } else if (profile.isXtream()) {
                    info = new XtreamClient(context, profile).resolveArchive(channel, programme);
                } else {
                    info = new M3uClient(context, profile).resolveArchive(channel, programme);
                }
                final StreamInfo result = info;
                Async.ui(() -> callback.done(result, null));
            } catch (Exception e) {
                final String error = e.getMessage() == null ? "no_stream" : e.getMessage();
                Async.ui(() -> callback.done(null, error));
            }
        });
    }

    // ---------------------------------------------------------------- cache

    private File cacheFile(Profile profile) {
        File dir = new File(context.getFilesDir(), "sources");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, profile.id + ".json");
    }

    private void writeCache(Profile profile, SourceData source) {
        try {
            JSONObject root = new JSONObject();
            root.put("updatedAt", source.updatedAt);
            root.put("subscription", source.subscription == null ? "" : source.subscription);
            JSONArray arr = new JSONArray();
            for (Channel c : source.channels) arr.put(c.toJson());
            root.put("channels", arr);
            File file = cacheFile(profile);
            File temp = new File(file.getAbsolutePath() + ".tmp");
            try (FileOutputStream out = new FileOutputStream(temp)) {
                out.write(root.toString().getBytes("UTF-8"));
            }
            if (file.exists() && !file.delete()) {
                // overwrite below
            }
            if (!temp.renameTo(file)) {
                try (FileInputStream in = new FileInputStream(temp); FileOutputStream out = new FileOutputStream(file)) {
                    byte[] buffer = new byte[32768];
                    int n;
                    while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
                }
                temp.delete();
            }
        } catch (Exception ignored) {
        }
    }

    private SourceData readCache(Profile profile) {
        File file = cacheFile(profile);
        if (!file.exists()) return null;
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] data = new byte[(int) file.length()];
            int read = in.read(data);
            if (read <= 0) return null;
            JSONObject root = new JSONObject(new String(data, 0, read, "UTF-8"));
            SourceData source = new SourceData(profile);
            source.updatedAt = root.optLong("updatedAt", file.lastModified());
            source.subscription = root.optString("subscription", "");
            JSONArray arr = root.optJSONArray("channels");
            if (arr == null) return null;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) source.channels.add(Channel.fromJson(o));
            }
            if (source.channels.isEmpty()) return null;
            source.categories.addAll(categoriesFrom(source.channels));
            source.fromCache = true;
            return source;
        } catch (Exception e) {
            return null;
        }
    }

    public void reset() {
        data = null;
        feed = null;
        stalker = null;
        providerCache.clear();
        providerCacheAt.clear();
        providerAttempt.clear();
        dayCache.clear();
        providerLoading.clear();
        dayLoading.clear();
    }

    public void clearCache(Profile profile) {
        if (profile == null) return;
        File f = cacheFile(profile);
        if (f.exists() && !f.delete()) f.deleteOnExit();
        providerCache.clear();
        providerCacheAt.clear();
        dayCache.clear();
        data = null;
        feed = null;
    }

    public void clearAllCaches() {
        epgStore.clear();
        File dir = new File(context.getFilesDir(), "sources");
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) {
            if (!f.delete()) f.deleteOnExit();
        }
        providerCache.clear();
        providerCacheAt.clear();
        dayCache.clear();
        feed = null;
        data = null;
    }
}
