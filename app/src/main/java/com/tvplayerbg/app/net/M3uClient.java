package com.tvplayerbg.app.net;

import android.content.Context;

import com.tvplayerbg.app.model.Channel;
import com.tvplayerbg.app.model.Profile;
import com.tvplayerbg.app.model.Programme;
import com.tvplayerbg.app.store.Prefs;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** Loads M3U playlists and builds catch-up URLs. */
public class M3uClient {
    public static class LoadResult {
        public M3uParser.Result parsed;
        public boolean cached;
        public String error;
    }

    private static final long MAX_BYTES = 32L * 1024L * 1024L;

    private final Context context;
    private final Prefs prefs;
    private final Profile profile;

    public M3uClient(Context context, Profile profile) {
        this.context = context.getApplicationContext();
        this.prefs = new Prefs(context);
        this.profile = profile;
    }

    public LoadResult load() {
        LoadResult out = new LoadResult();
        if (profile.playlistText != null && !profile.playlistText.trim().isEmpty()) {
            out.parsed = M3uParser.parse(profile.playlistText);
            if (out.parsed.channels.isEmpty()) out.error = out.parsed.error;
            return out;
        }
        // Large or device-picked playlists are kept in an app-private file instead of SharedPreferences.
        if (profile.localPlaylist != null && !profile.localPlaylist.trim().isEmpty()) {
            File local = new File(profile.localPlaylist.trim());
            if (!local.isAbsolute()) local = new File(context.getFilesDir(), profile.localPlaylist.trim());
            try {
                byte[] bytes = read(local);
                out.parsed = M3uParser.parse(bytes);
                if (out.parsed.channels.isEmpty()) out.error = out.parsed.error;
            } catch (Exception e) {
                out.error = "empty_playlist";
            }
            return out;
        }
        if (profile.url == null || profile.url.trim().isEmpty()) {
            out.error = "no_playlist";
            return out;
        }
        File cache = cacheFile();
        byte[] data = null;
        try {
            data = download(profile.url);
            if (data != null && data.length > 0) {
                write(cache, data);
            }
        } catch (Exception e) {
            out.error = e.getMessage() == null ? "download_failed" : e.getMessage();
        }
        if (data == null && cache.exists()) {
            try {
                data = read(cache);
                out.cached = true;
                out.error = null;
            } catch (Exception ignored) {
            }
        }
        if (data == null || data.length == 0) {
            if (out.error == null) out.error = "empty_playlist";
            return out;
        }
        out.parsed = M3uParser.parse(data);
        if (out.parsed.channels.isEmpty()) out.error = out.parsed.error;
        return out;
    }

    private byte[] download(String url) throws Exception {
        Request request = new Request.Builder()
                .url(url)
                .header("User-Agent", prefs.userAgent())
                .header("Accept", "audio/x-mpegurl,application/x-mpegurl,text/plain,*/*")
                .build();
        Response response = Net.get(context).execute(request, prefs.insecureTls());
        try {
            if (!response.isSuccessful()) throw new Exception("HTTP " + response.code());
            ResponseBody body = response.body();
            if (body == null) throw new Exception("empty_body");
            InputStream in = body.byteStream();
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[32768];
            int n;
            long total = 0;
            while ((n = in.read(chunk)) > 0) {
                total += n;
                if (total > MAX_BYTES) throw new Exception("playlist_too_large");
                buffer.write(chunk, 0, n);
            }
            if (total < 8) throw new Exception("empty_playlist");
            return buffer.toByteArray();
        } finally {
            response.close();
        }
    }

    public StreamInfo resolve(Channel channel) throws Exception {
        if (channel == null || channel.url == null || channel.url.trim().isEmpty()) {
            throw new Exception("no_stream");
        }
        StreamInfo info = new StreamInfo(channel.url.trim());
        info.headers.put("User-Agent", prefs.userAgent());
        return info;
    }

