package com.fantasy.snake.web;

import org.teavm.jso.JSBody;
import org.teavm.jso.canvas.CanvasRenderingContext2D;

final class Styles {
    private Styles() {
    }

    @JSBody(params = {"ctx", "rtl", "scale"}, script = "ctx.direction = rtl ? 'rtl' : 'ltr'; ctx.shadowScale = scale;")
    static native void text(CanvasRenderingContext2D ctx, boolean rtl, double scale);

    @JSBody(params = {"ctx", "color"}, script = "ctx.fillStyle = color; ctx.strokeStyle = color;")
    static native void color(CanvasRenderingContext2D ctx, String color);

    /** سایه در canvas به transform وابسته نیست، پس خودش مقیاس می‌شود. */
    @JSBody(params = {"ctx", "value", "x", "y", "size", "color", "align"}, script = "ctx.save();"
            + "ctx.font = 'bold ' + size + 'px Vazirmatn, Tahoma, system-ui, sans-serif';"
            + "ctx.textAlign = align; ctx.fillStyle = color; ctx.shadowColor = 'rgba(0,0,0,0.9)';"
            + "ctx.shadowBlur = 6 * ctx.shadowScale; ctx.shadowOffsetY = 2 * ctx.shadowScale;"
            + "ctx.fillText(value, x, y); ctx.restore();")
    static native void label(CanvasRenderingContext2D ctx, String value, double x, double y, double size, String color,
                             String align);
}
