package com.fantasy.snake.scene;

import com.fantasy.snake.game.SnakeGame;

/** عکس لحظه‌ای تغییرناپذیر برای لایه‌ی HUD (از رشته‌ی GL به رشته‌ی UI). */
public final class HudState {
    public final SnakeGame.State state;
    public final int score;
    public final int best;
    public final boolean newBest;
    public final boolean chaseView;
    public final boolean showGameOver;
    /** سهم زمان باقی‌مانده‌ی جایزه‌ی طلایی؛ صفر یعنی جایزه‌ای نیست. */
    public final float bonusLeft;
    public final float yawDegrees;
    /** از ۰ (سرعت شروع) تا ۱ (بیشترین سرعت). */
    public final float speed;
    /** مختصات برد به صورت x,y پشت سر هم، از سر به دم؛ فقط در نمای سوم‌شخص. */
    public final float[] snake;
    /** {x, y} یا null. */
    public final float[] food;
    public final float[] bonus;

    HudState(SnakeGame.State state, int score, int best, boolean newBest, boolean chaseView, boolean showGameOver,
             float bonusLeft, float yawDegrees, float speed, float[] snake, float[] food, float[] bonus) {
        this.state = state;
        this.score = score;
        this.best = best;
        this.newBest = newBest;
        this.chaseView = chaseView;
        this.showGameOver = showGameOver;
        this.bonusLeft = bonusLeft;
        this.yawDegrees = yawDegrees;
        this.speed = speed;
        this.snake = snake;
        this.food = food;
        this.bonus = bonus;
    }
}
