package com.fantasy.snake.game;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.Before;
import org.junit.Test;

/** مار از (9,15) رو به بالا می‌رود؛ مانع‌ها گورکن را مجبور می‌کنند فقط به یک طرف برود. */
public class BadgerTest {
    private final SnakeGame game = new SnakeGame(new Random(1));

    @Before
    public void startMoving() {
        game.setSpawning(false);
        game.start();
        game.update(0.01f);
    }

    @Test
    public void bite_cutsTheBodyFromThatSegment() {
        cornered(new Cell(8, 16), new Cell(7, 16), new Cell(8, 15), new Cell(8, 17));

        List<GameEvent.Type> events = run(0.5f);

        assertTrue(events.contains(GameEvent.Type.BADGER_BIT));
        assertEquals(4, game.body().size());
        assertNull(game.badger());
        assertEquals(SnakeGame.State.PLAYING, game.state());
    }

    @Test
    public void biteNearTheHead_endsTheGame() {
        cornered(new Cell(8, 13), new Cell(7, 13), new Cell(8, 12), new Cell(8, 14));

        List<GameEvent.Type> events = run(0.5f);

        assertTrue(events.contains(GameEvent.Type.DIED));
        assertEquals(SnakeGame.State.GAME_OVER, game.state());
    }

    @Test
    public void runningTheHeadIntoIt_endsTheGame() {
        game.placeObstacle(new Cell(8, 12));
        cornered(new Cell(9, 12), new Cell(10, 12), new Cell(9, 11), new Cell(9, 11));

        run(0.4f);

        assertEquals(SnakeGame.State.GAME_OVER, game.state());
    }

    @Test
    public void redSnake_isEatenByTheBadger() {
        game.placeRival(new Cell(2, 3), Direction.RIGHT);
        cornered(new Cell(1, 4), new Cell(0, 4), new Cell(2, 4), new Cell(1, 5));

        List<GameEvent.Type> events = run(0.5f);

        assertTrue(events.contains(GameEvent.Type.BADGER_ATE_RIVAL));
        assertNull(game.rival());
        assertTrue(game.badger().isEating());
        assertEquals(SnakeGame.START_LENGTH, game.body().size());
    }

    @Test
    public void badger_appearsNowAndThenAndNeverStepsOntoTheHead() {
        SnakeGame live = new SnakeGame(new Random(5));
        live.setDifficulty(Difficulty.VERY_EASY);
        live.start();
        int appearances = 0;
        for (int i = 0; i < 12000; i++) {
            if (live.state() == SnakeGame.State.GAME_OVER) {
                live.reset();
                live.start();
            }
            if (live.state() == SnakeGame.State.STAGE_CLEAR) break;
            for (GameEvent event : live.update(0.01f)) {
                if (event.type == GameEvent.Type.BADGER_APPEARED) appearances++;
            }
            if (live.badger() != null && live.state() == SnakeGame.State.PLAYING) {
                assertFalse(live.badger().cell().equals(live.head()));
            }
        }
        assertTrue(appearances > 0);
    }

    private void cornered(Cell badger, Cell... walls) {
        for (Cell wall : walls) game.placeObstacle(wall);
        game.placeBadger(badger);
    }

    private List<GameEvent.Type> run(float seconds) {
        List<GameEvent.Type> types = new ArrayList<>();
        for (float passed = 0f; passed < seconds - 1e-4f; passed += 0.01f) {
            for (GameEvent event : game.update(0.01f)) types.add(event.type);
        }
        return types;
    }
}
