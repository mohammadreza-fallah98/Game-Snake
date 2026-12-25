package com.fantasy.snake.scene;

import com.fantasy.snake.game.FoodType;
import com.fantasy.snake.game.ItemType;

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
    POTION_GHOST("potion_ghost"),
    POTION_SHIELD("potion_shield"),
    POTION_SLOW("potion_slow"),
    POTION_TURBO("potion_turbo"),
    POTION_MAGNET("potion_magnet"),
    POTION_SHRINK("potion_shrink"),
    POTION_MYSTERY("potion_mystery"),
    POTION_POISON("potion_poison"),
    HAZARD_THORN("hazard_thorn"),
    HAZARD_BOMB("hazard_bomb"),
    HAZARD_SPIKE_BALL("hazard_spike_ball"),
    PRIZE_MOUSE("prize_mouse"),
    PRIZE_BUTTERFLY("prize_butterfly"),
    PRIZE_STAR("prize_star"),
    COBRA("cobra"),
    PROP_ROCK("prop_rock"),
    PROP_PINE("prop_pine"),
    PROP_PALM("prop_palm"),
    PROP_CACTUS("prop_cactus"),
    PROP_DEAD_TREE("prop_dead_tree"),
    PROP_BLOSSOM("prop_blossom"),
    PROP_LOLLIPOP("prop_lollipop"),
    PROP_CORAL("prop_coral"),
    PROP_PILLAR("prop_pillar"),
    PROP_SNOWMAN("prop_snowman"),
    PROP_PUMPKIN("prop_pumpkin"),
    OBSTACLE_ROCK("obstacle_rock"),
    OBSTACLE_BLOCK("obstacle_block"),
    HONEY_BADGER("honey_badger"),
    BUBBLE(null),
    DISC(null),
    RING(null),
    BEAM(null);

    public final String file;

    MeshId(String file) {
        this.file = file;
    }

    public static MeshId of(ItemType type) {
        switch (type) {
            case GHOST:
                return POTION_GHOST;
            case SHIELD:
                return POTION_SHIELD;
            case SLOW:
                return POTION_SLOW;
            case TURBO:
                return POTION_TURBO;
            case MAGNET:
                return POTION_MAGNET;
            case SHRINK:
                return POTION_SHRINK;
            case MYSTERY:
                return POTION_MYSTERY;
            case POISON:
                return POTION_POISON;
            case THORN:
                return HAZARD_THORN;
            case BOMB:
                return HAZARD_BOMB;
            case SPIKE_BALL:
                return HAZARD_SPIKE_BALL;
            case MOUSE:
                return PRIZE_MOUSE;
            case BUTTERFLY:
                return PRIZE_BUTTERFLY;
            default:
                return PRIZE_STAR;
        }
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
