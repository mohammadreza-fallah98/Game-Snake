package com.fantasy.snake.scene;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.fantasy.snake.game.Difficulty;
import com.fantasy.snake.game.Direction;
import com.fantasy.snake.game.SnakeGame;

import java.util.Random;

import org.junit.Test;

public class GameSessionTest {
    private static final float ASPECT = 0.46f;
    private final GameSession session = new GameSession(new Random(1), 0);

    @Test
    public void tapWhileReady_startsWithoutTurning() {
        session.tap(true);
        run(0.05f);
        assertEquals(SnakeGame.State.PLAYING, session.game().state());
        assertEquals(Direction.UP, session.game().direction());
    }

    @Test
    public void chaseView_turnsRelativeToTheSnakeAndIgnoresVerticalSwipes() {
        session.tap(true);
        run(0.05f);
        session.swipe(Direction.DOWN, true);
        session.swipe(Direction.RIGHT, true);
        run(0.25f);
        assertEquals(Direction.RIGHT, session.game().direction());
        session.swipe(Direction.RIGHT, true);
        run(0.25f);
        assertEquals("right of east is south", Direction.DOWN, session.game().direction());
    }

    @Test
    public void topView_swipeIsAnAbsoluteDirectionAndTapDoesNothing() {
        session.toggleView();
        session.tap(false);
        run(0.05f);
        session.tap(false);
        session.swipe(Direction.LEFT, true);
        run(0.25f);
        assertEquals(Direction.LEFT, session.game().direction());
        session.swipe(Direction.DOWN, true);
        run(0.25f);
        assertEquals(Direction.DOWN, session.game().direction());
    }

    @Test
    public void gameOver_restartsOnlyAfterTheShortDelay() {
        die();
        session.tap(true);
        assertEquals(SnakeGame.State.GAME_OVER, session.game().state());
        assertFalse(session.hud().showGameOver);

        run(GameSession.GAME_OVER_DELAY + 0.1f);
        assertTrue(session.hud().showGameOver);
        session.tap(true);
        assertEquals(SnakeGame.State.PLAYING, session.game().state());
        assertEquals(SnakeGame.START_LENGTH, session.game().body().size());
    }

    @Test
    public void eating_updatesTheBestScoreAndTheHud() {
        session.tap(true);
        run(1.4f);
        HudState hud = session.hud();
        assertEquals(1, hud.tally.score);
        assertEquals(1, hud.tally.best);
        assertTrue(hud.tally.newBest);
        assertEquals((SnakeGame.START_LENGTH + 1) * 2, hud.radar.snake.length);
    }

    @Test
    public void scene_containsHeadTailFoodAndShadows() {
        run(0.1f);
        DrawList solids = session.scene().solids;
        int heads = 0, tails = 0, foods = 0;
        for (int i = 0; i < solids.size(); i++) {
            MeshId mesh = solids.get(i).mesh;
            if (mesh == MeshId.SNAKE_HEAD) heads++;
            if (mesh == MeshId.SNAKE_TAIL) tails++;
            if (mesh == MeshId.FOOD_APPLE) foods++;
        }
        assertEquals(1, heads);
        assertEquals(1, tails);
        assertEquals(1, foods);
        assertTrue(session.scene().decals.size() > 0);
        assertTrue(session.scene().glows.size() > 0);
    }

    @Test
    public void whilePaused_anyInputOnlyResumes() {
        session.tap(true);
        run(0.05f);
        session.togglePause();
        float frozen = session.time();
        run(0.5f);
        assertEquals("effects stand still", frozen, session.time(), 0f);

        session.swipe(Direction.LEFT, true);
        run(0.3f);

        assertEquals(SnakeGame.State.PLAYING, session.game().state());
        assertEquals("the resuming swipe did not turn", Direction.UP, session.game().direction());
    }

    @Test
    public void togglePause_switchesBothWays() {
        session.tap(true);
        session.togglePause();
        assertEquals(SnakeGame.State.PAUSED, session.hud().state);
        session.togglePause();
        assertEquals(SnakeGame.State.PLAYING, session.hud().state);
    }

    @Test
    public void changingTheLevel_startsAFreshGameWithThatLevelsRecord() {
        session.tap(true);
        run(0.5f);

        session.setDifficulty(Difficulty.HARD, 12);

        HudState hud = session.hud();
        assertEquals(SnakeGame.State.READY, hud.state);
        assertEquals(4, hud.level);
        assertEquals(12, hud.tally.best);
        assertEquals(0, hud.tally.score);
    }

    @Test
    public void topView_pressingTheSameWayLeapsAndTheOppositeWayBrakes() {
        session.toggleView();
        session.tap(true);
        run(0.3f);

        session.press(Direction.UP);
        assertTrue(session.game().isDashing());

        session.press(Direction.DOWN);
        assertFalse(session.game().isDashing());
        assertTrue(session.game().isBraking());
    }

    @Test
    public void topView_aContinuingSwipeDoesNotLeap() {
        session.toggleView();
        session.tap(true);
        run(0.3f);

        session.swipe(Direction.UP, false);

        assertFalse(session.game().isDashing());
    }

    @Test
    public void chaseView_hasNoLeapOrBrake() {
        session.tap(true);
        run(0.3f);

        session.swipe(Direction.UP, true);
        session.swipe(Direction.DOWN, true);

        assertFalse(session.game().isDashing());
        assertFalse(session.game().isBraking());
    }

    @Test
    public void choosingAStage_startsItReadyWithItsOwnBoard() {
        session.setStage(6);
        run(0.05f);

        HudState hud = session.hud();
        assertEquals(6, hud.stage.number);
        assertEquals(24, hud.radar.cols);
        assertEquals(34, hud.radar.rows);
        assertEquals(SnakeGame.State.READY, hud.state);
        assertTrue(hud.radar.obstacles.length > 0);
    }

    private void die() {
        session.tap(true);
        run(0.05f);
        for (int i = 0; i < 3; i++) {
            session.turnRight();
            run(0.2f);
        }
        assertEquals(SnakeGame.State.GAME_OVER, session.game().state());
    }

    private void run(float seconds) {
        for (float passed = 0f; passed < seconds - 1e-4f; passed += 0.01f) session.update(0.01f, ASPECT);
    }
}
