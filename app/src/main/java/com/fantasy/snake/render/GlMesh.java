package com.fantasy.snake.render;

import android.opengl.GLES20;

import com.fantasy.snake.scene.MeshData;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;

/** یک مدل روی GPU. محل attributeها: ۰ موقعیت، ۱ نرمال، ۲ رنگ؛ برای shader تخت ۰ موقعیت و ۱ رنگ. */
final class GlMesh {
    private final int vertexBuffer;
    private final int indexBuffer;
    private final int indexCount;

    GlMesh(MeshData data) {
        int[] ids = new int[2];
        GLES20.glGenBuffers(2, ids, 0);
        vertexBuffer = ids[0];
        indexBuffer = ids[1];
        indexCount = data.indices.length;

        ByteBuffer vertices = ByteBuffer.allocateDirect(data.vertices.length).order(ByteOrder.nativeOrder());
        vertices.put(data.vertices).position(0);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vertexBuffer);
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.vertices.length, vertices, GLES20.GL_STATIC_DRAW);

        ShortBuffer indices = ByteBuffer.allocateDirect(indexCount * 2).order(ByteOrder.nativeOrder()).asShortBuffer();
        indices.put(data.indices).position(0);
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, indexBuffer);
        GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, indexCount * 2, indices, GLES20.GL_STATIC_DRAW);
    }

    void bindLit() {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vertexBuffer);
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, indexBuffer);
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE, 0);
        GLES20.glVertexAttribPointer(1, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE, 12);
        GLES20.glVertexAttribPointer(2, 4, GLES20.GL_UNSIGNED_BYTE, true, MeshData.STRIDE, 24);
    }

    void bindFlat() {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vertexBuffer);
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, indexBuffer);
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE, 0);
        GLES20.glVertexAttribPointer(1, 4, GLES20.GL_UNSIGNED_BYTE, true, MeshData.STRIDE, 24);
    }

    void draw() {
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, 0);
    }
}
