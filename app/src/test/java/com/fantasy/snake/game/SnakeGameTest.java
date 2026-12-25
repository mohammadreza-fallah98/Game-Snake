package com.fantasy.snake.game;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.Before;
import org.junit.Test;

public class SnakeGameTest {
    private final SnakeGame game = new SnakeGame(new Random(1));

    /** آیتم‌های تصادفی در ItemRulesTest جدا سنجیده می‌شوند. */
    @Before
    public void noRandomItems() {
        game.setSpawning(false);
    }

    @Test
    public void newGame_isReadyWithFiveCellsHeadingUp() {
        assertEquals(SnakeGame.State.READY, game.state());
        assertEquals(SnakeGame.START_LENGTH, game.body().size());
        assertEquals(Direction.UP, game.direction());
        assertEquals(0, game.score());
        assertEquals(1f, game.progress(), 0f);
    }

    @Test
    public void update_beforeStart_doesNotMove() {
        Cell head = game.body().get(0);
        game.update(5f);
        assertEquals(head, game.body().get(0));
    }

    @Test
    public void start_thenFirstUpdate_movesImmediately() {
        game.start();
        game.update(0.001f);
        assertEquals(new Cell(9, 14), game.body().get(0));
        assertTrue(game.progress() < 0.1f);
    }

    @Test
    public void turn_toOppositeOrSameDirection_isRejected() {
        game.start();
        assertFalse(game.turn(Direction.DOWN));
        assertFalse(game.turn(Direction.UP));
    }

    @Test
    public void turn_beforeStartOrBeyondQueue_isRejected() {
        assertFalse(game.turn(Direction.LEFT));
        game.start();
        assertTrue(game.turn(Direction.LEFT));
        assertTrue(game.turn(Direction.DOWN));
        assertFalse(game.turn(Direction.RIGHT));
    }

    @Test
    public void queuedTurns_applyOnSuccessiveSteps() {
        game.start();
        game.turnRight();
        game.turnRight();
        step();
        assertEquals(Direction.RIGHT, game.direction());
        step();
        assertEquals(Direction.DOWN, game.direction());
    }

    @Test
    public void reachingFood_growsScoresAndReportsIt() {
        game.start();
        List<GameEvent.Type> events = new ArrayList<>();
        for (int i = 0; i < 6; i++) events.addAll(step());
        assertEquals(1, game.score());
        assertEquals(SnakeGame.START_LENGTH + 1, game.body().size());
        assertTrue(events.contains(GameEvent.Type.ATE));
        assertNotNull(game.food());
    }

    @Test
    public void crossingTheEdge_continuesOnTheOtherSide() {
        SnakeGame edge = new SnakeGame(new Random(3));
        edge.setSpawning(false);
        edge.start();
        edge.turnLeft();
        for (int i = 0; i < 12; i++) step(edge);
        Cell head = edge.body().get(0);
        assertEquals(SnakeGame.State.PLAYING, edge.state());
        assertTrue("head stays unwrapped", head.x < 0);
        assertEquals(Arena.STAGE_ONE.cols + head.x, head.wrapped(Arena.STAGE_ONE.cols, Arena.STAGE_ONE.rows).x);
    }

    @Test
    public void runningIntoItself_endsTheGame() {
        game.start();
        step();
        game.turnRight();
        step();
        game.turnRight();
        step();
        game.turnRight();
        List<GameEvent.Type> events = step();
        assertEquals(SnakeGame.State.GAME_OVER, game.state());
        assertTrue(events.contains(GameEvent.Type.DIED));
        assertEquals(1f, game.progress(), 0f);
    }

    @Test
    public void fifthFood_bringsGoldenAppleWorthFivePoints() {
        game.start();
        eatFoods(SnakeGame.BONUS_EVERY);
        assertNotNull(game.bonus());
        assertEquals(FoodType.GOLDEN_APPLE, game.bonus().type);

        int before = game.score();
        while (game.bonus() != null && game.state() == SnakeGame.State.PLAYING) stepToward(game.bonus().cell);

        // ضریب زنجیره روی امتیاز سیب طلایی هم اعمال می‌شود
        assertEquals(before + FoodType.GOLDEN_APPLE.points * game.combo(), game.score());
    }

