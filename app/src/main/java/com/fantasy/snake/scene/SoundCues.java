package com.fantasy.snake.scene;

import com.fantasy.snake.game.FoodType;
import com.fantasy.snake.game.GameEvent;
import com.fantasy.snake.game.SnakeGame;

/** اینکه کدام صدا کِی پخش شود؛ بدون وابستگی به اندروید تا تست شود. */
public final class SoundCues {
    public enum Sound { EAT, GOLDEN, BONUS, CRASH }

    private static final float MUSIC_SPEED_UP = 0.18f;

    private SoundCues() {
    }

    /** صدای یک رویداد بازی، یا null اگر بی‌صداست. */
    public static Sound of(GameEvent event) {
        switch (event.type) {
            case ATE:
                return event.food == FoodType.GOLDEN_APPLE ? Sound.GOLDEN : Sound.EAT;
            case BONUS_APPEARED:
                return Sound.BONUS;
            case DIED:
                return Sound.CRASH;
            default:
                return null;
        }
    }

    public static boolean musicPlays(SnakeGame.State state) {
        return state != SnakeGame.State.GAME_OVER;
    }

    /** موسیقی با تندتر شدن مار کمی تندتر می‌شود. speed بین ۰ و ۱. */
    public static float musicRate(float speed) {
        return 1f + MUSIC_SPEED_UP * Math.max(0f, Math.min(1f, speed));
    }
}
