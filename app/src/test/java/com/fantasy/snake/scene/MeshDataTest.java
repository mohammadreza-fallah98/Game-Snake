package com.fantasy.snake.scene;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

import org.junit.Test;

public class MeshDataTest {
    @Test
    public void everyBlenderModel_loadsWithValidGeometry() throws IOException {
        for (MeshId id : MeshId.values()) {
            if (id.file == null) continue;
            MeshData mesh = load(id);
            assertTrue(id.name(), mesh.indices.length >= 3);
            for (int i = 0; i < mesh.indices.length; i++) assertTrue(id.name(), mesh.index(i) < mesh.vertexCount());
            for (int v = 0; v < mesh.vertexCount(); v += 7) {
                float x = mesh.component(v, 3), y = mesh.component(v, 4), z = mesh.component(v, 5);
                assertEquals(id.name() + " normal", 1f, (float) Math.sqrt(x * x + y * y + z * z), 0.02f);
                assertTrue(id.name() + " above the ground", mesh.component(v, 1) > -0.1f);
            }
        }
    }

    @Test
    public void snakeHead_facesForwardAlongNegativeZ() throws IOException {
        MeshData head = load(MeshId.SNAKE_HEAD);
        float eyes = 0f;
        int count = 0;
        for (int v = 0; v < head.vertexCount(); v++) {
            // سفیدی چشم: سفید و بدون tint
            if (head.color(v, 0) == 1f && head.color(v, 2) == 1f && head.color(v, 3) == 0f) {
                eyes += head.component(v, 2);
                count++;
            }
        }
        assertTrue(count > 0);
        assertTrue("eyes are on the front half", eyes / count < 0f);
    }

    @Test
    public void corruptFile_isRejected() {
        assertThrows(IOException.class, () -> MeshData.read(new ByteArrayInputStream(new byte[64])));
        assertThrows(IOException.class, () -> MeshData.read(new ByteArrayInputStream(new byte[3])));
    }

    private static MeshData load(MeshId id) throws IOException {
        try (InputStream in = new FileInputStream("src/main/assets/models/" + id.file + ".mesh")) {
            return MeshData.read(in);
        }
    }
}
