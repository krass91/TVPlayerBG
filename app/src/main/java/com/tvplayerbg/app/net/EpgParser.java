package com.tvplayerbg.app.net;

import android.util.Xml;

import com.tvplayerbg.app.model.EpgFeed;
import com.tvplayerbg.app.model.Programme;
import com.tvplayerbg.app.util.TimeUtil;

import org.xmlpull.v1.XmlPullParser;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Streaming XMLTV parser (no DTD/entity expansion). */
public final class EpgParser {
    private EpgParser() {
    }

    public static EpgFeed parse(InputStream input, long now) throws Exception {
        XmlPullParser parser = Xml.newPullParser();
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
        try {
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false);
        } catch (Exception ignored) {
        }
        parser.setInput(input, null);
        EpgFeed feed = new EpgFeed();
        String currentChannelId = null;
        String currentStart = null;
        String currentStop = null;
        int event = parser.getEventType();
        long min = now - 2L * 86400000L;
        long max = now + 16L * 86400000L;
        int programmes = 0;
        while (event != XmlPullParser.END_DOCUMENT && programmes < 500000) {
            if (event == XmlPullParser.START_TAG) {
                String name = parser.getName();
                if ("tv".equals(name)) {
                    // root
                } else if ("channel".equals(name)) {
                    String id = parser.getAttributeValue(null, "id");
                    if (id != null) {
                        String display = null;
                        int depth = parser.getDepth();
                        while ((event = parser.next()) != XmlPullParser.END_DOCUMENT) {
                            if (event == XmlPullParser.END_TAG && parser.getDepth() == depth && "channel".equals(parser.getName())) break;
                            if (event == XmlPullParser.START_TAG && "display-name".equals(parser.getName())) {
                                String text = safeText(parser);
                                if (text != null && !text.trim().isEmpty() && display == null) display = text.trim();
                            }
                        }
                        feed.channelNames.put(id, display == null ? id : display);
                        continue;
                    }
                } else if ("programme".equals(name)) {
                    currentChannelId = parser.getAttributeValue(null, "channel");
                    currentStart = parser.getAttributeValue(null, "start");
                    currentStop = parser.getAttributeValue(null, "stop");
                    String title = null;
                    String desc = null;
                    int depth = parser.getDepth();
                    while ((event = parser.next()) != XmlPullParser.END_DOCUMENT) {
                        if (event == XmlPullParser.END_TAG && parser.getDepth() == depth && "programme".equals(parser.getName())) break;
                        if (event == XmlPullParser.START_TAG) {
                            if ("title".equals(parser.getName())) title = safeText(parser);
                            else if ("desc".equals(parser.getName())) desc = safeText(parser);
                        }
                    }
                    long start = TimeUtil.parseXmltv(currentStart);
                    long end = TimeUtil.parseXmltv(currentStop);
                    if (currentChannelId != null && start > 0 && end > start && end >= min && start <= max) {
                        Programme p = new Programme(currentChannelId, title == null ? "" : title.trim(), start, end);
                        p.description = desc == null ? "" : desc.trim();
                        List<Programme> list = feed.programmes.get(currentChannelId);
                        if (list == null) {
                            list = new ArrayList<>();
                            feed.programmes.put(currentChannelId, list);
                        }
                        list.add(p);
                        programmes++;
                    }
                    continue;
                }
            }
            event = parser.next();
        }
        if (programmes == 0) throw new Exception("empty_epg");
        feed.finish();
        return feed;
    }

    private static String safeText(XmlPullParser parser) {
        try {
            String text = parser.nextText();
            return text == null ? null : text.trim();
        } catch (Exception e) {
            return null;
        }
    }
}
