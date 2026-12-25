package com.fantasy.snake.render;

import android.content.res.AssetManager;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;

import com.fantasy.snake.game.GameEvent;
import com.fantasy.snake.game.Arena;
import com.fantasy.snake.scene.CameraRig;
import com.fantasy.snake.scene.DrawList;
import com.fantasy.snake.scene.GameSession;
import com.fantasy.snake.scene.HudState;
import com.fantasy.snake.scene.MeshData;
import com.fantasy.snake.scene.MeshId;
import com.fantasy.snake.scene.Particles;
import com.fantasy.snake.scene.SceneComposer;
import com.fantasy.snake.scene.Theme;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** حلقه‌ی بازی روی رشته‌ی GL: به‌روزرسانی، رسم، و فرستادن وضعیت به HUD. */
public final class GameRenderer implements GLSurfaceView.Renderer {
    public interface Listener {
        /** روی رشته‌ی GL صدا زده می‌شود. */
        void onFrame(HudState hud, List<GameEvent> events);
    }

    private static final float GROUND_EXTENT = 90f;

    private final AssetManager assets;
    private final GameSession session;
    private final Listener listener;
    private final GlMesh[] meshes = new GlMesh[MeshId.values().length];
    private final float[] particleData = new float[Particles.BUFFER_FLOATS];
    private final FloatBuffer particleBuffer = floats(Particles.BUFFER_FLOATS);
    private final FloatBuffer quad = floats(8);
    private ShaderProgram lit;
    private ShaderProgram flat;
    private ShaderProgram ground;
    private ShaderProgram sky;
    private ShaderProgram points;
    private int litViewProj, litModel, litCenter, litTint, litGlow, litEye, litFog, litFogColor;
    private int flatViewProj, flatModel, flatColor;
    private int groundViewProj, groundCenter, groundOffset, groundExtent, groundTime, groundDim, groundBoard,
            groundFog, groundFogColor;
    private int skyRight, skyUp, skyForward, skyTan, skyTime, skyFogColor;
    private int pointsViewProj, pointsScale;
    private int litSkyLight, litGroundLight, litSun;
    private int groundTileA, groundTileB, groundLine, groundEdgeA, groundEdgeB, groundPattern;
    private int skyTop, skyHorizon, skyHill, skyMoon, skyStars;
    private final float[] fogColor = new float[3];
    private int width = 1;
    private int height = 1;
    private long lastFrame;

    public GameRenderer(AssetManager assets, GameSession session, Listener listener) {
        this.assets = assets;
        this.session = session;
        this.listener = listener;
        quad.put(new float[]{-1f, 1f, -1f, -1f, 1f, 1f, 1f, -1f}).position(0);
    }

