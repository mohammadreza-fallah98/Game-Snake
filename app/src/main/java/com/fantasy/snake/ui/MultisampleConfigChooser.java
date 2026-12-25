package com.fantasy.snake.ui;

import android.opengl.GLSurfaceView;

import javax.microedition.khronos.egl.EGL10;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.egl.EGLDisplay;

/** لبه‌های صاف (MSAA ×4) اگر دستگاه داشته باشد؛ وگرنه پیکربندی معمولی. */
public final class MultisampleConfigChooser implements GLSurfaceView.EGLConfigChooser {
    private static final int EGL_OPENGL_ES2_BIT = 4;

    @Override
    public EGLConfig chooseConfig(EGL10 egl, EGLDisplay display) {
        EGLConfig config = first(egl, display, 4);
        if (config == null) config = first(egl, display, 0);
        if (config == null) throw new IllegalStateException("No OpenGL ES 2.0 configuration available");
        return config;
    }

    private static EGLConfig first(EGL10 egl, EGLDisplay display, int samples) {
        int[] wanted = {
                EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 16, EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT,
                EGL10.EGL_SAMPLE_BUFFERS, samples > 0 ? 1 : 0, EGL10.EGL_SAMPLES, samples,
                EGL10.EGL_NONE};
        EGLConfig[] configs = new EGLConfig[1];
        int[] count = new int[1];
        boolean found = egl.eglChooseConfig(display, wanted, configs, 1, count) && count[0] > 0;
        return found ? configs[0] : null;
    }
}
