package com.fantasy.snake.web;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Int8Array;
import org.teavm.jso.webgl.WebGLRenderingContext;

/** پل بین بازی و صفحه‌ی HTML (shell.js)؛ فایل‌ها پیش از main بارگذاری شده‌اند. */
final class Page {
    @JSFunctor
    interface Action extends JSObject {
        void run(String name, int value, String text);
    }

    private Page() {
    }

    @JSBody(params = "action", script = "shell.connect(action);")
    static native void connect(Action action);

    @JSBody(params = "key", script = "return assets.strings[lang][key];")
    static native String string(String key);

    @JSBody(params = "code", script = "return shell.setLanguage(code);")
    static native String setLanguage(String code);

    @JSBody(params = "name", script = "return assets.shaders[name];")
    static native String shader(String name);

    @JSBody(params = "name", script = "return assets.models[name];")
    static native Int8Array model(String name);

    @JSBody(params = "value", script = "return new Intl.NumberFormat(lang === 'fa' ? 'fa-IR' : 'en-US', "
            + "{useGrouping: true}).format(value);")
    static native String number(int value);

    @JSBody(params = "value", script = "return new Intl.NumberFormat(lang === 'fa' ? 'fa-IR' : 'en-US', "
            + "{minimumIntegerDigits: 2}).format(value);")
    static native String twoDigits(int value);

    @JSBody(params = {"key", "fallback"}, script = "return shell.read(key, fallback);")
    static native String read(String key, String fallback);

    @JSBody(params = {"key", "value"}, script = "shell.write(key, value);")
    static native void write(String key, String value);

    @JSBody(script = "return shell.gl();")
    static native WebGLRenderingContext gl();

    /** عرض و ارتفاع زمین بازی به dp و تعداد پیکسل هر dp. */
    @JSBody(script = "return shell.width;")
    static native double width();

    @JSBody(script = "return shell.height;")
    static native double height();

    @JSBody(script = "return shell.scale;")
    static native double scale();

    @JSBody(params = {"chase", "playing", "paused", "pausable", "muted"},
            script = "shell.controls(chase, playing, paused, pausable, muted);")
    static native void controls(boolean chase, boolean playing, boolean paused, boolean pausable, boolean muted);

    @JSBody(params = {"level", "stage", "unlocked", "language", "items"},
            script = "shell.openSettings(level, stage, unlocked, language, items);")
    static native void openSettings(int level, int stage, int unlocked, String language, String items);

    @JSBody(params = "name", script = "sound.play(name);")
    static native void play(String name);

    @JSBody(params = {"wanted", "rate"}, script = "sound.music(wanted, rate);")
    static native void music(boolean wanted, double rate);

    @JSBody(params = "muted", script = "sound.setMuted(muted);")
    static native void setMuted(boolean muted);

    @JSBody(params = "millis", script = "if (navigator.vibrate && navigator.userActivation "
            + "&& navigator.userActivation.hasBeenActive) navigator.vibrate(millis);")
    static native void vibrate(int millis);

    @JSBody(script = "return window.matchMedia('(prefers-reduced-motion: reduce)').matches;")
    static native boolean reducedMotion();
}
