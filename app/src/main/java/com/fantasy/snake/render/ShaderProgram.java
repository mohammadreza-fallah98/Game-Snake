package com.fantasy.snake.render;

import android.content.res.AssetManager;
import android.opengl.GLES20;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

final class ShaderProgram {
    private final int id;

    /** attributeها به ترتیب داده‌شده روی محل‌های ۰، ۱، ۲ بسته می‌شوند. */
    ShaderProgram(AssetManager assets, String name, String... attributes) throws IOException {
        int vertex = compile(GLES20.GL_VERTEX_SHADER, read(assets, "shaders/" + name + ".vert"), name);
        int fragment = compile(GLES20.GL_FRAGMENT_SHADER, read(assets, "shaders/" + name + ".frag"), name);
        id = GLES20.glCreateProgram();
        GLES20.glAttachShader(id, vertex);
        GLES20.glAttachShader(id, fragment);
        for (int i = 0; i < attributes.length; i++) GLES20.glBindAttribLocation(id, i, attributes[i]);
        GLES20.glLinkProgram(id);
        int[] status = new int[1];
        GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, status, 0);
        if (status[0] == 0) {
            throw new IllegalStateException("Shader link failed (" + name + "): " + GLES20.glGetProgramInfoLog(id));
        }
        GLES20.glDeleteShader(vertex);
        GLES20.glDeleteShader(fragment);
    }

    void use() {
        GLES20.glUseProgram(id);
    }

    int uniform(String name) {
        return GLES20.glGetUniformLocation(id, name);
    }

    private static int compile(int type, String source, String name) {
        int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, source);
        GLES20.glCompileShader(shader);
        int[] status = new int[1];
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0);
        if (status[0] == 0) {
            throw new IllegalStateException("Shader compile failed (" + name + "): " + GLES20.glGetShaderInfoLog(shader));
        }
        return shader;
    }

    private static String read(AssetManager assets, String path) throws IOException {
        try (InputStream in = assets.open(path)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            for (int count = in.read(buffer); count >= 0; count = in.read(buffer)) out.write(buffer, 0, count);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
