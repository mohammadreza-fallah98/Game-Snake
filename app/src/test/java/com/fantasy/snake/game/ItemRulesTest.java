package com.fantasy.snake.game;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.Before;
import org.junit.Test;

/** مار از (9,15) رو به بالا شروع می‌کند؛ خانه‌ی (9,14) اولین قدم آن است. */
public class ItemRulesTest {
    private final SnakeGame game = new SnakeGame(new Random(1));

    @Before
    public void startWithoutRandomItems() {
        game.setSpawning(false);
        game.start();
    }

    @Test
    public void ghostPotion_letsTheSnakePassThroughItselfOnce() {
        game.place(ItemType.GHOST, new Cell(9, 14));
        step();
        assertEquals(1, game.effects().ghost());
        step();
        game.turnRight();
        step();
        game.turnRight();
        step();
        game.turnRight();

        List<GameEvent> events = step();

        assertEquals(SnakeGame.State.PLAYING, game.state());
        assertTrue(has(events, GameEvent.Type.GHOST_USED));
        assertEquals(0, game.effects().ghost());
        assertTrue(game.isPassing());
        step();
        assertFalse(game.isPassing());
    }

    @Test
    public void thorn_costsOneSegment() {
        game.place(ItemType.THORN, new Cell(9, 14));

        List<GameEvent> events = step();

        assertTrue(has(events, GameEvent.Type.HIT));
        assertEquals(SnakeGame.START_LENGTH - 1, game.body().size());
        assertTrue(game.items().isEmpty());
    }

    @Test
    public void shieldPotion_absorbsTheNextDanger() {
        game.place(ItemType.SHIELD, new Cell(9, 14));
        game.place(ItemType.BOMB, new Cell(9, 13));
        step();

        List<GameEvent> events = step();

        assertTrue(has(events, GameEvent.Type.SHIELD_USED));
        assertEquals(SnakeGame.START_LENGTH, game.body().size());
        assertEquals(0, game.effects().shield());
    }

    @Test
    public void losingMoreThanTheSnakeHas_endsTheGame() {
        game.place(ItemType.BOMB, new Cell(9, 14));

        List<GameEvent> events = step();

        assertTrue(has(events, GameEvent.Type.DIED));
        assertEquals(SnakeGame.State.GAME_OVER, game.state());
    }

    @Test
    public void bomb_costsThreeSegments() {
        for (int i = 0; i < 6; i++) step();
        game.place(ItemType.BOMB, new Cell(9, 8));

        step();

        assertEquals(SnakeGame.MIN_LENGTH, game.body().size());
        assertEquals(SnakeGame.State.PLAYING, game.state());
    }

    @Test
    public void slowAndTurbo_changeTheSpeedAndReplaceEachOther() {
        float normal = game.interval();
        game.place(ItemType.SLOW, new Cell(9, 14));
        game.place(ItemType.TURBO, new Cell(9, 13));

        step();
        assertTrue(game.interval() > normal);
        step();

        assertTrue(game.interval() < normal);
        assertEquals(0f, game.effects().slow(), 0f);
    }

    @Test
    public void timedPowers_wearOff() {
        game.place(ItemType.SLOW, new Cell(9, 14));
        step();

        for (float passed = 0f; passed < Effects.SLOW_SECONDS + 0.2f; passed += 0.01f) game.update(0.01f);

        assertEquals(0f, game.effects().slow(), 0f);
    }

    @Test
    public void magnet_takesFoodFromTwoSquaresAway() {
        game.place(ItemType.MAGNET, new Cell(9, 14));
        for (int i = 0; i < 3; i++) step();
        assertEquals(0, game.score());

        step();

        assertEquals(11, game.body().get(0).y);
        assertEquals(1, game.eaten());
    }

    @Test
    public void shrinkPotion_neverGoesBelowTheMinimum() {
        game.place(ItemType.SHRINK, new Cell(9, 14));

        step();

        assertEquals(SnakeGame.MIN_LENGTH, game.body().size());
    }

    @Test
    public void poison_reversesTheControls() {
        game.place(ItemType.POISON, new Cell(9, 14));
        step();

        game.turn(Direction.LEFT);
        step();

        assertEquals(Direction.RIGHT, game.direction());
    }

    @Test
    public void mysteryPotion_turnsIntoARealPower() {
        game.place(ItemType.MYSTERY, new Cell(9, 14));

        GameEvent picked = null;
        for (GameEvent event : step()) if (event.type == GameEvent.Type.PICKUP) picked = event;

        assertTrue(picked != null && picked.mystery);
        assertNotEquals(ItemType.MYSTERY, picked.item);
    }

