"""Builds the launcher icons, the in-game logo and the start screen images.

Usage:  python tools/icon/make_icons.py      (needs Pillow)

Two source artworks are kept in Resource/; the generated files are committed:
  logo.jpg       square artwork without a frame: launcher icons and in-game logo
  logo main.jpg  square artwork with a rounded gold frame: start screen
"""

import pathlib

from PIL import Image, ImageDraw, ImageEnhance, ImageFilter

ICON_SOURCE = pathlib.Path("Resource/logo.jpg")
SPLASH_SOURCE = pathlib.Path("Resource/logo main.jpg")
RES = pathlib.Path("app/src/main/res")
DENSITIES = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}
# pixels darker than this and connected to a corner lie outside the gold frame
OUTSIDE_LEVEL = 100
# corner radius of the frameless logo, as a share of its width
LOGO_CORNER = 0.17
# share of the 108 dp adaptive canvas taken by the artwork: it just covers the 72 dp launchers show
FOREGROUND_SHARE = 74 / 108


def rounded(art, box, radius):
    """The artwork with everything outside a rounded rectangle made transparent."""
    mask = Image.new("L", (art.width * 4, art.height * 4), 0)
    ImageDraw.Draw(mask).rounded_rectangle([v * 4 for v in box], radius=round(radius * 4), fill=255)
    result = art.convert("RGBA")
    result.putalpha(mask.resize(art.size, Image.LANCZOS))
    return result


def icon_art():
    art = Image.open(ICON_SOURCE).convert("RGB")
    side = min(art.size)
    left, top = (art.width - side) // 2, (art.height - side) // 2
    return art.crop((left, top, left + side, top + side))


def rounded_logo():
    art = icon_art()
    return rounded(art, (0, 0, art.width - 1, art.height - 1), art.width * LOGO_CORNER)


def framed_splash():
    """The start screen artwork with the black area around its gold frame made transparent."""
    art = Image.open(SPLASH_SOURCE).convert("RGB")
    dark = art.convert("L").point(lambda level: 0 if level < OUTSIDE_LEVEL else 255)
    for corner in ((0, 0), (art.width - 1, 0), (0, art.height - 1), (art.width - 1, art.height - 1)):
        if dark.getpixel(corner) == 0:
            ImageDraw.floodfill(dark, corner, 128)
    mask = dark.point(lambda level: 0 if level == 128 else 255).filter(ImageFilter.MinFilter(3))
    result = art.convert("RGBA")
    result.putalpha(mask.filter(ImageFilter.GaussianBlur(0.8)))
    return result.crop(mask.getbbox())


def backdrop(art, size, blur, brightness):
    """A blurred, darkened blow-up of an artwork."""
    fill = art.convert("RGB").resize((size, size), Image.LANCZOS)
    soft = fill.filter(ImageFilter.GaussianBlur(size * blur))
    return ImageEnhance.Brightness(soft).enhance(brightness).convert("RGBA")


def icon_backdrop(size):
    return backdrop(icon_art(), size, 1 / 18, 0.8)


def splash_backdrop():
    art = Image.open(SPLASH_SOURCE).convert("RGB")
    # without the gold frame and the black corners, so only the scene gets blurred
    inner = art.crop([round(v * art.width / 1254) for v in (160, 160, 1094, 1094)])
    return backdrop(inner, 540, 1 / 12, 0.65)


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
    art = icon_art().convert("RGBA")
    logo = rounded_logo()
    for density, scale in DENSITIES.items():
        legacy = round(48 * scale)
        save(logo.resize((legacy, legacy), Image.LANCZOS), f"mipmap-{density}", "ic_launcher")

        circle = art.resize((legacy * 4, legacy * 4), Image.LANCZOS)
        mask = Image.new("L", circle.size, 0)
        ImageDraw.Draw(mask).ellipse((0, 0, circle.width - 1, circle.height - 1), fill=255)
        circle.putalpha(mask)
        save(circle.resize((legacy, legacy), Image.LANCZOS), f"mipmap-{density}", "ic_launcher_round")

        layer = round(108 * scale)
        clear = Image.new("RGBA", (layer, layer), (0, 0, 0, 0))
        save(centred(art, clear, FOREGROUND_SHARE), f"mipmap-{density}", "ic_launcher_foreground")
        save(icon_backdrop(layer), f"mipmap-{density}", "ic_launcher_background")

    save(logo.resize((384, 384), Image.LANCZOS), "drawable-nodpi", "logo")
    # start screen: the sharp framed square over a strong blur of the same artwork
    save(framed_splash().resize((1080, 1080), Image.LANCZOS), "drawable-nodpi", "splash_logo")
    save(splash_backdrop(), "drawable-nodpi", "splash_back")

    adaptive = ('<?xml version="1.0" encoding="utf-8"?>\n'
                '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
                '    <background android:drawable="@mipmap/ic_launcher_background" />\n'
                '    <foreground android:drawable="@mipmap/ic_launcher_foreground" />\n'
                '</adaptive-icon>\n')
    (RES / "mipmap-anydpi-v26").mkdir(parents=True, exist_ok=True)
    for name in ("ic_launcher", "ic_launcher_round"):
        (RES / "mipmap-anydpi-v26" / f"{name}.xml").write_text(adaptive, encoding="utf-8")


def preview(path):
    """How common launcher masks show the adaptive icon, next to the start screen on a tall phone."""
    size = 432
    full = centred(icon_art().convert("RGBA"), icon_backdrop(size), FOREGROUND_SHARE)
    view = full.crop((72, 72, 360, 360))  # launchers show the middle 72 of 108 dp
    screen_width, screen_height = 360, 780
    screen = splash_backdrop().resize((screen_height, screen_height), Image.LANCZOS)
    screen = screen.crop(((screen_height - screen_width) // 2, 0, (screen_height + screen_width) // 2, screen_height))
    screen.alpha_composite(framed_splash().resize((screen_width, screen_width), Image.LANCZOS),
                           (0, (screen_height - screen_width) // 2))
    sheet = Image.new("RGBA", (288 + screen_width + 60, screen_height + 40), (40, 44, 52, 255))
    for i, radius in enumerate((144, 96)):
        mask = Image.new("L", view.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, 287, 287), radius=radius, fill=255)
        sheet.paste(view, (20, 20 + i * 308), mask)
    sheet.paste(screen, (328, 20))
    sheet.save(path)


if __name__ == "__main__":
    main()