    public StreamInfo resolveArchive(Channel channel, Programme programme) throws Exception {
        if (channel == null || programme == null) throw new Exception("no_programme");
        String template = channel.catchupSource;
        if (template == null || template.trim().isEmpty()) throw new Exception("no_catchup");
        String headersPart = null;
        int pipe = template.indexOf('|');
        if (pipe >= 0) {
            headersPart = template.substring(pipe + 1);
            template = template.substring(0, pipe);
        }
        template = template.trim();
        if (!template.toLowerCase(Locale.US).startsWith("http://")
                && !template.toLowerCase(Locale.US).startsWith("https://")) {
            String base = origin(channel.url);
            if (template.startsWith("/")) template = base + template;
            else template = base + "/" + template;
        }
        long start = programme.start;
        long end = programme.end;
        long durationMinutes = Math.max(1, (end - start) / 60000L);
        String startLocal = format(start, "yyyyMMddHHmmss", TimeZone.getDefault());
        String endLocal = format(end, "yyyyMMddHHmmss", TimeZone.getDefault());
        String startUtc = format(start, "yyyyMMddHHmmss", TimeZone.getTimeZone("UTC"));
        String endUtc = format(end, "yyyyMMddHHmmss", TimeZone.getTimeZone("UTC"));
        String startEpoch = String.valueOf(start / 1000L);
        String endEpoch = String.valueOf(end / 1000L);
        String y = format(start, "yyyy", TimeZone.getDefault());
        String mo = format(start, "MM", TimeZone.getDefault());
        String d = format(start, "dd", TimeZone.getDefault());
        String h = format(start, "HH", TimeZone.getDefault());
        String mi = format(start, "mm", TimeZone.getDefault());
        String s = format(start, "ss", TimeZone.getDefault());
        String[] channelIds = new String[]{channel.id, channel.tvgId, channel.name};
        String url = template;
        for (String id : channelIds) {
            if (id == null) continue;
            url = url.replace("{channel-id}", id).replace("${channel-id}", id)
                    .replace("{channel}", id).replace("${channel}", id);
        }
        url = url.replace("{start}", startLocal).replace("${start}", startLocal)
                .replace("{end}", endLocal).replace("${end}", endLocal)
                .replace("{utc}", startEpoch).replace("${utc}", startEpoch)
                .replace("{utcend}", endEpoch).replace("${utcend}", endEpoch)
                .replace("{lutc}", startEpoch).replace("${lutc}", startEpoch)
                .replace("{Y}", y).replace("{m}", mo).replace("{d}", d)
                .replace("{H}", h).replace("{M}", mi).replace("{S}", s)
                .replace("{duration}", String.valueOf(durationMinutes)).replace("${duration}", String.valueOf(durationMinutes));
        if (!url.toLowerCase(Locale.US).startsWith("http://") && !url.toLowerCase(Locale.US).startsWith("https://")) {
            throw new Exception("invalid_catchup");
        }
        StreamInfo info = new StreamInfo(url);
        info.headers.put("User-Agent", prefs.userAgent());
        if (headersPart != null) {
            for (String pair : headersPart.split("[&;]")) {
                int eq = pair.indexOf('=');
                if (eq > 0) info.headers.put(pair.substring(0, eq).trim(), pair.substring(eq + 1).trim());
            }
        }
        return info;
    }

    private File cacheFile() {
        File dir = new File(context.getFilesDir(), "playlists");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, M3uParser.hash(profile.url == null ? profile.id : profile.url) + ".m3u");
    }

    private static byte[] read(File file) throws Exception {
        try (InputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[32768];
            int n;
            while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
            return out.toByteArray();
        }
    }

    private static void write(File file, byte[] data) {
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(data);
        } catch (Exception ignored) {
        }
    }

    private static String origin(String url) {
        try {
            android.net.Uri uri = android.net.Uri.parse(url);
            return uri.getScheme() + "://" + uri.getAuthority();
        } catch (Exception e) {
            return "";
        }
    }

    private static String format(long millis, String pattern, TimeZone zone) {
        SimpleDateFormat f = new SimpleDateFormat(pattern, Locale.US);
        f.setTimeZone(zone);
        return f.format(new Date(millis));
    }
}
