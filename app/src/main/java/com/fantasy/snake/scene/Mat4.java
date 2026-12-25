package com.fantasy.snake.scene;

/** ماتریس‌های ستون‌محور OpenGL؛ بدون وابستگی به اندروید تا در تست JVM هم اجرا شود. */
public final class Mat4 {
    private Mat4() {
    }

    /** out = a * b. out نباید همان a یا b باشد. */
    public static void multiply(float[] out, float[] a, float[] b) {
        for (int column = 0; column < 4; column++) {
            for (int row = 0; row < 4; row++) {
                out[column * 4 + row] = a[row] * b[column * 4] + a[4 + row] * b[column * 4 + 1]
                        + a[8 + row] * b[column * 4 + 2] + a[12 + row] * b[column * 4 + 3];
            }
        }
    }

    /** shiftY تصویر را بدون چرخاندن دوربین بالا می‌برد (بر حسب NDC). */
    public static void perspective(float[] m, float fovYDegrees, float aspect, float near, float far, float shiftY) {
        float f = (float) (1.0 / Math.tan(Math.toRadians(fovYDegrees) / 2.0));
        for (int i = 0; i < 16; i++) m[i] = 0f;
        m[0] = f / aspect;
        m[5] = f;
        m[9] = -shiftY;
        m[10] = (far + near) / (near - far);
        m[11] = -1f;
        m[14] = 2f * far * near / (near - far);
    }

    /** نگاه از چشم به هدف با محور بالای +Y. */
    public static void lookAt(float[] m, float eyeX, float eyeY, float eyeZ, float targetX, float targetY, float targetZ) {
        float fx = targetX - eyeX, fy = targetY - eyeY, fz = targetZ - eyeZ;
        float length = (float) Math.sqrt(fx * fx + fy * fy + fz * fz);
        fx /= length;
        fy /= length;
        fz /= length;
        float sx = -fz, sz = fx;
        length = (float) Math.sqrt(sx * sx + sz * sz);
        sx /= length;
        sz /= length;
        float ux = -sz * fy, uy = sz * fx - sx * fz, uz = sx * fy;
        m[0] = sx;
        m[1] = ux;
        m[2] = -fx;
        m[3] = 0f;
        m[4] = 0f;
        m[5] = uy;
        m[6] = -fy;
        m[7] = 0f;
        m[8] = sz;
        m[9] = uz;
        m[10] = -fz;
        m[11] = 0f;
        m[12] = -(sx * eyeX + sz * eyeZ);
        m[13] = -(ux * eyeX + uy * eyeY + uz * eyeZ);
        m[14] = fx * eyeX + fy * eyeY + fz * eyeZ;
        m[15] = 1f;
    }

    /** انتقال × چرخش حول Y × مقیاس. */
    public static void model(float[] m, float x, float y, float z, float yaw, float sx, float sy, float sz) {
        float cos = (float) Math.cos(yaw), sin = (float) Math.sin(yaw);
        m[0] = cos * sx;
        m[1] = 0f;
        m[2] = -sin * sx;
        m[3] = 0f;
        m[4] = 0f;
        m[5] = sy;
        m[6] = 0f;
        m[7] = 0f;
        m[8] = sin * sz;
        m[9] = 0f;
        m[10] = cos * sz;
        m[11] = 0f;
        m[12] = x;
        m[13] = y;
        m[14] = z;
        m[15] = 1f;
    }

    /** مختصات clip (x, y, z, w) یک نقطه. */
    public static void transform(float[] out, float[] m, float x, float y, float z) {
        for (int row = 0; row < 4; row++) out[row] = m[row] * x + m[4 + row] * y + m[8 + row] * z + m[12 + row];
    }

    /** زاویه‌ی چرخشی که محور جلوی مدل (-Z) را روی بردار داده‌شده می‌گذارد. */
    public static float yawOf(float dirX, float dirZ) {
        return (float) Math.atan2(-dirX, -dirZ);
    }

    public static float wrapAngle(float angle) {
        float full = (float) (2.0 * Math.PI);
        float wrapped = angle % full;
        if (wrapped > Math.PI) wrapped -= full;
        if (wrapped < -Math.PI) wrapped += full;
        return wrapped;
    }
}
