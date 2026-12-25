package com.fantasy.snake.scene;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.fantasy.snake.game.Cell;
import com.fantasy.snake.game.FoodType;
import com.fantasy.snake.game.GameEvent;
import com.fantasy.snake.game.ItemType;
import com.fantasy.snake.game.SnakeGame;

import org.junit.Test;

public class SoundCuesTest {
    @Test
    public void eachEvent_hasItsOwnSound() {
        assertEquals(SoundCues.Sound.EAT, of(GameEvent.Type.ATE, FoodType.BANANA));
        assertEquals(SoundCues.Sound.GOLDEN, of(GameEvent.Type.ATE, FoodType.GOLDEN_APPLE));
        assertEquals(SoundCues.Sound.BONUS, of(GameEvent.Type.BONUS_APPEARED, FoodType.GOLDEN_APPLE));
        assertEquals(SoundCues.Sound.CRASH, of(GameEvent.Type.DIED, (FoodType) null));
        assertNull(of(GameEvent.Type.BONUS_EXPIRED, FoodType.GOLDEN_APPLE));
    }

    @Test
    public void itemEvents_haveTheirOwnSounds() {
        assertEquals(SoundCues.Sound.MAGIC, of(GameEvent.Type.PICKUP, ItemType.SLOW));
        assertEquals(SoundCues.Sound.PRIZE, of(GameEvent.Type.PRIZE, ItemType.MOUSE));
        assertEquals(SoundCues.Sound.BOOM, of(GameEvent.Type.HIT, ItemType.BOMB));
        assertEquals(SoundCues.Sound.HURT, of(GameEvent.Type.HIT, ItemType.THORN));
        assertEquals(SoundCues.Sound.SHIELD, of(GameEvent.Type.SHIELD_USED, ItemType.BOMB));
        assertEquals(SoundCues.Sound.GHOST, of(GameEvent.Type.GHOST_USED, (ItemType) null));
        assertEquals(SoundCues.Sound.DASH, of(GameEvent.Type.DASH, (ItemType) null));
        assertEquals(SoundCues.Sound.BRAKE, of(GameEvent.Type.BRAKE, (ItemType) null));
        assertEquals(SoundCues.Sound.HISS, of(GameEvent.Type.RIVAL_APPEARED, (ItemType) null));
        assertEquals(SoundCues.Sound.FANFARE, of(GameEvent.Type.STAGE_CLEARED, (ItemType) null));
        assertEquals(SoundCues.Sound.TICK, of(GameEvent.Type.TIME_WARNING, (ItemType) null));
        assertEquals(SoundCues.Sound.GROWL, of(GameEvent.Type.BADGER_APPEARED, (ItemType) null));
        assertEquals(SoundCues.Sound.CHOMP, of(GameEvent.Type.BADGER_BIT, (ItemType) null));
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

    private static SoundCues.Sound of(GameEvent.Type type, ItemType item) {
        return SoundCues.of(new GameEvent(type, null, item, false, 0, new Cell(0, 0)));
    }

    private static SoundCues.Sound of(GameEvent.Type type, FoodType food) {
        return SoundCues.of(new GameEvent(type, food, null, false, 0, new Cell(0, 0)));
    }
}
