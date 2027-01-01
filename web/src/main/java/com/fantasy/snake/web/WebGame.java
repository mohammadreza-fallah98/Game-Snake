package com.fantasy.snake.web;

import com.fantasy.snake.game.Badger;
import com.fantasy.snake.game.Cell;
import com.fantasy.snake.game.Difficulty;
import com.fantasy.snake.game.Direction;
import com.fantasy.snake.game.Effects;
import com.fantasy.snake.game.Food;
import com.fantasy.snake.game.Item;
import com.fantasy.snake.game.Rival;
import com.fantasy.snake.game.SnakeGame;
import java.util.List;
import java.util.Random;
import org.teavm.jso.JSExport;

public final class WebGame {
    private static final SnakeGame game = new SnakeGame(new Random());

    public static void main(String[] args) {}

    @JSExport
    public static void start() { game.start(); }

    @JSExport
    public static void pause() { game.pause(); }

    @JSExport
    public static void resume() { game.resume(); }

    @JSExport
    public static void reset() { game.reset(); }

    @JSExport
    public static void nextStage() { game.nextStage(); }

    @JSExport
    public static void stage(int number) { game.setStage(number); }

    @JSExport
    public static void difficulty(int level) { game.setDifficulty(Difficulty.ofLevel(level)); }

    @JSExport
    public static void turn(int direction) {
        game.turn(Direction.values()[Math.floorMod(direction, 4)]);
    }

    @JSExport
    public static void left() { game.turnLeft(); }

    @JSExport
    public static void right() { game.turnRight(); }

    @JSExport
    public static void tick(float seconds) { game.update(seconds); }

    @JSExport
    public static String snapshot() {
        StringBuilder json = new StringBuilder("{");
        json.append("\"state\":\"").append(game.state().name()).append("\",");
        json.append("\"cols\":").append(game.arena().cols).append(",");
        json.append("\"rows\":").append(game.arena().rows).append(",");
        json.append("\"stage\":").append(game.stage().number).append(",");
        json.append("\"score\":").append(game.score()).append(",");
        json.append("\"length\":").append(game.body().size()).append(",");
        json.append("\"time\":").append(game.timeLeft()).append(",");
        json.append("\"combo\":").append(game.combo()).append(",");
        json.append("\"direction\":").append(game.direction().ordinal()).append(",");
        json.append("\"progress\":").append(game.progress()).append(",");
        json.append("\"body\":");
        cells(json, game.body());
        json.append(",\"walls\":");
        cells(json, game.obstacles());
        json.append(",\"food\":");
        food(json, game.food());
        json.append(",\"bonus\":");
        food(json, game.bonus());
        json.append(",\"items\":[");
        boolean first = true;
        for (Item item : game.items()) {
            if (!first) json.append(',');
            first = false;
            json.append("{\"type\":\"").append(item.type.name()).append("\",\"cell\":");
            cell(json, item.cell());
            json.append('}');
        }
        json.append("],\"rival\":");
        Rival rival = game.rival();
        if (rival == null) json.append("[]"); else cells(json, rival.body());
        json.append(",\"badger\":");
        Badger badger = game.badger();
        cell(json, badger == null ? null : badger.cell());
        Effects effects = game.effects();
        json.append(",\"shield\":").append(effects.shield());
        json.append(",\"ghost\":").append(effects.ghost());
        json.append(",\"slow\":").append(effects.slow());
        json.append(",\"turbo\":").append(effects.turbo());
        json.append(",\"magnet\":").append(effects.magnet());
        return json.append('}').toString();
    }

    private static void food(StringBuilder json, Food food) {
        if (food == null) {
            json.append("null");
        } else {
            json.append("{\"type\":\"").append(food.type.name()).append("\",\"cell\":");
            cell(json, food.cell);
            json.append('}');
        }
    }

    private static void cell(StringBuilder json, Cell cell) {
        if (cell == null) {
            json.append("null");
        } else {
            Cell wrapped = game.arena().wrap(cell);
            json.append('[').append(wrapped.x).append(',').append(wrapped.y).append(']');
        }
    }

    private static void cells(StringBuilder json, Iterable<Cell> cells) {
        json.append('[');
        boolean first = true;
        for (Cell cell : cells) {
            if (!first) json.append(',');
            first = false;
            cell(json, cell);
        }
        json.append(']');
    }
}
