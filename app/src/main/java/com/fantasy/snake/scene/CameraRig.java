package com.fantasy.snake.scene;

import com.fantasy.snake.game.Arena;
import com.fantasy.snake.game.Direction;

/** دو نما (از بالا و سوم‌شخص پشت مار) و گذار نرم بین آن‌ها. */
public final class CameraRig {
    public enum Mode { TOP, CHASE }

    static final float TRANSITION_SECONDS = 0.7f;
    static final float TOP_PITCH = 81f;
    static final float TOP_FOV = 40f;
    /** بالا بردن برد در نمای بالا تا دکمه‌های جهت پایین صفحه روی آن نیفتند. */
    static final float TOP_SHIFT = 0.07f;
    static final float TOP_MAX_X = 0.97f;
    static final float TOP_MAX_Y = 0.75f;
    private static final float CHASE_PITCH = 26f;
    private static final float CHASE_DISTANCE = 6f;
    private static final float CHASE_LOOK_AHEAD = 2f;
    private static final float TURN_RATE = 7f;
    private static final float FOLLOW_RATE = 14f;

    private Mode mode = Mode.CHASE;
    private float blend = 1f;
    private float yaw;
    private float focusX;
    private float focusZ;
    private float shake;
    private boolean shakeEnabled = true;
    private float time;
    private float fittedAspect;
    private Arena arena = Arena.STAGE_ONE;
    private float topDistance;

    private float centerX;
    private float centerZ;
    private float fov = TOP_FOV;
    private final float[] eye = new float[3];
    private final float[] target = new float[3];
    private final float[] view = new float[16];
    private final float[] projection = new float[16];
    private final float[] viewProjection = new float[16];

    public void setArena(Arena value) {
        if (value.cols == arena.cols && value.rows == arena.rows) return;
        arena = value;
        fittedAspect = 0f; // فاصله‌ی نمای بالا دوباره حساب شود
    }

    public Arena arena() {
        return arena;
    }

    public void toggle() {
        mode = mode == Mode.CHASE ? Mode.TOP : Mode.CHASE;
    }

    public Mode mode() {
        return mode;
    }

    /** بدون حرکت نرم روی مار می‌نشیند (شروع و شروع دوباره). */
    public void snap(float headX, float headZ, Direction heading) {
        focusX = headX;
        focusZ = headZ;
        yaw = Mat4.yawOf(heading.dx, heading.dy);
        shake = 0f;
    }

    public void shake(float strength) {
        if (shakeEnabled) shake = Math.max(shake, strength);
    }

    /** وقتی کاربر انیمیشن‌های سیستم را خاموش کرده است. */
    public void disableShake() {
        shakeEnabled = false;
    }

    public void update(float seconds, float headX, float headZ, Direction heading, float speed, float aspect) {
        time += seconds;
        float turn = Mat4.wrapAngle(Mat4.yawOf(heading.dx, heading.dy) - yaw);
        yaw = Mat4.wrapAngle(yaw + turn * (1f - (float) Math.exp(-TURN_RATE * seconds)));
        float follow = 1f - (float) Math.exp(-FOLLOW_RATE * seconds);
        focusX += (headX - focusX) * follow;
        focusZ += (headZ - focusZ) * follow;
        float step = seconds / TRANSITION_SECONDS;
        blend = mode == Mode.CHASE ? Math.min(1f, blend + step) : Math.max(0f, blend - step);
        shake *= (float) Math.exp(-6f * seconds);
        if (aspect != fittedAspect) {
            fittedAspect = aspect;
            topDistance = fitTopDistance(aspect, arena);
        }
        compose(speed, aspect);
    }

