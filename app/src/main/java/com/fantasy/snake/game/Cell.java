package com.fantasy.snake.game;

public final class Cell {
    public final int x;
    public final int y;

    public Cell(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public Cell move(Direction direction) {
        return new Cell(x + direction.dx, y + direction.dy);
    }

    /** خانه‌ی معادل داخل برد (لبه‌ها به طرف مقابل وصل‌اند). */
    public Cell wrapped(int cols, int rows) {
        return new Cell(Math.floorMod(x, cols), Math.floorMod(y, rows));
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof Cell)) return false;
        Cell cell = (Cell) other;
        return cell.x == x && cell.y == y;
    }

    @Override
    public int hashCode() {
        return 31 * x + y;
    }

    @Override
    public String toString() {
        return "(" + x + "," + y + ")";
    }
}
