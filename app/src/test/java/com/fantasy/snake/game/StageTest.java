package com.fantasy.snake.game;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.Test;

public class StageTest {
    private final SnakeGame game = new SnakeGame(new Random(1));

    @Test
    public void everyStage_hasABiggerEvenBoardAndALongerRival() {
        for (int number = 2; number <= Stage.COUNT; number++) {
            Arena before = Stage.of(number - 1).arena, now = Stage.of(number).arena;
            assertTrue(now.cols * now.rows > before.cols * before.rows);
            assertEquals(0, now.cols % 2);
            assertEquals(0, now.rows % 2);
            assertEquals(Stage.of(number - 1).rivalLength() + 1, Stage.of(number).rivalLength());
        }
        assertEquals(4, Stage.of(1).rivalLength());
    }

    @Test
    public void obstacles_startAtStageFourAndNeverCloseOffPartOfTheBoard() {
        for (int number = 1; number <= Stage.COUNT; number++) {
            Stage stage = Stage.of(number);
            Set<Cell> walls = stage.obstacles();
            assertEquals("stage " + number, stage.obstacleCount(), walls.size());
            assertEquals(walls, stage.obstacles());
            Set<Cell> seen = new HashSet<>();
            ArrayDeque<Cell> queue = new ArrayDeque<>();
            queue.add(stage.start());
            seen.add(stage.start());
            while (!queue.isEmpty()) {
                Cell from = queue.poll();
                for (Direction way : Direction.values()) {
                    Cell next = stage.arena.wrap(from.move(way));
                    if (!walls.contains(next) && seen.add(next)) queue.add(next);
                }
            }
            assertEquals(stage.arena.cols * stage.arena.rows - walls.size(), seen.size());
        }
        assertEquals(0, Stage.of(3).obstacleCount());
        assertTrue(Stage.of(4).obstacleCount() > 0);
    }

    @Test
    public void survivingTheWholeTime_clearsTheStageAndTheNextOneKeepsTheScore() {
        game.setSpawning(false);
        game.start();
        boolean cleared = false;
        for (int i = 0; i < 4000 && !cleared; i++) {
            // خوراکی‌های سر راه ممکن است بدن را بلند کنند؛ هدف دیرتر از زمان می‌رسد
            for (GameEvent event : game.update(0.1f)) cleared |= event.type == GameEvent.Type.STAGE_CLEARED;
        }
        assertEquals(SnakeGame.State.STAGE_CLEAR, game.state());
        assertEquals(1, game.stars());
        int score = game.score();

        game.nextStage();

        assertEquals(2, game.stage().number);
        assertEquals(score, game.score());
        assertEquals(SnakeGame.State.READY, game.state());
        assertEquals(Stage.SECONDS, game.timeLeft(), 0f);
    }

    @Test
    public void reachingTheTargetLength_clearsTheStageWithStars() {
        game.setSpawning(false);
        game.start();
        for (int i = 0; i < 20000 && game.state() == SnakeGame.State.PLAYING; i++) {
            if (game.body().size() < game.stage().targetLength()) feed();
            game.update(0.01f);
        }
        assertEquals(SnakeGame.State.STAGE_CLEAR, game.state());
        assertEquals(3, game.stars());
    }

    @Test
    public void dying_replaysTheSameStage() {
        game.setStage(7);
        game.reset();
        assertEquals(7, game.stage().number);
        assertEquals(0, game.score());
    }

    @Test
    public void runningIntoAnObstacle_endsTheGame() {
        game.setSpawning(false);
        game.start();
        game.update(0.01f);
        game.placeObstacle(game.arena().wrap(game.body().get(0).move(Direction.UP)));

        for (int i = 0; i < 40; i++) game.update(0.01f);

        assertEquals(SnakeGame.State.GAME_OVER, game.state());
    }

    @Test
    public void shield_smashesAnObstacle() {
        game.setSpawning(false);
        game.start();
        game.update(0.01f);
        Cell first = game.arena().wrap(game.body().get(0).move(Direction.UP));
        Cell second = game.arena().wrap(first.move(Direction.UP));
        game.place(ItemType.SHIELD, first);
        game.placeObstacle(second);

        for (int i = 0; i < 45; i++) game.update(0.01f);

        assertEquals(SnakeGame.State.PLAYING, game.state());
        assertTrue(!game.obstacles().contains(second));
        assertEquals(0, game.effects().shield());
    }

    @Test
    public void rival_fitsAndGrowsOnTheLastStage() {
        game.setStage(Stage.COUNT);
        game.start();
        boolean appeared = false;
        for (int i = 0; i < 900 && !appeared; i++) {
            List<GameEvent> events = game.update(0.01f);
            for (GameEvent event : events) appeared |= event.type == GameEvent.Type.RIVAL_APPEARED;
        }
        assertTrue(appeared);
        assertNotNull(game.rival());
        assertEquals(Stage.of(Stage.COUNT).rivalLength(), game.rival().body().size());
    }

    /** با گذاشتن جایزه جلوی سر، مار را سریع بلند می‌کند. */
    private void feed() {
        Cell ahead = game.arena().wrap(game.body().get(0).move(game.direction()));
        if (game.isEmpty(ahead)) game.place(ItemType.MOUSE, ahead);
    }
}
