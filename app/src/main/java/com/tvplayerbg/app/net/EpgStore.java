package com.tvplayerbg.app.net;

import android.content.Context;

import com.tvplayerbg.app.model.EpgFeed;
import com.tvplayerbg.app.model.Profile;
import com.tvplayerbg.app.store.Prefs;
import com.tvplayerbg.app.util.Async;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.zip.GZIPInputStream;

import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** Downloads and caches XMLTV guides. */
public class EpgStore {
    public interface Callback {
        void done(EpgFeed feed, String source, boolean cached, String error);
    }

    private static final long MAX_BYTES = 90L * 1024L * 1024L;
    private static final long FRESH_MS = 6L * 3600L * 1000L;

    private final Context context;
    private final Prefs prefs;
    private final File dir;
    private final ConcurrentHashMap<String, EpgFeed> memory = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> loadedAt = new ConcurrentHashMap<>();
    private final Set<String> loading = ConcurrentHashMap.newKeySet();
    private final ConcurrentHashMap<String, List<Callback>> waiters = new ConcurrentHashMap<>();

    public EpgStore(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = new Prefs(context);
        dir = new File(this.context.getFilesDir(), "epg");
        if (!dir.exists()) dir.mkdirs();
    }

    public String urlFor(Profile profile) {
        if (profile == null) return prefs.defaultEpg();
        if (profile.epgUrl != null && !profile.epgUrl.trim().isEmpty()) return profile.epgUrl.trim();
        if (profile.isXtream()) {
            String xtream = XtreamClient.xmltvUrl(profile);
            if (xtream != null) return xtream;
        }
        return prefs.defaultEpg();
    }

    public EpgFeed cached(Profile profile) {
        String url = urlFor(profile);
        if (url == null) return null;
        return memory.get(url);
    }

    public EpgFeed cached(String url) {
        return url == null ? null : memory.get(url);
    }

    public void load(Profile profile, boolean force, Callback callback) {
        String url = urlFor(profile);
        if (url == null || url.trim().isEmpty()) {
            Async.ui(() -> callback.done(null, null, false, "no_epg_url"));
            return;
        }
        url = url.trim();
        EpgFeed inMemory = memory.get(url);
        Long at = loadedAt.get(url);
        final String requested = url;
        if (!force && inMemory != null && at != null && System.currentTimeMillis() - at < FRESH_MS) {
            final EpgFeed feed = inMemory;
            Async.ui(() -> callback.done(feed, requested, true, null));
            return;
        }
        // Single-flight per URL: extra callers (for example a manual "refresh EPG" pressed while
        // the automatic load is running) join this download and all receive its result.
        if (!loading.add(url)) {
            List<Callback> list = waiters.get(url);
            if (list == null) {
                List<Callback> created = new CopyOnWriteArrayList<>();
                List<Callback> existing = waiters.putIfAbsent(url, created);
                list = existing != null ? existing : created;
            }
            list.add(callback);
            return;
        }
        final String source = requested;
        Async.io(() -> {
            EpgFeed result = null;
            String error = null;
            boolean cached = false;
            File cache = cacheFile(source);
            try {
                if (source.startsWith("file://")) {
                    // Local EPG file chosen from device storage: copy it into the EPG cache and parse
                    // it directly (XMLTV .xml or gzip .xml.gz — parseFile detects gzip by magic bytes).
                    File local = localFileOf(source);
                    if (local == null || !local.exists()) throw new Exception("epg_file_missing");
                    copyLocalToCache(local, cache);
                    result = parseFile(cache);
                } else if (!force && cache.exists() && System.currentTimeMillis() - cache.lastModified() < FRESH_MS) {
                    try {
                        result = parseFile(cache);
                        cached = true;
                    } catch (Exception ignored) {
                        result = null;
                    }
                }
                if (result == null) {
                    try {
                        result = download(source, cache);
                    } catch (Exception first) {
                        if (source.equals(Prefs.DEFAULT_EPG)) {
                            try {
                                result = download(Prefs.BACKUP_EPG, cache);
                            } catch (Exception second) {
                                throw first;
                            }
                        } else {
                            throw first;
                        }
                    }
                }
                if (result != null) {
                    memory.put(source, result);
                    loadedAt.put(source, System.currentTimeMillis());
                }
            } catch (Exception e) {
                error = e.getMessage() == null ? "epg_failed" : e.getMessage();
                if (inMemory != null) result = inMemory;
                else if (cache.exists()) {
                    try {
                        result = parseFile(cache);
                        cached = true;
                        error = null;
                    } catch (Exception ignored) {
                    }
                }
            } finally {
                loading.remove(source);
            }
            final EpgFeed feed = result;
            final String err = error;
            final boolean usedCache = cached;
            Async.ui(() -> {
                callback.done(feed, source, usedCache, err);
                List<Callback> queued = waiters.remove(source);
                if (queued != null) {
                    for (Callback cb : queued) cb.done(feed, source, usedCache, err);
                }
            });
        });
    }

