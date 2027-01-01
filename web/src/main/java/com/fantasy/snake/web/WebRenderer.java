package com.fantasy.snake.web;

import com.fantasy.snake.game.Arena;
import com.fantasy.snake.scene.CameraRig;
import com.fantasy.snake.scene.DrawList;
import com.fantasy.snake.scene.GameSession;
import com.fantasy.snake.scene.MeshData;
import com.fantasy.snake.scene.MeshId;
import com.fantasy.snake.scene.Particles;
import com.fantasy.snake.scene.SceneComposer;
import com.fantasy.snake.scene.Theme;

import org.teavm.jso.typedarrays.Float32Array;
import org.teavm.jso.typedarrays.Int16Array;
import org.teavm.jso.typedarrays.Int8Array;
import org.teavm.jso.webgl.WebGLBuffer;
import org.teavm.jso.webgl.WebGLProgram;
import org.teavm.jso.webgl.WebGLRenderingContext;
import org.teavm.jso.webgl.WebGLShader;
import org.teavm.jso.webgl.WebGLUniformLocation;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** همتای GameRenderer اندروید روی WebGL؛ shaderها و مدل‌ها همان فایل‌های برنامه‌اند. */
final class WebRenderer {
    private static final float GROUND_EXTENT = 90f;

    private final WebGLRenderingContext gl;
    private final Mesh[] meshes = new Mesh[MeshId.values().length];
    private final float[] particleData = new float[Particles.BUFFER_FLOATS];
    private final Program lit;
    private final Program flat;
    private final Program ground;
    private final Program sky;
    private final Program points;
    private final WebGLBuffer quad;
    private final WebGLBuffer sparks;
    private final float[] fogColor = new float[3];

    private static final class Mesh {
        WebGLBuffer vertices;
        WebGLBuffer indices;
        int count;
    }

    private final class Program {
        private final WebGLProgram id;
        private final Map<String, WebGLUniformLocation> uniforms = new HashMap<>();

        /** attributeها به ترتیب داده‌شده روی محل‌های ۰، ۱، ۲ بسته می‌شوند. */
        Program(String name, String... attributes) {
            id = gl.createProgram();
            gl.attachShader(id, compile(gl.VERTEX_SHADER, name + ".vert"));
            gl.attachShader(id, compile(gl.FRAGMENT_SHADER, name + ".frag"));
            for (int i = 0; i < attributes.length; i++) gl.bindAttribLocation(id, i, attributes[i]);
            gl.linkProgram(id);
            if (!gl.getProgramParameterb(id, gl.LINK_STATUS)) {
                throw new IllegalStateException("Shader link failed (" + name + "): " + gl.getProgramInfoLog(id));
            }
        }

        private WebGLShader compile(int type, String file) {
            WebGLShader shader = gl.createShader(type);
            gl.shaderSource(shader, Page.shader(file));
            gl.compileShader(shader);
            if (!gl.getShaderParameterb(shader, gl.COMPILE_STATUS)) {
                throw new IllegalStateException("Shader compile failed (" + file + "): " + gl.getShaderInfoLog(shader));
            }
            return shader;
        }

        WebGLUniformLocation at(String name) {
            WebGLUniformLocation location = uniforms.get(name);
            if (location == null) {
                location = gl.getUniformLocation(id, name);
                uniforms.put(name, location);
            }
            return location;
        }

        void use(int attributes) {
            gl.useProgram(id);
            for (int i = 0; i < 3; i++) {
                if (i < attributes) gl.enableVertexAttribArray(i);
                else gl.disableVertexAttribArray(i);
            }
        }

        void color(String name, int rgb) {
            gl.uniform3f(at(name), (rgb >> 16 & 0xFF) / 255f, (rgb >> 8 & 0xFF) / 255f, (rgb & 0xFF) / 255f);
        }
    }

    WebRenderer(WebGLRenderingContext gl) throws IOException {
        this.gl = gl;
        lit = new Program("lit", "aPos", "aNormal", "aColor");
        flat = new Program("flat", "aPos", "aColor");
        ground = new Program("ground", "aPos");
        sky = new Program("sky", "aPos");
        points = new Program("points", "aPos", "aColor", "aSize");
        for (MeshId id : MeshId.values()) meshes[id.ordinal()] = upload(load(id));
        quad = gl.createBuffer();
        gl.bindBuffer(gl.ARRAY_BUFFER, quad);
        gl.bufferData(gl.ARRAY_BUFFER, Float32Array.copyFromJavaArray(new float[]{-1f, 1f, -1f, -1f, 1f, 1f, 1f, -1f}),
                gl.STATIC_DRAW);
        sparks = gl.createBuffer();
    }

