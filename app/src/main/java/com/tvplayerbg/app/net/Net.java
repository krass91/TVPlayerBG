package com.tvplayerbg.app.net;

import android.content.Context;

import com.tvplayerbg.app.store.Prefs;

import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.Collections;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSession;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/** Shared HTTP clients. */
public class Net {
    private static Net instance;

    private final OkHttpClient secure;
    private final OkHttpClient insecure;
    private final Prefs prefs;

    private Net(Context context) {
        prefs = new Prefs(context);
        secure = base(new OkHttpClient.Builder()).build();
        OkHttpClient.Builder b = base(new OkHttpClient.Builder());
        try {
            final TrustManager[] trustAll = new TrustManager[]{new X509TrustManager() {
                @Override
                public void checkClientTrusted(X509Certificate[] chain, String authType) {
                }

                @Override
                public void checkServerTrusted(X509Certificate[] chain, String authType) {
                }

                @Override
                public X509Certificate[] getAcceptedIssuers() {
                    return new X509Certificate[0];
                }
            }};
            SSLContext ssl = SSLContext.getInstance("TLS");
            ssl.init(null, trustAll, new SecureRandom());
            b.sslSocketFactory(ssl.getSocketFactory(), (X509TrustManager) trustAll[0]);
            b.hostnameVerifier(new HostnameVerifier() {
                @Override
                public boolean verify(String hostname, SSLSession session) {
                    return true;
                }
            });
        } catch (Exception ignored) {
        }
        insecure = b.build();
    }

    private static OkHttpClient.Builder base(OkHttpClient.Builder b) {
        return b.connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(35, TimeUnit.SECONDS)
                .writeTimeout(35, TimeUnit.SECONDS)
                .callTimeout(75, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .followRedirects(true)
                .followSslRedirects(true);
    }

    public static synchronized Net get(Context context) {
        if (instance == null) instance = new Net(context.getApplicationContext());
        return instance;
    }

    public OkHttpClient client(boolean allowInvalid) {
        return allowInvalid || prefs.insecureTls() ? insecure : secure;
    }

    public OkHttpClient client() {
        return client(false);
    }

    public Response execute(Request request, boolean allowInvalid) throws Exception {
        return client(allowInvalid).newCall(request).execute();
    }
}
