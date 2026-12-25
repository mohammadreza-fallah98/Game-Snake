package com.fantasy.snake.scene;

import com.fantasy.snake.game.FoodType;

/** مدل‌های صحنه. آن‌ها که نام فایل دارند از Blender می‌آیند، بقیه در کد ساخته می‌شوند. */
public enum MeshId {
    SNAKE_HEAD("snake_head"),
    SNAKE_TONGUE("snake_tongue"),
    SNAKE_BODY("snake_body"),
    SNAKE_BODY_SPOT("snake_body_spot"),
    SNAKE_TAIL("snake_tail"),
    FOOD_APPLE("food_apple"),
    FOOD_CHERRY("food_cherry"),
    FOOD_BANANA("food_banana"),
    FOOD_STRAWBERRY("food_strawberry"),
    FOOD_WATERMELON("food_watermelon"),
    FOOD_GOLDEN_APPLE("food_golden_apple"),
    CRYSTAL("crystal"),
    MUSHROOM("mushroom"),
    GRASS("grass"),
    FLOWER("flower"),
    DISC(null),
    RING(null),
    BEAM(null);

    public final String file;

    MeshId(String file) {
        this.file = file;
    }

    public static MeshId of(FoodType type) {
        switch (type) {
            case APPLE:
                return FOOD_APPLE;
            case CHERRY:
                return FOOD_CHERRY;
            case BANANA:
                return FOOD_BANANA;
            case STRAWBERRY:
                return FOOD_STRAWBERRY;
            case WATERMELON:
                return FOOD_WATERMELON;
            default:
                return FOOD_GOLDEN_APPLE;
        }
    }
}
