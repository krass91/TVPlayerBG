package com.tvplayerbg.app.net;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A resolved playback URL plus any HTTP headers required by the provider. */
public class StreamInfo {
    public final String url;
    public final Map<String, String> headers = new LinkedHashMap<>();
    public final List<String> alternatives = new ArrayList<>();

    public StreamInfo(String url) {
        this.url = url;
    }
}
