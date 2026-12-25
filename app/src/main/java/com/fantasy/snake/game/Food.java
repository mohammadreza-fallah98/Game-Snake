package com.fantasy.snake.game;

public final class Food {
    public final Cell cell;
    public final FoodType type;

    public Food(Cell cell, FoodType type) {
        this.cell = cell;
        this.type = type;
    }
}