    @Test
    public void movingPrize_givesItsPointsAndOneSegment() {
        game.place(ItemType.STAR, new Cell(9, 14));

        List<GameEvent> events = step();
        step();

        assertTrue(has(events, GameEvent.Type.PRIZE));
        assertEquals(ItemType.STAR.value, game.score());
        assertEquals(SnakeGame.START_LENGTH + 1, game.body().size());
    }

    @Test
    public void quickSecondBite_countsDouble() {
        for (int i = 0; i < 6; i++) step();
        game.place(ItemType.STAR, new Cell(9, 8));

        step();

        assertEquals(1 + 2 * ItemType.STAR.value, game.score());
        assertEquals(2, game.combo());
    }

    @Test
    public void movingItems_moveButNeverIntoTheBody() {
        Item ball = game.place(ItemType.SPIKE_BALL, new Cell(2, 2));
        Item mouse = game.place(ItemType.MOUSE, new Cell(14, 24));
        Cell ballStart = ball.cell();
        boolean moved = false;
        for (int i = 0; i < 400 && game.state() == SnakeGame.State.PLAYING; i++) {
            game.update(0.01f);
            moved |= !ball.cell().equals(ballStart);
            for (Item item : game.items()) {
                for (int s = 1; s < game.body().size(); s++) {
                    assertNotEquals(game.body().get(s).wrapped(Arena.STAGE_ONE.cols, Arena.STAGE_ONE.rows), item.cell());
                }
            }
        }
        assertTrue(moved);
        assertTrue(mouse.moveProgress() <= 1f);
    }

    @Test
    public void randomItems_appearFairlyAndWithinLimits() {
        SnakeGame live = new SnakeGame(new Random(7));
        live.setDifficulty(Difficulty.EXPERT);
        live.start();
        Set<Item> seen = new HashSet<>();
        int hazardsSeen = 0;
        for (int i = 0; i < 6000 && live.state() == SnakeGame.State.PLAYING; i++) {
            live.update(0.01f);
            Set<Cell> used = new HashSet<>();
            int potions = 0, prizes = 0, hazards = 0;
            for (Item item : live.items()) {
                if (item.type.kind == ItemType.Kind.POTION) potions++;
                if (item.type.kind == ItemType.Kind.PRIZE) prizes++;
                if (item.type.kind == ItemType.Kind.HAZARD) hazards++;
                assertTrue("two items on one square", used.add(item.cell()));
                if (seen.add(item) && item.type.kind == ItemType.Kind.HAZARD) {
                    hazardsSeen++;
                    // سر می‌تواند در همان فریم یک خانه نزدیک‌تر شده باشد
                    assertTrue(Arena.STAGE_ONE.distance(item.cell(), live.head()) >= ItemField.SAFE_DISTANCE - 1);
                }
            }
            assertTrue(potions <= ItemField.MAX_POTIONS);
            assertTrue(prizes <= 1);
            assertTrue(hazards <= Difficulty.EXPERT.hazards);
        }
        assertTrue(hazardsSeen > 0);
    }

    @Test
    public void everyLevel_isFasterAndMoreDangerousThanTheOneBefore() {
        Difficulty[] levels = Difficulty.values();
        assertEquals(5, levels.length);
        for (int i = 1; i < levels.length; i++) {
            assertTrue(levels[i].startInterval < levels[i - 1].startInterval);
            assertTrue(levels[i].minInterval < levels[i - 1].minInterval);
            assertTrue(levels[i].hazards > levels[i - 1].hazards);
        }
        game.setDifficulty(Difficulty.EXPERT);
        assertEquals(Difficulty.EXPERT.startInterval, game.interval(), 0f);
        assertEquals(SnakeGame.State.READY, game.state());
        assertEquals(Difficulty.VERY_EASY, Difficulty.ofLevel(-3));
        assertEquals(Difficulty.EXPERT, Difficulty.ofLevel(99));
    }

    /** دقیقاً یک قدم جلو می‌رود. */
    private List<GameEvent> step() {
        List<GameEvent> events = new ArrayList<>();
        Cell head = game.body().get(0);
        while (game.state() == SnakeGame.State.PLAYING && game.body().get(0).equals(head)) events.addAll(game.update(0.01f));
        return events;
    }

    private static boolean has(List<GameEvent> events, GameEvent.Type type) {
        for (GameEvent event : events) if (event.type == type) return true;
        return false;
    }
}
