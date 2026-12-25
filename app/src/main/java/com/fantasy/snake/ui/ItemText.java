package com.fantasy.snake.ui;

import com.fantasy.snake.R;
import com.fantasy.snake.game.ItemType;

/** نام و توضیح هر آیتم، برای پیام‌ها و راهنما. */
final class ItemText {
    private ItemText() {
    }

    static int name(ItemType type) {
        switch (type) {
            case GHOST:
                return R.string.item_ghost;
            case SHIELD:
                return R.string.item_shield;
            case SLOW:
                return R.string.item_slow;
            case TURBO:
                return R.string.item_turbo;
            case MAGNET:
                return R.string.item_magnet;
            case SHRINK:
                return R.string.item_shrink;
            case MYSTERY:
                return R.string.item_mystery;
            case THORN:
                return R.string.item_thorn;
            case BOMB:
                return R.string.item_bomb;
            case POISON:
                return R.string.item_poison;
            case SPIKE_BALL:
                return R.string.item_spike_ball;
            case MOUSE:
                return R.string.item_mouse;
            case BUTTERFLY:
                return R.string.item_butterfly;
            default:
                return R.string.item_star;
        }
    }

    static int description(ItemType type) {
        switch (type) {
            case GHOST:
                return R.string.item_ghost_about;
            case SHIELD:
                return R.string.item_shield_about;
            case SLOW:
                return R.string.item_slow_about;
            case TURBO:
                return R.string.item_turbo_about;
            case MAGNET:
                return R.string.item_magnet_about;
            case SHRINK:
                return R.string.item_shrink_about;
            case MYSTERY:
                return R.string.item_mystery_about;
            case THORN:
                return R.string.item_thorn_about;
            case BOMB:
                return R.string.item_bomb_about;
            case POISON:
                return R.string.item_poison_about;
            case SPIKE_BALL:
                return R.string.item_spike_ball_about;
            case MOUSE:
                return R.string.item_mouse_about;
            case BUTTERFLY:
                return R.string.item_butterfly_about;
            default:
                return R.string.item_star_about;
        }
    }
}
