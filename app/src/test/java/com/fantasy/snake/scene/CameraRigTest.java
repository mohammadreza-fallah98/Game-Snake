package com.fantasy.snake.scene;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.fantasy.snake.game.Arena;
import com.fantasy.snake.game.Direction;
import com.fantasy.snake.game.SnakeGame;

import org.junit.Test;

public class CameraRigTest {
    private static final float PHONE = 1080f / 2340f;
    private final CameraRig camera = new CameraRig();

    @Test
    public void chaseView_isBehindAndAboveTheHeadAndShowsIt() {
        settle(Direction.UP, 0f, 0f, 1f);

        assertTrue("behind", camera.eye()[2] > 2f);
        assertTrue("above", camera.eye()[1] > 2f);
        float[] head = project(0f, 0.35f, 0f);
        assertEquals(0f, head[0], 0.05f);
        assertTrue("head near the middle, got " + head[1], head[1] > -0.6f && head[1] < 0.1f);
    }

    @Test
    public void chaseView_followsTheHeadingWhenTheSnakeTurns() {
        settle(Direction.UP, 0f, 0f, 1f);
        settle(Direction.RIGHT, 0f, 0f, 1.5f);

        assertTrue("camera moved to the west side", camera.eye()[0] < -2f);
        assertEquals(0f, camera.eye()[2], 0.1f);
    }

    @Test
    public void toggle_reachesTheTopViewAfterTheTransition() {
        settle(Direction.RIGHT, 2f, 3f, 1f);
        camera.toggle();
        settle(Direction.RIGHT, 2f, 3f, CameraRig.TRANSITION_SECONDS + 0.1f);

        assertEquals(CameraRig.Mode.TOP, camera.mode());
        assertEquals(0f, camera.chaseBlend(), 0f);
        assertEquals("centred on the board", 0f, camera.centerX(), 0f);
        assertTrue("high above", camera.eye()[1] > 20f);
    }

    @Test
    public void topView_showsTheWholeBoardOnEveryScreenShape() {
        for (float aspect : new float[]{0.42f, PHONE, 0.5625f, 0.75f, 1.6f}) {
            CameraRig top = new CameraRig();
            top.toggle();
            for (int i = 0; i < 90; i++) top.update(1f / 60f, 0f, 0f, Direction.UP, 0f, aspect);
            float[] clip = new float[4];
            for (int corner = 0; corner < 4; corner++) {
                float x = (corner % 2 == 0 ? -1 : 1) * Arena.STAGE_ONE.cols / 2f;
                float z = (corner < 2 ? -1 : 1) * Arena.STAGE_ONE.rows / 2f;
                Mat4.transform(clip, top.viewProjection(), x, 0f, z);
                assertTrue("x, aspect " + aspect, Math.abs(clip[0] / clip[3]) <= 1f);
                assertTrue("y, aspect " + aspect, Math.abs(clip[1] / clip[3]) <= 1f);
            }
        }
    }

    @Test
    public void wrap_returnsTheCopyNearestToTheView() {
        settle(Direction.UP, 40f, -70f, 1f);

        assertTrue(Math.abs(camera.wrapX(1f) - camera.centerX()) <= Arena.STAGE_ONE.cols / 2f);
        assertTrue(Math.abs(camera.wrapZ(1f) - camera.centerZ()) <= Arena.STAGE_ONE.rows / 2f);
        assertEquals(1f, Math.floorMod(Math.round(camera.wrapX(1f)), Arena.STAGE_ONE.cols), 0f);
    }

    private void settle(Direction heading, float x, float z, float seconds) {
        for (float passed = 0f; passed < seconds; passed += 1f / 60f) camera.update(1f / 60f, x, z, heading, 0f, PHONE);
    }

    private float[] project(float x, float y, float z) {
        float[] clip = new float[4];
        Mat4.transform(clip, camera.viewProjection(), x, y, z);
        return new float[]{clip[0] / clip[3], clip[1] / clip[3]};
    }
}
