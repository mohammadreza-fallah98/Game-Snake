package com.fantasy.snake.scene;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.fantasy.snake.game.Arena;
import com.fantasy.snake.game.Cell;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class BodyPathTest {
    private static final List<Cell> STRAIGHT = Arrays.asList(new Cell(9, 10), new Cell(9, 11), new Cell(9, 12), new Cell(9, 13));
    private static final List<Cell> CORNER = Arrays.asList(new Cell(11, 10), new Cell(10, 10), new Cell(9, 10), new Cell(9, 11), new Cell(9, 12));
    private final BodyPath path = new BodyPath();
    private final float[] out = new float[4];

    @Test
    public void halfwayThroughAStep_headAndTailAreBetweenCells() {
        path.update(STRAIGHT, new Cell(9, 14), 0.5f, 1f);
        assertEquals(Arena.STAGE_ONE.worldZ(10.5f), path.headZ(), 1e-4f);
        path.point(path.length(), out);
        assertEquals(Arena.STAGE_ONE.worldZ(13.5f), out[1], 1e-4f);
        assertEquals(3f, path.length(), 1e-4f);
    }

    @Test
    public void corner_isRounded() {
        path.update(CORNER, new Cell(9, 13), 1f, 1f);
        path.point(2f, out);
        assertTrue("x moved inside the bend", out[0] > Arena.STAGE_ONE.worldX(9) + 0.05f);
        assertTrue("z moved inside the bend", out[1] > Arena.STAGE_ONE.worldZ(10) + 0.05f);
    }

    @Test
    public void sampleDirection_pointsTowardTheHead() {
        path.update(STRAIGHT, new Cell(9, 14), 1f, 0f);
        path.sample(1.5f, 0f, out);
        assertTrue("heading north", out[3] < -0.8f);
    }

    @Test
    public void wave_staysSmallAndIsCalmerAtTheHead() {
        float largest = 0f;
        for (float travelled = 0f; travelled < 6f; travelled += 0.1f) {
            path.update(STRAIGHT, new Cell(9, 14), 1f, travelled);
            largest = Math.max(largest, Math.abs(path.waveOffset(2f, 0f)));
            assertTrue(Math.abs(path.waveOffset(0f, 0f)) <= BodyPath.WAVE_AMPLITUDE * 0.25f + 1e-4f);
        }
        assertTrue(largest > BodyPath.WAVE_AMPLITUDE * 0.9f);
        assertTrue(largest <= BodyPath.WAVE_AMPLITUDE + 1e-4f);
    }

    @Test
    public void wave_isFixedToTheGroundWhileMoving() {
        path.update(STRAIGHT, new Cell(9, 14), 1f, 3f);
        float before = path.waveOffset(2f, 0f);
        path.update(STRAIGHT, new Cell(9, 14), 1f, 3.4f);
        // همان نقطه‌ی زمین حالا ۰٫۴ خانه عقب‌تر از سر است
        assertEquals(before, path.waveOffset(2.4f, 0f), 1e-4f);
    }
}
