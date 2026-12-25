"""Builds the launcher icons and the in-game logo from one square artwork with a rounded frame.

Usage:  python tools/icon/make_icons.py [source_image]      (needs Pillow)

The source artwork is kept in Resource/ (not in git); the generated files are committed.
"""

import pathlib
import sys

from PIL import Image, ImageDraw, ImageEnhance, ImageFilter

SOURCE = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "Resource/icon/logo.jpg")
RES = pathlib.Path("app/src/main/res")
DENSITIES = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}
# outer edge of the gold frame inside the 1254 px artwork, and its corner radius
FRAME = (6, 2, 1248, 1248)
RADIUS = 212
# share of the 108 dp adaptive canvas taken by the framed logo: large, yet its subjects survive a round mask
FOREGROUND_SHARE = 67 / 108


def framed_logo():
    """The artwork with everything outside the rounded frame made transparent."""
    art = Image.open(SOURCE).convert("RGB")
    scale = art.width / 1254
    box = [round(v * scale) for v in FRAME]
    mask = Image.new("L", (art.width * 4, art.height * 4), 0)
    ImageDraw.Draw(mask).rounded_rectangle([v * 4 for v in box], radius=round(RADIUS * scale * 4), fill=255)
    logo = art.convert("RGBA")
    logo.putalpha(mask.resize(art.size, Image.LANCZOS))
    return logo.crop(box)


def backdrop(size):
    """A soft, darkened blow-up of the artwork behind the logo."""
    art = Image.open(SOURCE).convert("RGB")
    inner = art.crop([round(v * art.width / 1254) for v in (160, 160, 1094, 1094)]).resize((size, size), Image.LANCZOS)
    return ImageEnhance.Brightness(inner.filter(ImageFilter.GaussianBlur(size / 18))).enhance(0.8).convert("RGBA")


def centred(logo, canvas, share):
    size = round(canvas.width * share)
    small = logo.resize((size, size), Image.LANCZOS)
    at = (canvas.width - size) // 2
    canvas.alpha_composite(small, (at, at))
    return canvas


def save(image, folder, name):
    (RES / folder).mkdir(parents=True, exist_ok=True)
    image.save(RES / folder / f"{name}.webp", "WEBP", quality=90, method=6)


def main():
    logo = framed_logo()
    for density, scale in DENSITIES.items():
        legacy = round(48 * scale)
        save(logo.resize((legacy, legacy), Image.LANCZOS), f"mipmap-{density}", "ic_launcher")

        circle = centred(logo, backdrop(legacy * 4), 0.78)
        mask = Image.new("L", circle.size, 0)
        ImageDraw.Draw(mask).ellipse((0, 0, circle.width - 1, circle.height - 1), fill=255)
        circle.putalpha(mask)
        save(circle.resize((legacy, legacy), Image.LANCZOS), f"mipmap-{density}", "ic_launcher_round")

        layer = round(108 * scale)
        clear = Image.new("RGBA", (layer, layer), (0, 0, 0, 0))
        save(centred(logo, clear, FOREGROUND_SHARE), f"mipmap-{density}", "ic_launcher_foreground")
        save(backdrop(layer), f"mipmap-{density}", "ic_launcher_background")

    save(logo.resize((384, 384), Image.LANCZOS), "drawable-nodpi", "logo")
    # start screen: the sharp logo over a soft fill of the same artwork
    save(logo.resize((1080, 1080), Image.LANCZOS), "drawable-nodpi", "splash_logo")
    save(backdrop(540), "drawable-nodpi", "splash_back")

    adaptive = ('<?xml version="1.0" encoding="utf-8"?>\n'
                '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
                '    <background android:drawable="@mipmap/ic_launcher_background" />\n'
                '    <foreground android:drawable="@mipmap/ic_launcher_foreground" />\n'
                '</adaptive-icon>\n')
    (RES / "mipmap-anydpi-v26").mkdir(parents=True, exist_ok=True)
    for name in ("ic_launcher", "ic_launcher_round"):
        (RES / "mipmap-anydpi-v26" / f"{name}.xml").write_text(adaptive, encoding="utf-8")


def preview(path):
    """How common launcher masks show the adaptive icon."""
    size = 432
    full = centred(framed_logo(), backdrop(size), FOREGROUND_SHARE)
    view = full.crop((72, 72, 360, 360))  # launchers show the middle 72 of 108 dp
    sheet = Image.new("RGBA", (288 * 3 + 80, 288 + 40), (40, 44, 52, 255))
    for i, radius in enumerate((144, 96, 40)):
        mask = Image.new("L", view.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, 287, 287), radius=radius, fill=255)
        sheet.paste(view, (20 + i * 308, 20), mask)
    sheet.save(path)


if __name__ == "__main__":
    main()