    private static MeshData load(MeshId id) throws IOException {
        if (id == MeshId.DISC) return MeshData.disc(20);
        if (id == MeshId.RING) return MeshData.ring(36);
        if (id == MeshId.BEAM) return MeshData.beam(16);
        if (id == MeshId.BUBBLE) return MeshData.sphere(18, 10);
        Int8Array file = Page.model(id.file);
        return MeshData.read(new ByteArrayInputStream(file.copyToJavaArray()));
    }

    private Mesh upload(MeshData data) {
        Mesh mesh = new Mesh();
        mesh.count = data.indices.length;
        mesh.vertices = gl.createBuffer();
        gl.bindBuffer(gl.ARRAY_BUFFER, mesh.vertices);
        gl.bufferData(gl.ARRAY_BUFFER, Int8Array.copyFromJavaArray(data.vertices), gl.STATIC_DRAW);
        mesh.indices = gl.createBuffer();
        gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, mesh.indices);
        gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, Int16Array.copyFromJavaArray(data.indices), gl.STATIC_DRAW);
        return mesh;
    }

    void draw(GameSession session, int width, int height) {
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
        gl.viewport(0, 0, width, height);
        gl.clearColor(fogColor[0], fogColor[1], fogColor[2], 1f);
        gl.depthMask(true);
        gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
        gl.disable(gl.BLEND);

        drawSky(camera, width / (float) height, theme, session.time());

        gl.enable(gl.DEPTH_TEST);
        ground.use(1);
        gl.bindBuffer(gl.ARRAY_BUFFER, quad);
        gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);
        gl.uniformMatrix4fv(ground.at("uViewProj"), false, camera.viewProjection());
        gl.uniform3f(ground.at("uCenter"), cx, 0f, cz);
        gl.uniform2f(ground.at("uOffset"), floorMod(cx + arena.cols / 2f, arena.cols),
                floorMod(cz + arena.rows / 2f, arena.rows));
        gl.uniform1f(ground.at("uExtent"), GROUND_EXTENT);
        gl.uniform1f(ground.at("uTime"), session.time() % 628f);
        gl.uniform1f(ground.at("uOutsideDim"), 0.6f * (1f - blend));
        gl.uniform2f(ground.at("uBoard"), arena.cols, arena.rows);
        ground.color("uTileA", theme.tileA);
        ground.color("uTileB", theme.tileB);
        ground.color("uLine", theme.line);
        ground.color("uEdgeA", theme.edgeA);
        ground.color("uEdgeB", theme.edgeB);
        gl.uniform1f(ground.at("uPattern"), theme.pattern);
        gl.uniform2f(ground.at("uFog"), fogStart, fogEnd);
        gl.uniform3fv(ground.at("uFogColor"), fogColor);
        gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);

        drawSolids(scene.solids, camera, theme, fogStart, fogEnd);

        gl.enable(gl.BLEND);
        gl.depthMask(false);
        gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);
        drawFlat(scene.decals, camera);
        gl.blendFunc(gl.SRC_ALPHA, gl.ONE);
        gl.disable(gl.CULL_FACE);
        drawFlat(scene.glows, camera);
        drawParticles(session, camera, height);
        gl.depthMask(true);
    }

    private void drawSky(CameraRig camera, float aspect, Theme theme, float time) {
        float[] view = camera.view();
        float tanY = (float) Math.tan(Math.toRadians(camera.fov()) / 2.0);
        gl.disable(gl.DEPTH_TEST);
        sky.use(1);
        gl.bindBuffer(gl.ARRAY_BUFFER, quad);
        gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);
        // سطرهای ماتریس view همان محورهای دوربین‌اند
        gl.uniform3f(sky.at("uRight"), view[0], view[4], view[8]);
        gl.uniform3f(sky.at("uUp"), view[1], view[5], view[9]);
        gl.uniform3f(sky.at("uForward"), -view[2], -view[6], -view[10]);
        gl.uniform2f(sky.at("uTan"), tanY * aspect, tanY);
        gl.uniform1f(sky.at("uTime"), time % 628f);
        sky.color("uTop", theme.skyTop);
        sky.color("uHorizon", theme.horizon);
        sky.color("uHill", theme.hill);
        sky.color("uMoon", theme.moon);
        gl.uniform1f(sky.at("uStars"), theme.stars);
        gl.uniform3fv(sky.at("uFogColor"), fogColor);
        gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);
    }

    private void drawSolids(DrawList list, CameraRig camera, Theme theme, float fogStart, float fogEnd) {
        float cx = camera.centerX(), cz = camera.centerZ();
        float[] eye = camera.eye();
        gl.enable(gl.CULL_FACE);
        lit.use(3);
        lit.color("uSkyLight", theme.skyLight);
        lit.color("uGroundLight", theme.groundLight);
        lit.color("uSun", theme.sun);
        gl.uniformMatrix4fv(lit.at("uViewProj"), false, camera.viewProjection());
        gl.uniform3f(lit.at("uCenter"), cx, 0f, cz);
        gl.uniform3f(lit.at("uEye"), eye[0] - cx, eye[1], eye[2] - cz);
        gl.uniform2f(lit.at("uFog"), fogStart, fogEnd);
        gl.uniform3fv(lit.at("uFogColor"), fogColor);
        WebGLUniformLocation model = lit.at("uModel"), tint = lit.at("uTint"), glow = lit.at("uGlow");
        MeshId bound = null;
        for (int i = 0; i < list.size(); i++) {
            DrawList.Item item = list.get(i);
            Mesh mesh = meshes[item.mesh.ordinal()];
            if (item.mesh != bound) {
                gl.bindBuffer(gl.ARRAY_BUFFER, mesh.vertices);
                gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, mesh.indices);
                gl.vertexAttribPointer(0, 3, gl.FLOAT, false, MeshData.STRIDE, 0);
                gl.vertexAttribPointer(1, 3, gl.FLOAT, false, MeshData.STRIDE, 12);
                gl.vertexAttribPointer(2, 4, gl.UNSIGNED_BYTE, true, MeshData.STRIDE, 24);
                bound = item.mesh;
            }
            gl.uniformMatrix4fv(model, false, item.model);
            gl.uniform3f(tint, item.red, item.green, item.blue);
            gl.uniform1f(glow, item.amount);
            gl.drawElements(gl.TRIANGLES, mesh.count, gl.UNSIGNED_SHORT, 0);
        }
    }

    private void drawFlat(DrawList list, CameraRig camera) {
        flat.use(2);
        gl.uniformMatrix4fv(flat.at("uViewProj"), false, camera.viewProjection());
        WebGLUniformLocation model = flat.at("uModel"), color = flat.at("uColor");
        MeshId bound = null;
        for (int i = 0; i < list.size(); i++) {
            DrawList.Item item = list.get(i);
            Mesh mesh = meshes[item.mesh.ordinal()];
            if (item.mesh != bound) {
                gl.bindBuffer(gl.ARRAY_BUFFER, mesh.vertices);
                gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, mesh.indices);
                gl.vertexAttribPointer(0, 3, gl.FLOAT, false, MeshData.STRIDE, 0);
                gl.vertexAttribPointer(1, 4, gl.UNSIGNED_BYTE, true, MeshData.STRIDE, 24);
                bound = item.mesh;
            }
            gl.uniformMatrix4fv(model, false, item.model);
            gl.uniform4f(color, item.red, item.green, item.blue, item.amount);
            gl.drawElements(gl.TRIANGLES, mesh.count, gl.UNSIGNED_SHORT, 0);
        }
    }

    private void drawParticles(GameSession session, CameraRig camera, int height) {
        int count = session.particles().write(particleData, camera, session.time());
        if (count == 0) return;
        points.use(3);
        gl.bindBuffer(gl.ARRAY_BUFFER, sparks);
        gl.bufferData(gl.ARRAY_BUFFER, Float32Array.copyFromJavaArray(particleData), gl.DYNAMIC_DRAW);
        int stride = Particles.FLOATS * 4;
        gl.vertexAttribPointer(0, 3, gl.FLOAT, false, stride, 0);
        gl.vertexAttribPointer(1, 4, gl.FLOAT, false, stride, 12);
        gl.vertexAttribPointer(2, 1, gl.FLOAT, false, stride, 28);
        gl.uniformMatrix4fv(points.at("uViewProj"), false, camera.viewProjection());
        gl.uniform1f(points.at("uPointScale"), height / (2f * (float) Math.tan(Math.toRadians(camera.fov()) / 2.0)));
        gl.drawArrays(gl.POINTS, 0, count);
    }

    private static float floorMod(float value, float period) {
        return value - (float) Math.floor(value / period) * period;
    }
}
