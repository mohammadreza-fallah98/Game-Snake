package com.fantasy.snake.ui;

import com.fantasy.snake.R;

/** نام محیط هر مرحله. */
final class StageText {
    private static final int[] NAMES = {
            R.string.stage_1, R.string.stage_2, R.string.stage_3, R.string.stage_4, R.string.stage_5,
            R.string.stage_6, R.string.stage_7, R.string.stage_8, R.string.stage_9, R.string.stage_10,
            R.string.stage_11, R.string.stage_12, R.string.stage_13, R.string.stage_14, R.string.stage_15,
            R.string.stage_16, R.string.stage_17, R.string.stage_18, R.string.stage_19, R.string.stage_20};

    private StageText() {
    }

    static int name(int stage) {
        return NAMES[Math.max(1, Math.min(NAMES.length, stage)) - 1];
    }
}