    private File localFileOf(String url) {
        try {
            String path = android.net.Uri.parse(url).getPath();
            if (path == null) path = url.substring("file://".length());
            return new File(path);
        } catch (Exception e) {
            return null;
        }
    }

    private void copyLocalToCache(File src, File cache) throws Exception {
        long total = 0;
        File temp = new File(cache.getAbsolutePath() + ".tmp");
        try (InputStream in = new FileInputStream(src); OutputStream out = new BufferedOutputStream(new FileOutputStream(temp), 65536)) {
            byte[] buffer = new byte[65536];
            int n;
            while ((n = in.read(buffer)) > 0) {
                total += n;
                if (total > MAX_BYTES) throw new Exception("epg_too_large");
                out.write(buffer, 0, n);
            }
        }
        if (total < 16) {
            temp.delete();
            throw new Exception("epg_empty");
        }
        if (cache.exists() && !cache.delete()) {
            // Overwritten below on most storage.
        }
        if (!temp.renameTo(cache)) {
            try (InputStream in = new FileInputStream(temp); OutputStream out = new FileOutputStream(cache)) {
                byte[] buffer = new byte[65536];
                int n;
                while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
            }
            temp.delete();
        }
        cache.setLastModified(System.currentTimeMillis());
    }

    private EpgFeed parseFile(File file) throws Exception {
        try (InputStream raw = new BufferedInputStream(new FileInputStream(file), 65536)) {
            InputStream in = raw;
            raw.mark(2);
            int a = raw.read();
            int b = raw.read();
            raw.reset();
            if (a == 0x1f && b == 0x8b) in = new GZIPInputStream(raw, 65536);
            return EpgParser.parse(in, System.currentTimeMillis());
        }
    }

    private EpgFeed download(String url, File cache) throws Exception {
        Request request = new Request.Builder()
                .url(url)
                .header("User-Agent", prefs.userAgent())
                .header("Accept", "application/xml,text/xml,*/*")
                .build();
        Response response = Net.get(context).execute(request, prefs.insecureTls());
        if (!response.isSuccessful()) {
            response.close();
            throw new Exception("HTTP " + response.code());
        }
        ResponseBody body = response.body();
        if (body == null) {
            response.close();
            throw new Exception("empty_body");
        }
        File temp = new File(cache.getAbsolutePath() + ".tmp");
        long total = 0;
        try (InputStream in = body.byteStream(); OutputStream out = new BufferedOutputStream(new FileOutputStream(temp), 65536)) {
            byte[] buffer = new byte[65536];
            int n;
            while ((n = in.read(buffer)) > 0) {
                total += n;
                if (total > MAX_BYTES) throw new Exception("epg_too_large");
                out.write(buffer, 0, n);
            }
        } finally {
            response.close();
        }
        if (total < 64) throw new Exception("epg_empty");
        if (cache.exists() && !cache.delete()) {
            // Replace below; if deletion fails Android still allows overwrite on most storage.
        }
        if (!temp.renameTo(cache)) {
            try (InputStream in = new FileInputStream(temp); OutputStream out = new FileOutputStream(cache)) {
                byte[] buffer = new byte[65536];
                int n;
                while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
            }
            temp.delete();
        }
        cache.setLastModified(System.currentTimeMillis());
        return parseFile(cache);
    }

    public void clear() {
        memory.clear();
        loadedAt.clear();
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) {
            if (!f.delete()) f.deleteOnExit();
        }
        prefs.setGuideDirty(true);
    }

    public File dir() {
        return dir;
    }

    public static String hash(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(value.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format(Locale.US, "%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(value.hashCode());
        }
    }

    private File cacheFile(String url) {
        return new File(dir, hash(url) + ".xml");
    }

    public long cacheTime(String url) {
        File f = cacheFile(url);
        return f.exists() ? f.lastModified() : 0;
    }
}