    @Override
    public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        try {
            lit = new ShaderProgram(assets, "lit", "aPos", "aNormal", "aColor");
            flat = new ShaderProgram(assets, "flat", "aPos", "aColor");
            ground = new ShaderProgram(assets, "ground", "aPos");
            sky = new ShaderProgram(assets, "sky", "aPos");
            points = new ShaderProgram(assets, "points", "aPos", "aColor", "aSize");
            for (MeshId id : MeshId.values()) meshes[id.ordinal()] = new GlMesh(load(id));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load game assets", e);
        }
        litViewProj = lit.uniform("uViewProj");
        litModel = lit.uniform("uModel");
        litCenter = lit.uniform("uCenter");
        litTint = lit.uniform("uTint");
        litGlow = lit.uniform("uGlow");
        litEye = lit.uniform("uEye");
        litFog = lit.uniform("uFog");
        litFogColor = lit.uniform("uFogColor");
        flatViewProj = flat.uniform("uViewProj");
        flatModel = flat.uniform("uModel");
        flatColor = flat.uniform("uColor");
        groundViewProj = ground.uniform("uViewProj");
        groundCenter = ground.uniform("uCenter");
        groundOffset = ground.uniform("uOffset");
        groundExtent = ground.uniform("uExtent");
        groundTime = ground.uniform("uTime");
        groundDim = ground.uniform("uOutsideDim");
        groundBoard = ground.uniform("uBoard");
        groundFog = ground.uniform("uFog");
        groundFogColor = ground.uniform("uFogColor");
        skyRight = sky.uniform("uRight");
        skyUp = sky.uniform("uUp");
        skyForward = sky.uniform("uForward");
        skyTan = sky.uniform("uTan");
        skyTime = sky.uniform("uTime");
        skyFogColor = sky.uniform("uFogColor");
        pointsViewProj = points.uniform("uViewProj");
        pointsScale = points.uniform("uPointScale");
        litSkyLight = lit.uniform("uSkyLight");
        litGroundLight = lit.uniform("uGroundLight");
        litSun = lit.uniform("uSun");
        groundTileA = ground.uniform("uTileA");
        groundTileB = ground.uniform("uTileB");
        groundLine = ground.uniform("uLine");
        groundEdgeA = ground.uniform("uEdgeA");
        groundEdgeB = ground.uniform("uEdgeB");
        groundPattern = ground.uniform("uPattern");
        skyTop = sky.uniform("uTop");
        skyHorizon = sky.uniform("uHorizon");
        skyHill = sky.uniform("uHill");
        skyMoon = sky.uniform("uMoon");
        skyStars = sky.uniform("uStars");
        lastFrame = 0L;
    }

    private MeshData load(MeshId id) throws IOException {
        if (id == MeshId.DISC) return MeshData.disc(20);
        if (id == MeshId.RING) return MeshData.ring(36);
        if (id == MeshId.BEAM) return MeshData.beam(16);
        if (id == MeshId.BUBBLE) return MeshData.sphere(18, 10);
        try (InputStream in = assets.open("models/" + id.file + ".mesh")) {
            return MeshData.read(in);
        }
    }

    @Override
    public void onSurfaceChanged(GL10 unused, int newWidth, int newHeight) {
        width = Math.max(1, newWidth);
        height = Math.max(1, newHeight);
        GLES20.glViewport(0, 0, width, height);
    }

    @Override
    public void onDrawFrame(GL10 unused) {
        long now = System.nanoTime();
        float seconds = lastFrame == 0L ? 0f : (now - lastFrame) / 1_000_000_000f;
        lastFrame = now;
        float aspect = width / (float) height;
        List<GameEvent> events = session.update(seconds, aspect);
        draw(aspect);

        // فهرست بازی هر فریم بازاستفاده می‌شود؛ شنونده نسخه‌ی خودش را می‌گیرد
        listener.onFrame(session.hud(), events.isEmpty() ? Collections.emptyList() : new ArrayList<>(events));
    }

    private void draw(float aspect) {
        CameraRig camera = session.camera();
        SceneComposer scene = session.scene();
        float blend = camera.chaseBlend();
        float fogStart = 60f + (11f - 60f) * blend;
        float fogEnd = 100f + (27f - 100f) * blend;
        float cx = camera.centerX(), cz = camera.centerZ();

        Theme theme = scene.theme();
        Arena arena = camera.arena();
        fogColor[0] = (theme.fog >> 16 & 0xFF) / 255f;
        fogColor[1] = (theme.fog >> 8 & 0xFF) / 255f;
        fogColor[2] = (theme.fog & 0xFF) / 255f;
        GLES20.glClearColor(fogColor[0], fogColor[1], fogColor[2], 1f);
        GLES20.glDepthMask(true);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        GLES20.glDisable(GLES20.GL_BLEND);

        drawSky(camera, aspect, theme);

        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        ground.use();
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
        GLES20.glEnableVertexAttribArray(0);
        GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, quad);
        GLES20.glUniformMatrix4fv(groundViewProj, 1, false, camera.viewProjection(), 0);
        GLES20.glUniform3f(groundCenter, cx, 0f, cz);
        GLES20.glUniform2f(groundOffset, floorMod(cx + arena.cols / 2f, arena.cols),
                floorMod(cz + arena.rows / 2f, arena.rows));
        GLES20.glUniform1f(groundExtent, GROUND_EXTENT);
        GLES20.glUniform1f(groundTime, session.time() % 628f);
        GLES20.glUniform1f(groundDim, 0.6f * (1f - blend));
        GLES20.glUniform2f(groundBoard, arena.cols, arena.rows);
        color(groundTileA, theme.tileA);
        color(groundTileB, theme.tileB);
        color(groundLine, theme.line);
        color(groundEdgeA, theme.edgeA);
        color(groundEdgeB, theme.edgeB);
        GLES20.glUniform1f(groundPattern, theme.pattern);
        GLES20.glUniform2f(groundFog, fogStart, fogEnd);
        GLES20.glUniform3fv(groundFogColor, 1, fogColor, 0);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);

        lit.use();
        color(litSkyLight, theme.skyLight);
        color(litGroundLight, theme.groundLight);
        color(litSun, theme.sun);
        drawSolids(scene.solids, camera, fogStart, fogEnd);

        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glDepthMask(false);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        drawFlat(scene.decals, camera);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE);
        GLES20.glDisable(GLES20.GL_CULL_FACE);
        drawFlat(scene.glows, camera);
        drawParticles(camera);
        GLES20.glDepthMask(true);
    }

    private void drawSky(CameraRig camera, float aspect, Theme theme) {
        float[] view = camera.view();
        float tanY = (float) Math.tan(Math.toRadians(camera.fov()) / 2.0);
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        sky.use();
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
        GLES20.glEnableVertexAttribArray(0);
        GLES20.glDisableVertexAttribArray(1);
        GLES20.glDisableVertexAttribArray(2);
        GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, quad);
        // سطرهای ماتریس view همان محورهای دوربین‌اند
        GLES20.glUniform3f(skyRight, view[0], view[4], view[8]);
        GLES20.glUniform3f(skyUp, view[1], view[5], view[9]);
        GLES20.glUniform3f(skyForward, -view[2], -view[6], -view[10]);
        GLES20.glUniform2f(skyTan, tanY * aspect, tanY);
        GLES20.glUniform1f(skyTime, session.time() % 628f);
        color(skyTop, theme.skyTop);
        color(skyHorizon, theme.horizon);
        color(skyHill, theme.hill);
        color(skyMoon, theme.moon);
        GLES20.glUniform1f(skyStars, theme.stars);
        GLES20.glUniform3fv(skyFogColor, 1, fogColor, 0);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
    }

    private void drawSolids(DrawList list, CameraRig camera, float fogStart, float fogEnd) {
        float cx = camera.centerX(), cz = camera.centerZ();
        float[] eye = camera.eye();
        GLES20.glEnable(GLES20.GL_CULL_FACE);
        lit.use();
        for (int i = 0; i < 3; i++) GLES20.glEnableVertexAttribArray(i);
        GLES20.glUniformMatrix4fv(litViewProj, 1, false, camera.viewProjection(), 0);
        GLES20.glUniform3f(litCenter, cx, 0f, cz);
        GLES20.glUniform3f(litEye, eye[0] - cx, eye[1], eye[2] - cz);
        GLES20.glUniform2f(litFog, fogStart, fogEnd);
        GLES20.glUniform3fv(litFogColor, 1, fogColor, 0);
        MeshId bound = null;
        for (int i = 0; i < list.size(); i++) {
            DrawList.Item item = list.get(i);
            GlMesh mesh = meshes[item.mesh.ordinal()];
            if (item.mesh != bound) {
                mesh.bindLit();
                bound = item.mesh;
            }
            GLES20.glUniformMatrix4fv(litModel, 1, false, item.model, 0);
            GLES20.glUniform3f(litTint, item.red, item.green, item.blue);
            GLES20.glUniform1f(litGlow, item.amount);
            mesh.draw();
        }
    }

    private void drawFlat(DrawList list, CameraRig camera) {
        flat.use();
        GLES20.glEnableVertexAttribArray(0);
        GLES20.glEnableVertexAttribArray(1);
        GLES20.glDisableVertexAttribArray(2);
        GLES20.glUniformMatrix4fv(flatViewProj, 1, false, camera.viewProjection(), 0);
        MeshId bound = null;
        for (int i = 0; i < list.size(); i++) {
            DrawList.Item item = list.get(i);
            GlMesh mesh = meshes[item.mesh.ordinal()];
            if (item.mesh != bound) {
                mesh.bindFlat();
                bound = item.mesh;
            }
            GLES20.glUniformMatrix4fv(flatModel, 1, false, item.model, 0);
            GLES20.glUniform4f(flatColor, item.red, item.green, item.blue, item.amount);
            mesh.draw();
        }
    }

    private void drawParticles(CameraRig camera) {
        int count = session.particles().write(particleData, camera, session.time());
        if (count == 0) return;
        particleBuffer.position(0);
        particleBuffer.put(particleData, 0, count * Particles.FLOATS).position(0);
        points.use();
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
        int stride = Particles.FLOATS * 4;
        for (int i = 0; i < 3; i++) GLES20.glEnableVertexAttribArray(i);
        particleBuffer.position(0);
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, stride, particleBuffer);
        particleBuffer.position(3);
        GLES20.glVertexAttribPointer(1, 4, GLES20.GL_FLOAT, false, stride, particleBuffer);
        particleBuffer.position(7);
        GLES20.glVertexAttribPointer(2, 1, GLES20.GL_FLOAT, false, stride, particleBuffer);
        GLES20.glUniformMatrix4fv(pointsViewProj, 1, false, camera.viewProjection(), 0);
        GLES20.glUniform1f(pointsScale, height / (2f * (float) Math.tan(Math.toRadians(camera.fov()) / 2.0)));
        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, count);
    }

    private static void color(int uniform, int rgb) {
        GLES20.glUniform3f(uniform, (rgb >> 16 & 0xFF) / 255f, (rgb >> 8 & 0xFF) / 255f, (rgb & 0xFF) / 255f);
    }

    private static float floorMod(float value, float period) {
        return value - (float) Math.floor(value / period) * period;
    }

    private static FloatBuffer floats(int count) {
        return ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }
}
