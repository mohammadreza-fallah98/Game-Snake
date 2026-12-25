package com.fantasy.snake.scene;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.fantasy.snake.game.Cell;
import com.fantasy.snake.game.FoodType;
import com.fantasy.snake.game.GameEvent;
import com.fantasy.snake.game.SnakeGame;

import org.junit.Test;

public class SoundCuesTest {
    @Test
    public void eachEvent_hasItsOwnSound() {
        assertEquals(SoundCues.Sound.EAT, of(GameEvent.Type.ATE, FoodType.BANANA));
        assertEquals(SoundCues.Sound.GOLDEN, of(GameEvent.Type.ATE, FoodType.GOLDEN_APPLE));
        assertEquals(SoundCues.Sound.BONUS, of(GameEvent.Type.BONUS_APPEARED, FoodType.GOLDEN_APPLE));
        assertEquals(SoundCues.Sound.CRASH, of(GameEvent.Type.DIED, null));
        assertNull(of(GameEvent.Type.BONUS_EXPIRED, FoodType.GOLDEN_APPLE));
    }

    @Test
    public void music_stopsOnlyWhenTheGameIsOver() {
        assertTrue(SoundCues.musicPlays(SnakeGame.State.READY));
        assertTrue(SoundCues.musicPlays(SnakeGame.State.PLAYING));
        assertFalse(SoundCues.musicPlays(SnakeGame.State.GAME_OVER));
    }

    @Test
    public void musicRate_growsWithSpeedWithinLimits() {
        assertEquals(1f, SoundCues.musicRate(0f), 0f);
        assertTrue(SoundCues.musicRate(0.5f) > 1f);
        assertEquals(SoundCues.musicRate(1f), SoundCues.musicRate(3f), 0f);
        assertTrue("SoundPool accepts 0.5 to 2", SoundCues.musicRate(1f) <= 2f);
    }

    private static SoundCues.Sound of(GameEvent.Type type, FoodType food) {
        return SoundCues.of(new GameEvent(type, food, new Cell(0, 0)));
    }
}
