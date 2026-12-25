package com.fantasy.snake.game;

public final class GameEvent {
    public enum Type {
        ATE, BONUS_APPEARED, BONUS_EXPIRED, DIED, PICKUP, PRIZE, HIT, SHIELD_USED, GHOST_USED,
        DASH, BRAKE, RIVAL_APPEARED, RIVAL_LEFT, RIVAL_BIT, STAGE_CLEARED, TIME_WARNING,
        BADGER_APPEARED, BADGER_BIT, BADGER_ATE_RIVAL, BADGER_LEFT
    }

    public final Type type;
    /** فقط برای خوردن و جایزه‌ی طلایی. */
    public final FoodType food;
    /** فقط برای برداشتن شیشه، جایزه‌ی متحرک و برخورد با خطر. */
    public final ItemType item;
    /** شیشه‌ی شانسی بود و item نتیجه‌ی آن است. */
    public final boolean mystery;
    /** امتیازی که همین رویداد داد. */
    public final int points;
    /** مختصات بازنشده (بدون wrap) سر مار در لحظه‌ی رویداد. */
    public final Cell head;

    public GameEvent(Type type, FoodType food, ItemType item, boolean mystery, int points, Cell head) {
        this.type = type;
        this.food = food;
        this.item = item;
        this.mystery = mystery;
        this.points = points;
        this.head = head;
    }
}
