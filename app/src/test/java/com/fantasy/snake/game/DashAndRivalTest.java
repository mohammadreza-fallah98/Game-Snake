package com.fantasy.snake.game;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.Before;
import org.junit.Test;

/** مار از (9,15) رو به بالا شروع می‌کند. */
public class DashAndRivalTest {
    private final SnakeGame game = new SnakeGame(new Random(1));

    @Before
    public void startMoving() {
        game.setSpawning(false);
        game.start();
        step();
    }

    @Test
    public void sameDirection_leapsThreeSquaresMuchFasterThenReturnsToNormal() {
        float cruise = game.interval();
        int from = game.body().get(0).y;

        assertTrue(game.steer(Direction.UP));
        assertTrue(game.interval() < cruise * 0.5f);
        float seconds = 0f;
        while (game.isDashing()) {
            game.update(0.01f);
            seconds += 0.01f;
        }

        assertEquals(from - SnakeGame.DASH_CELLS, game.body().get(0).y);
        assertTrue("took " + seconds, seconds < cruise * SnakeGame.DASH_CELLS * 0.6f);
        assertEquals(cruise, game.interval(), 0f);
    }

    @Test
    public void leaping_doesNotJumpTheHeadForward() {
        for (int i = 0; i < 15; i++) game.update(0.01f);
        float before = game.progress();

        game.steer(Direction.UP);

        assertEquals(before, game.progress(), 1e-4f);
    }

    @Test
    public void oppositeDirection_brakesBriefly() {
        Cell head = game.body().get(0);

        assertTrue(game.steer(Direction.DOWN));
        for (float t = 0f; t < SnakeGame.BRAKE_SECONDS - 0.05f; t += 0.01f) game.update(0.01f);

        assertEquals(head, game.body().get(0));
        assertEquals(Direction.UP, game.direction());
        for (int i = 0; i < 40; i++) game.update(0.01f);
        assertFalse(head.equals(game.body().get(0)));
    }

    @Test
    public void brakeAndLeap_cannotBeRepeatedRightAway() {
        assertTrue(game.steer(Direction.DOWN));
        for (int i = 0; i < 50; i++) game.update(0.01f);
        assertFalse(game.steer(Direction.DOWN));

        assertTrue(game.steer(Direction.UP));
        assertFalse(game.steer(Direction.UP));
    }

    @Test
    public void steerToTheSide_isAnOrdinaryTurn_andAQueuedTurnBlocksTheLeap() {
        assertTrue(game.steer(Direction.LEFT));
        assertFalse(game.isDashing());
        game.steer(Direction.UP);
        assertFalse(game.isDashing());
    }

    @Test
    public void poison_swapsLeapAndBrake() {
        game.place(ItemType.POISON, game.body().get(0).move(Direction.UP));
        step();

        game.steer(Direction.UP);

        assertTrue(game.isBraking());
    }

    @Test
    public void rival_crawlsSlowly() {
        Rival rival = game.placeRival(new Cell(2, 3), Direction.RIGHT);
        Cell start = rival.head();
        int moves = 0;
        Cell last = start;
        for (int i = 0; i < 200; i++) {
            game.update(0.01f);
            if (!rival.head().equals(last)) {
                moves++;
                last = rival.head();
            }
        }
        assertEquals(3, moves);
    }

    @Test
    public void runningIntoTheRival_endsTheGameEvenWithAShield() {
        game.place(ItemType.SHIELD, new Cell(9, 13));
        step();
        assertEquals(1, game.effects().shield());
        game.placeRival(new Cell(9, 10), Direction.LEFT);

        List<GameEvent.Type> events = new ArrayList<>();
        for (int i = 0; i < 300 && game.state() == SnakeGame.State.PLAYING; i++) {
            for (GameEvent event : game.update(0.01f)) events.add(event.type);
        }

        assertEquals(SnakeGame.State.GAME_OVER, game.state());
        assertTrue(events.contains(GameEvent.Type.RIVAL_BIT));
        assertTrue(events.contains(GameEvent.Type.DIED));
    }

    @Test
    public void rival_leavesAfterItsTime() {
        game.placeRival(new Cell(2, 3), Direction.RIGHT);

        for (float t = 0f; t < Rival.LIFE_SECONDS + 0.5f && game.rival() != null; t += 0.01f) {
            // مار بازیکن از سر راهش کنار می‌رود تا بازی زودتر تمام نشود
            if (!game.isEmpty(game.head().move(game.direction()).wrapped(Arena.STAGE_ONE.cols, Arena.STAGE_ONE.rows))) game.turnRight();
            game.update(0.01f);
        }

        assertEquals(SnakeGame.State.PLAYING, game.state());
        assertNull(game.rival());
    }

    @Test
    public void rival_appearsNowAndThenAwayFromTheHeadAndNeverRunsIntoIt() {
        SnakeGame live = new SnakeGame(new Random(3));
        live.setDifficulty(Difficulty.VERY_EASY);
        live.start();
        Rival seen = null;
        int appearances = 0;
        for (int i = 0; i < 9000; i++) {
            if (live.state() == SnakeGame.State.GAME_OVER) {
                live.reset();
                live.start();
            }
            for (GameEvent event : live.update(0.01f)) {
                if (event.type == GameEvent.Type.RIVAL_APPEARED) {
                    appearances++;
                    seen = live.rival();
                    assertNotNull(seen);
                    for (Cell cell : seen.body()) {
                        Cell at = cell.wrapped(Arena.STAGE_ONE.cols, Arena.STAGE_ONE.rows);
                        assertTrue(Arena.STAGE_ONE.distance(at, live.head()) >= 6);
                    }
                }
            }
            if (live.rival() != null && live.state() == SnakeGame.State.PLAYING) {
                assertFalse("the rival stepped onto the player", live.rival().occupies(live.head()));
            }
        }
        assertTrue(appearances > 0);
    }

    private void step() {
        Cell head = game.body().get(0);
        while (game.state() == SnakeGame.State.PLAYING && game.body().get(0).equals(head)) game.update(0.01f);
    }
}
