package com.fantasy.snake.game;

public final class GameEvent {
    public enum Type { ATE, BONUS_APPEARED, BONUS_EXPIRED, DIED }

    public final Type type;
    public final FoodType food;
    /** مختصات بازنشده (بدون wrap) سر مار در لحظه‌ی رویداد. */
    public final Cell head;

    public GameEvent(Type type, FoodType food, Cell head) {
        this.type = type;
        this.food = food;
        this.head = head;
    }
}
