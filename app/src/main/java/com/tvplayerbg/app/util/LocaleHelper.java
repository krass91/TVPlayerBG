package com.tvplayerbg.app.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.LocaleList;

import java.util.Locale;

public final class LocaleHelper {
    public static final String SYSTEM = "system";
    public static final String EN = "en";
    public static final String BG = "bg";

    private LocaleHelper() {
    }

    public static String saved(Context context) {
        return context.getSharedPreferences("tvplayerbg", Context.MODE_PRIVATE)
                .getString("language", SYSTEM);
    }

    public static Context wrap(Context context) {
        String language = saved(context);
        if (SYSTEM.equals(language) || language == null || language.isEmpty()) {
            return context;
        }
        Locale locale = new Locale(language);
        Locale.setDefault(locale);
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(locale);
        LocaleList list = new LocaleList(locale);
        if (android.os.Build.VERSION.SDK_INT >= 24) config.setLocales(list);
        return context.createConfigurationContext(config);
    }

    public static void applyToActivity(android.app.Activity activity) {
        String language = saved(activity);
        if (SYSTEM.equals(language) || language == null || language.isEmpty()) return;
        Locale locale = new Locale(language);
        Locale.setDefault(locale);
        Resources res = activity.getResources();
        Configuration config = new Configuration(res.getConfiguration());
        config.setLocale(locale);
        if (android.os.Build.VERSION.SDK_INT >= 24) config.setLocales(new LocaleList(locale));
        activity.applyOverrideConfiguration(config);
    }

    public static void save(Context context, String language) {
        SharedPreferences sp = context.getSharedPreferences("tvplayerbg", Context.MODE_PRIVATE);
        sp.edit().putString("language", language).apply();
    }
}
