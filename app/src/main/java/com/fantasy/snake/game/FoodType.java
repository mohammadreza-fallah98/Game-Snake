package com.fantasy.snake.game;

public enum FoodType {
    APPLE(1), CHERRY(1), BANANA(1), STRAWBERRY(1), WATERMELON(1), GOLDEN_APPLE(5);

    public final int points;

    FoodType(int points) {
        this.points = points;
    }
}
