package com.fantasy.snake.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;

import java.util.Locale;

/** زبان انتخابی بازی؛ «خودکار» از زبان گوشی پیروی می‌کند. */
public final class AppLanguage {
    /** ترتیب همان ترتیب فهرست تنظیمات است. */
    public static final String[] CODES = {"", "fa", "en"};

    private AppLanguage() {
    }

    public static int indexOf(String code) {
        for (int i = 0; i < CODES.length; i++) {
            if (CODES[i].equals(code)) return i;
        }
        return 0;
    }

    /** Context با زبان و جهت انتخابی؛ اعداد هم با همان زبان نوشته می‌شوند. */
    public static Context apply(Context base, String code) {
        Locale locale = "fa".equals(code) ? new Locale("fa", "IR")
                : "en".equals(code) ? Locale.US
                : Resources.getSystem().getConfiguration().getLocales().get(0);
        Locale.setDefault(locale);
        Configuration configuration = new Configuration(base.getResources().getConfiguration());
        configuration.setLocale(locale);
        configuration.setLayoutDirection(locale);
        return base.createConfigurationContext(configuration);
    }
}
