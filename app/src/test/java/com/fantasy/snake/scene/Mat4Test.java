package com.fantasy.snake.scene;

import static org.junit.Assert.assertEquals;

import com.fantasy.snake.game.Direction;

import org.junit.Test;

public class Mat4Test {
    private final float[] matrix = new float[16];
    private final float[] out = new float[4];

    @Test
    public void yawOf_turnsTheModelFrontTowardEveryHeading() {
        for (Direction direction : Direction.values()) {
            Mat4.model(matrix, 0f, 0f, 0f, Mat4.yawOf(direction.dx, direction.dy), 1f, 1f, 1f);
            Mat4.transform(out, matrix, 0f, 0f, -1f);
            assertEquals(direction.name(), direction.dx, out[0], 1e-5f);
            assertEquals(direction.name(), direction.dy, out[2], 1e-5f);
        }
    }

    @Test
    public void lookAt_putsTheTargetStraightAhead() {
        Mat4.lookAt(matrix, 3f, 4f, 5f, 0f, 0f, 0f);
        Mat4.transform(out, matrix, 0f, 0f, 0f);
        assertEquals(0f, out[0], 1e-4f);
        assertEquals(0f, out[1], 1e-4f);
        assertEquals(-(float) Math.sqrt(50.0), out[2], 1e-4f);
    }

    @Test
    public void wrapAngle_keepsTheShortWayRound() {
        assertEquals(-(float) Math.PI / 2f, Mat4.wrapAngle(3f * (float) Math.PI / 2f), 1e-5f);
    }
}
