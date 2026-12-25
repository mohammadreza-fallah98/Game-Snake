package com.fantasy.snake.scene;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * هندسه‌ی آماده‌ی آپلود: هر رأس ۲۸ بایت little-endian (موقعیت ۳ float، نرمال ۳ float، رنگ ۴ بایت).
 * قالب فایل را tools/blender/make_models.py می‌سازد.
 */
public final class MeshData {
    public static final int STRIDE = 28;
    private static final int HEADER = 16;
    private static final int MAGIC = 0x48534D53; // "SMSH"

    public final byte[] vertices;
    public final short[] indices;

    private MeshData(byte[] vertices, short[] indices) {
        this.vertices = vertices;
        this.indices = indices;
    }

    public static MeshData read(InputStream stream) throws IOException {
        DataInputStream in = new DataInputStream(stream);
        byte[] header = new byte[HEADER];
        in.readFully(header);
        ByteBuffer head = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
        if (head.getInt() != MAGIC || head.getShort() != 1) throw new IOException("Not a version 1 mesh file");
        head.getShort();
        int vertexCount = head.getInt();
        int indexCount = head.getInt();
        if (vertexCount <= 0 || vertexCount > 65535 || indexCount <= 0 || indexCount % 3 != 0) {
            throw new IOException("Corrupt mesh header: " + vertexCount + " vertices, " + indexCount + " indices");
        }
        byte[] vertices = new byte[vertexCount * STRIDE];
        in.readFully(vertices);
        byte[] raw = new byte[indexCount * 2];
        in.readFully(raw);
        short[] indices = new short[indexCount];
        ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(indices);
        return new MeshData(vertices, indices);
    }

    public int vertexCount() {
        return vertices.length / STRIDE;
    }

    public int index(int i) {
        return indices[i] & 0xFFFF;
    }

    /** component: ۰ تا ۲ موقعیت، ۳ تا ۵ نرمال. */
    public float component(int vertex, int component) {
        return ByteBuffer.wrap(vertices).order(ByteOrder.LITTLE_ENDIAN).getFloat(vertex * STRIDE + component * 4);
    }

    /** channel: ۰ تا ۲ رنگ، ۳ میزان اثر tint (یا شفافیت در مدل‌های تخت). بین ۰ و ۱. */
    public float color(int vertex, int channel) {
        return (vertices[vertex * STRIDE + 24 + channel] & 0xFF) / 255f;
    }

    private static final class Builder {
        private final ByteBuffer vertices;
        private final short[] indices;
        private int index;

        Builder(int vertexCount, int indexCount) {
            vertices = ByteBuffer.allocate(vertexCount * STRIDE).order(ByteOrder.LITTLE_ENDIAN);
            indices = new short[indexCount];
        }

        void vertex(float x, float y, float z, float alpha) {
            vertices.putFloat(x).putFloat(y).putFloat(z).putFloat(0f).putFloat(1f).putFloat(0f);
            vertices.put((byte) 255).put((byte) 255).put((byte) 255).put((byte) Math.round(alpha * 255f));
        }

        void triangle(int a, int b, int c) {
            indices[index++] = (short) a;
            indices[index++] = (short) b;
            indices[index++] = (short) c;
        }

        MeshData build() {
            return new MeshData(vertices.array(), indices);
        }
    }

    /** کره‌ی شعاع ۱ برای حباب سپر؛ شفافیت آن به لبه‌ی پایین و بالا کمتر می‌شود. */
    public static MeshData sphere(int segments, int rings) {
        Builder builder = new Builder((rings + 1) * segments, rings * segments * 6);
        for (int i = 0; i <= rings; i++) {
            double latitude = -Math.PI / 2 + Math.PI * i / rings;
            for (int j = 0; j < segments; j++) {
                double longitude = 2.0 * Math.PI * j / segments;
                float x = (float) (Math.cos(latitude) * Math.cos(longitude));
                float z = (float) -(Math.cos(latitude) * Math.sin(longitude));
                builder.vertex(x, (float) Math.sin(latitude), z, 0.35f + 0.65f * (float) Math.abs(Math.sin(latitude)));
            }
        }
        for (int i = 0; i < rings; i++) {
            for (int j = 0; j < segments; j++) {
                int a = i * segments + j, b = i * segments + (j + 1) % segments;
                builder.triangle(a, b, b + segments);
                builder.triangle(a, b + segments, a + segments);
            }
        }
        return builder.build();
    }

    /** دایره‌ی تخت روی زمین با لبه‌ی محو (سایه). */
    public static MeshData disc(int segments) {
        Builder builder = new Builder(segments + 1, segments * 3);
        builder.vertex(0f, 0f, 0f, 1f);
        for (int i = 0; i < segments; i++) {
            double a = 2.0 * Math.PI * i / segments;
            builder.vertex((float) Math.cos(a), 0f, (float) -Math.sin(a), 0f);
        }
        for (int i = 0; i < segments; i++) builder.triangle(0, 1 + i, 1 + (i + 1) % segments);
        return builder.build();
    }

    /** حلقه‌ی درخشان دور غذا. */
    public static MeshData ring(int segments) {
        float[] radii = {0.72f, 0.88f, 1.04f};
        float[] alphas = {0f, 1f, 0f};
        Builder builder = new Builder(segments * 3, segments * 12);
        for (int i = 0; i < segments; i++) {
            double a = 2.0 * Math.PI * i / segments;
            for (int r = 0; r < 3; r++) {
                builder.vertex((float) Math.cos(a) * radii[r], 0f, (float) -Math.sin(a) * radii[r], alphas[r]);
            }
        }
        for (int i = 0; i < segments; i++) {
            int a = i * 3, b = ((i + 1) % segments) * 3;
            for (int r = 0; r < 2; r++) {
                builder.triangle(a + r, a + r + 1, b + r + 1);
                builder.triangle(a + r, b + r + 1, b + r);
            }
        }
        return builder.build();
    }

    /** ستون نور بالای غذا: استوانه‌ی باز به شعاع ۱ و ارتفاع ۱ که بالا محو می‌شود. */
    public static MeshData beam(int segments) {
        Builder builder = new Builder(segments * 2, segments * 6);
        for (int i = 0; i < segments; i++) {
            double a = 2.0 * Math.PI * i / segments;
            float x = (float) Math.cos(a), z = (float) -Math.sin(a);
            builder.vertex(x, 0f, z, 1f);
            builder.vertex(x, 1f, z, 0f);
        }
        for (int i = 0; i < segments; i++) {
            int a = i * 2, b = ((i + 1) % segments) * 2;
            builder.triangle(a, b, b + 1);
            builder.triangle(a, b + 1, a + 1);
        }
        return builder.build();
    }
}