    private void compose(float speed, float aspect) {
        float t = blend * blend * (3f - 2f * blend);
        // در نمای بالا، مرکز کاشیِ بردی است که سر داخل آن است (جهان دوره‌ای است)
        float tileX = (float) Math.floor((focusX + arena.cols / 2f) / arena.cols) * arena.cols;
        float tileZ = (float) Math.floor((focusZ + arena.rows / 2f) / arena.rows) * arena.rows;
        centerX = mix(tileX, focusX, t);
        centerZ = mix(tileZ, focusZ, t);

        float chaseTargetX = focusX - (float) Math.sin(yaw) * CHASE_LOOK_AHEAD;
        float chaseTargetZ = focusZ - (float) Math.cos(yaw) * CHASE_LOOK_AHEAD;
        target[0] = mix(tileX, chaseTargetX, t);
        target[1] = mix(0f, 0.2f, t);
        target[2] = mix(tileZ, chaseTargetZ, t);

        float heading = yaw * t;
        double pitch = Math.toRadians(mix(TOP_PITCH, CHASE_PITCH, t));
        float distance = (float) Math.exp(mix((float) Math.log(topDistance), (float) Math.log(CHASE_DISTANCE), t));
        float flat = (float) Math.cos(pitch) * distance;
        eye[0] = target[0] + (float) Math.sin(heading) * flat;
        eye[1] = target[1] + (float) Math.sin(pitch) * distance;
        eye[2] = target[2] + (float) Math.cos(heading) * flat;

        float jitterX = (float) Math.sin(time * 47f) * shake * 0.25f;
        float jitterY = (float) Math.sin(time * 61f) * shake * 0.2f;
        fov = mix(TOP_FOV, chaseFov(aspect) + 7f * speed, t);
        Mat4.perspective(projection, fov, aspect, 0.3f, 400f, mix(TOP_SHIFT, 0f, t));
        Mat4.lookAt(view, eye[0] + jitterX, eye[1] + jitterY, eye[2], target[0] + jitterX, target[1], target[2]);
        Mat4.multiply(viewProjection, projection, view);
    }

    /** زاویه‌ی دید عمودی که در صفحه‌ی عمودی هم دید افقی کافی بدهد. */
    static float chaseFov(float aspect) {
        float wanted = (float) Math.toDegrees(2.0 * Math.atan(Math.tan(Math.toRadians(20.0)) / aspect));
        return Math.max(50f, Math.min(72f, wanted));
    }

    /** کمترین فاصله‌ای که هر چهار گوشه‌ی برد در نمای بالا دیده شود. */
    static float fitTopDistance(float aspect, Arena arena) {
        float[] p = new float[16], v = new float[16], vp = new float[16], clip = new float[4];
        Mat4.perspective(p, TOP_FOV, aspect, 0.3f, 400f, 0f);
        double pitch = Math.toRadians(TOP_PITCH);
        float low = 10f, high = 300f;
        for (int i = 0; i < 32; i++) {
            float middle = (low + high) / 2f;
            Mat4.lookAt(v, 0f, (float) Math.sin(pitch) * middle, (float) Math.cos(pitch) * middle, 0f, 0f, 0f);
            Mat4.multiply(vp, p, v);
            boolean fits = true;
            for (int corner = 0; corner < 4 && fits; corner++) {
                float x = (corner % 2 == 0 ? -1 : 1) * arena.cols / 2f;
                float z = (corner < 2 ? -1 : 1) * arena.rows / 2f;
                Mat4.transform(clip, vp, x, 0f, z);
                fits = Math.abs(clip[0] / clip[3]) <= TOP_MAX_X && Math.abs(clip[1] / clip[3]) <= TOP_MAX_Y;
            }
            if (fits) high = middle;
            else low = middle;
        }
        return high;
    }

    /** نزدیک‌ترین تکرار دوره‌ای x به مرکز دید. */
    public float wrapX(float x) {
        return x - Math.round((x - centerX) / arena.cols) * (float) arena.cols;
    }

    public float wrapZ(float z) {
        return z - Math.round((z - centerZ) / arena.rows) * (float) arena.rows;
    }

    public float centerX() {
        return centerX;
    }

    public float centerZ() {
        return centerZ;
    }

    /** ۱ = نمای سوم‌شخص، ۰ = نمای بالا. */
    public float chaseBlend() {
        return blend;
    }

    public float yaw() {
        return yaw;
    }

    public float fov() {
        return fov;
    }

    public float[] eye() {
        return eye;
    }

    public float[] view() {
        return view;
    }

    public float[] viewProjection() {
        return viewProjection;
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
