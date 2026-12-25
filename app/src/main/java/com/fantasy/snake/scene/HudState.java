package com.fantasy.snake.scene;

import com.fantasy.snake.game.ItemType;
import com.fantasy.snake.game.SnakeGame;

/** عکس لحظه‌ای تغییرناپذیر برای لایه‌ی HUD (از رشته‌ی GL به رشته‌ی UI). */
public final class HudState {
    /** امتیاز و زنجیره. */
    public static final class Tally {
        public final int score;
        public final int best;
        public final boolean newBest;
        /** ضریب زنجیره؛ ۱ یعنی زنجیره‌ای نیست. */
        public final int combo;

        Tally(int score, int best, boolean newBest, int combo) {
            this.score = score;
            this.best = best;
            this.newBest = newBest;
            this.combo = combo;
        }
    }

    /** قدرت‌های فعال. مقدارهای Left سهم زمان باقی‌مانده بین ۰ و ۱ هستند؛ صفر یعنی فعال نیست. */
    public static final class Powers {
        public final float bonusLeft;
        public final float slowLeft;
        public final float turboLeft;
        public final float magnetLeft;
        public final float confusedLeft;
        public final int ghostCharges;
        public final int shieldCharges;

        Powers(float bonusLeft, float slowLeft, float turboLeft, float magnetLeft, float confusedLeft, int ghostCharges,
               int shieldCharges) {
            this.bonusLeft = bonusLeft;
            this.slowLeft = slowLeft;
            this.turboLeft = turboLeft;
            this.magnetLeft = magnetLeft;
            this.confusedLeft = confusedLeft;
            this.ghostCharges = ghostCharges;
            this.shieldCharges = shieldCharges;
        }
    }

    /** پیام کوتاه وسط صفحه درباره‌ی آخرین اتفاق. */
    public static final class Notice {
        public enum Kind { PICKUP, MYSTERY, PRIZE, HIT, SHIELD_SAVED, GHOST_PASS, RIVAL, BADGER, BADGER_BITE, BADGER_FEAST }

        public final Kind kind;
        /** برای پیام‌هایی که آیتم ندارند خالی است. */
        public final ItemType item;
        public final int points;

        Notice(Kind kind, ItemType item, int points) {
            this.kind = kind;
            this.item = item;
            this.points = points;
        }
    }

    /** وضعیت مرحله. */
    public static final class Level {
        public final int number;
        public final float timeLeft;
        public final int length;
        public final int target;
        public final boolean boss;
        public final boolean obstacles;
        /** بعد از پایان مرحله: ۱ تا ۳ ستاره و امتیاز جایزه. */
        public final int stars;
        public final int bonus;
        public final boolean showClear;

        Level(int number, float timeLeft, int length, int target, boolean boss, boolean obstacles, int stars, int bonus,
              boolean showClear) {
            this.number = number;
            this.timeLeft = timeLeft;
            this.length = length;
            this.target = target;
            this.boss = boss;
            this.obstacles = obstacles;
            this.stars = stars;
            this.bonus = bonus;
            this.showClear = showClear;
        }
    }

    /** داده‌ی رادار؛ مختصات برد به صورت x,y پشت سر هم. */
    public static final class Radar {
        public final int cols;
        public final int rows;
        /** از سر به دم. */
        public final float[] snake;
        /** {x, y} یا null. */
        public final float[] food;
        public final float[] bonus;
        public final float[] items;
        public final int[] itemColors;
        /** خانه‌های مار سرخ (خالی وقتی نیست). */
        public final float[] rival;
        public final float[] obstacles;
        /** {x, y} یا null. */
        public final float[] badger;

        Radar(int cols, int rows, float[] snake, float[] food, float[] bonus, float[] items, int[] itemColors, float[] rival,
              float[] obstacles, float[] badger) {
            this.cols = cols;
            this.rows = rows;
            this.obstacles = obstacles;
            this.badger = badger;
            this.snake = snake;
            this.food = food;
            this.bonus = bonus;
            this.items = items;
            this.itemColors = itemColors;
            this.rival = rival;
        }
    }

    public final SnakeGame.State state;
    public final boolean chaseView;
    public final boolean showGameOver;
    /** باخت به‌خاطر مار سرخ بوده است. */
    public final boolean bitten;
    /** باخت به‌خاطر گورکن بوده است. */
    public final boolean mauled;
    public final int level;
    /** از ۰ (سرعت شروع) تا ۱ (بیشترین سرعت). */
    public final float speed;
    public final Tally tally;
    public final Powers powers;
    /** آخرین پیام یا null، و ثانیه‌ای که از آن گذشته. */
    public final Notice notice;
    public final float noticeAge;
    /** ثانیه از آخرین ضربه؛ برای برق قرمز. */
    public final float hitAge;
    public final Level stage;
    /** فقط در نمای سوم‌شخص. */
    public final Radar radar;

    HudState(SnakeGame.State state, boolean chaseView, boolean showGameOver, boolean bitten, boolean mauled, int level, float speed, Tally tally,
             Powers powers, Notice notice, float noticeAge, float hitAge, Level stage, Radar radar) {
        this.state = state;
        this.chaseView = chaseView;
        this.showGameOver = showGameOver;
        this.bitten = bitten;
        this.mauled = mauled;
        this.level = level;
        this.speed = speed;
        this.tally = tally;
        this.powers = powers;
        this.notice = notice;
        this.noticeAge = noticeAge;
        this.hitAge = hitAge;
        this.stage = stage;
        this.radar = radar;
    }
}
