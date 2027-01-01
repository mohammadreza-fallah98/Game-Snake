package com.fantasy.snake.web;

/** متن‌های برنامه؛ منبعشان همان strings.xml اندروید است. */
final class Text {
    private Text() {
    }

    static String of(String key, String... values) {
        String text = Page.string(key);
        for (int i = 0; i < values.length; i++) text = text.replace("%" + (i + 1) + "$s", values[i]);
        return text;
    }
}