    @Test
    public void goldenApple_disappearsAfterItsTime() {
        game.start();
        eatFoods(SnakeGame.BONUS_EVERY);
        for (float passed = 0f; passed < SnakeGame.BONUS_SECONDS + 0.5f; passed += 0.01f) game.update(0.01f);
        assertNull(game.bonus());
    }

    @Test
    public void reset_restoresTheStartingPosition() {
        game.start();
        for (int i = 0; i < 8; i++) step();
        game.reset();
        assertEquals(SnakeGame.State.READY, game.state());
        assertEquals(new Cell(9, 15), game.body().get(0));
        assertEquals(0, game.score());
    }

    @Test
    public void pause_freezesTheSnakeWhereItIs() {
        game.start();
        step();
        game.update(0.05f);
        float progress = game.progress();
        Cell head = game.body().get(0);

        game.pause();
        game.update(1f);

        assertEquals(SnakeGame.State.PAUSED, game.state());
        assertEquals(head, game.body().get(0));
        assertEquals(progress, game.progress(), 0f);
        assertFalse(game.turn(Direction.LEFT));
        game.resume();
        assertEquals(SnakeGame.State.PLAYING, game.state());
    }

    @Test
    public void pause_outsidePlay_isIgnored() {
        game.pause();
        assertEquals(SnakeGame.State.READY, game.state());
        game.resume();
        assertEquals(SnakeGame.State.READY, game.state());
    }

    private List<GameEvent.Type> step() {
        return step(game);
    }

    /** دقیقاً یک قدم جلو می‌رود. */
    private static List<GameEvent.Type> step(SnakeGame target) {
        List<GameEvent.Type> types = new ArrayList<>();
        Cell head = target.body().get(0);
        while (target.state() == SnakeGame.State.PLAYING && target.body().get(0).equals(head)) {
            for (GameEvent event : target.update(0.01f)) types.add(event.type);
        }
        return types;
    }

    private void eatFoods(int count) {
        while (game.eaten() < count && game.state() == SnakeGame.State.PLAYING) stepToward(game.food().cell);
        assertEquals(SnakeGame.State.PLAYING, game.state());
    }

    /** خلبان خودکار: کوتاه‌ترین راه روی برد دوره‌ای بدون برخورد به بدن. */
    private void stepToward(Cell target) {
        Cell start = game.body().get(0).wrapped(Arena.STAGE_ONE.cols, Arena.STAGE_ONE.rows);
        boolean[][] blocked = new boolean[Arena.STAGE_ONE.cols][Arena.STAGE_ONE.rows];
        for (Cell cell : game.body()) {
            Cell at = cell.wrapped(Arena.STAGE_ONE.cols, Arena.STAGE_ONE.rows);
            blocked[at.x][at.y] = true;
        }
        Direction[][] first = new Direction[Arena.STAGE_ONE.cols][Arena.STAGE_ONE.rows];
        ArrayDeque<Cell> queue = new ArrayDeque<>();
        queue.add(start);
        while (!queue.isEmpty()) {
            Cell from = queue.poll();
            for (Direction direction : Direction.values()) {
                if (from.equals(start) && direction == game.direction().opposite()) continue;
                Cell next = from.move(direction).wrapped(Arena.STAGE_ONE.cols, Arena.STAGE_ONE.rows);
                if (blocked[next.x][next.y] || first[next.x][next.y] != null) continue;
                first[next.x][next.y] = from.equals(start) ? direction : first[from.x][from.y];
                queue.add(next);
            }
        }
        Direction move = first[target.x][target.y];
        if (move != null) game.turn(move);
        step();
    }
}
