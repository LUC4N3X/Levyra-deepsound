#!/usr/bin/env python3
import argparse
import math
from dataclasses import dataclass
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app" / "src" / "main" / "res"
DESKTOP_ICONS = ROOT / "desktop" / "app" / "src" / "main" / "launcher-icons"
DENSITIES = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}
CANVAS_DP = 108
SAFE_INSET_DP = 10
SPLASH_INSET_DP = 12
DESKTOP_SIZE = 256
DESKTOP_MARGIN = 14 / 512
DESKTOP_CORNER = 0.093
DESKTOP_GLYPH_SCALE = 1.39
DESKTOP_GLYPH_LIFT = 0.012


@dataclass(frozen=True)
class Background:
    start: str
    end: str
    radial: bool = True

    @property
    def flat(self) -> bool:
        return self.start == self.end


@dataclass(frozen=True)
class Glyph:
    start: str | None = None
    end: str | None = None

    @property
    def brand(self) -> bool:
        return self.start is None


@dataclass(frozen=True)
class Icon:
    id: str
    background: Background
    glyph: Glyph


ICONS = [
    Icon("midnight", Background("#000000", "#000000"), Glyph()),
    Icon("daylight", Background("#FFFFFF", "#ECE9F4"), Glyph()),
    Icon("onyx", Background("#1E1E22", "#0C0C0E"), Glyph("#F4F4F6", "#F4F4F6")),
    Icon("porcelain", Background("#FFFFFF", "#ECECEE"), Glyph("#17171B", "#17171B")),
    Icon("graphite", Background("#4A4B52", "#2C2D32"), Glyph("#ECECF0", "#ECECF0")),
    Icon("ocean", Background("#123A5E", "#071A2E"), Glyph("#BFE6FF", "#7CC4F5")),
    Icon("forest", Background("#17402B", "#0A1F14"), Glyph("#C8F2D6", "#86D6A3")),
    Icon("ember", Background("#5A2210", "#260C05"), Glyph("#FFD9C2", "#FF9F70")),
    Icon("rose", Background("#5A1832", "#280916"), Glyph("#FFD6E4", "#FF94B8")),
    Icon("violet", Background("#3A2378", "#150B33"), Glyph("#E4DAFF", "#B49CFF")),
    Icon("gold", Background("#1C1A17", "#0A0908"), Glyph("#FBE3A6", "#C8913A")),
]


def rgb(value: str) -> tuple[int, int, int]:
    value = value.lstrip("#")
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4))


def mix(a: tuple[int, ...], b: tuple[int, ...], t: float) -> tuple[int, ...]:
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def radial_factor(x: float, y: float) -> float:
    return min(1.0, math.hypot(x - 0.5, y - 0.3) / 0.85)


def background_image(background: Background, size: int) -> Image.Image:
    start, end = rgb(background.start), rgb(background.end)
    if background.flat:
        return Image.new("RGB", (size, size), start)
    image = Image.new("RGB", (size, size))
    pixels = image.load()
    for y in range(size):
        for x in range(size):
            u, v = (x + 0.5) / size, (y + 0.5) / size
            t = radial_factor(u, v) if background.radial else v
            pixels[x, y] = mix(start, end, t)
    return image


def glyph_fill(glyph: Glyph, size: int) -> Image.Image:
    start, end = rgb(glyph.start), rgb(glyph.end)
    if start == end:
        return Image.new("RGB", (size, size), start)
    image = Image.new("RGB", (size, size))
    pixels = image.load()
    for y in range(size):
        for x in range(size):
            t = max(0.0, min(1.0, ((x + y) / (2 * size) - 0.2) / 0.6))
            pixels[x, y] = mix(start, end, t)
    return image


def mask(size: int) -> Image.Image:
    source = Image.open(RES / "mipmap-xxxhdpi" / "ic_launcher_monochrome.png").convert("RGBA")
    return source.getchannel("A").resize((size, size), Image.LANCZOS)


def brand(size: int) -> Image.Image:
    source = Image.open(RES / "mipmap-xxxhdpi" / "ic_launcher_foreground.png").convert("RGBA")
    return source.resize((size, size), Image.LANCZOS)


def foreground(glyph: Glyph, size: int) -> Image.Image:
    if glyph.brand:
        return brand(size)
    layer = glyph_fill(glyph, size).convert("RGBA")
    layer.putalpha(mask(size))
    return layer


def safe_foreground(glyph: Glyph, size: int) -> Image.Image:
    inner = round(size * (CANVAS_DP - 2 * SAFE_INSET_DP) / CANVAS_DP)
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    offset = (size - inner) // 2
    canvas.alpha_composite(foreground(glyph, inner), (offset, offset))
    return canvas


def default_desktop(size: int) -> Image.Image:
    source = Image.open(ROOT / "desktop" / "app" / "src" / "main" / "resources" / "icons" / "levyra.png").convert("RGBA")
    return source.resize((size, size), Image.LANCZOS)


def desktop_icon(icon: Icon, size: int) -> Image.Image:
    scale = 4
    big = size * scale
    margin = round(big * DESKTOP_MARGIN)
    tile = big - 2 * margin
    body = background_image(icon.background, tile).convert("RGBA")
    glyph_size = round(tile * DESKTOP_GLYPH_SCALE)
    start = (glyph_size - tile) // 2
    top = start + round(tile * DESKTOP_GLYPH_LIFT)
    body.alpha_composite(foreground(icon.glyph, glyph_size).crop((start, top, start + tile, top + tile)))
    shape = Image.new("L", (tile, tile), 0)
    ImageDraw.Draw(shape).rounded_rectangle((0, 0, tile - 1, tile - 1), radius=round(tile * DESKTOP_CORNER), fill=255)
    body.putalpha(ImageChops.multiply(body.getchannel("A"), shape))
    canvas = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    canvas.alpha_composite(body, (margin, margin))
    return canvas.resize((size, size), Image.LANCZOS)


def adaptive_preview(icon: Icon | None, size: int) -> Image.Image:
    if icon is None:
        back = Image.open(RES / "mipmap-xxxhdpi" / "ic_launcher_background.png").convert("RGBA").resize((size, size), Image.LANCZOS)
        front = safe_foreground(Glyph(), size)
    else:
        back = background_image(icon.background, size).convert("RGBA")
        front = safe_foreground(icon.glyph, size)
    back.alpha_composite(front)
    circle = Image.new("L", (size, size), 0)
    inset = round(size * 18 / 108)
    ImageDraw.Draw(circle).ellipse((inset, inset, size - inset, size - inset), fill=255)
    back.putalpha(circle)
    return back.crop((inset, inset, size - inset, size - inset))


def vector_background(background: Background) -> str:
    header = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
    )
    if background.flat:
        return (
            header
            + '    android:width="108dp"\n    android:height="108dp"\n'
            + '    android:viewportWidth="108"\n    android:viewportHeight="108">\n'
            + f'    <path\n        android:fillColor="{background.start}"\n'
            + '        android:pathData="M0,0h108v108h-108z" />\n</vector>\n'
        )
    return (
        header
        + '    xmlns:aapt="http://schemas.android.com/aapt"\n'
        + '    android:width="108dp"\n    android:height="108dp"\n'
        + '    android:viewportWidth="108"\n    android:viewportHeight="108">\n'
        + '    <path android:pathData="M0,0h108v108h-108z">\n'
        + '        <aapt:attr name="android:fillColor">\n'
        + '            <gradient\n'
        + '                android:type="radial"\n'
        + '                android:centerX="54"\n'
        + '                android:centerY="32.4"\n'
        + '                android:gradientRadius="91.8"\n'
        + f'                android:startColor="{background.start}"\n'
        + f'                android:endColor="{background.end}" />\n'
        + '        </aapt:attr>\n    </path>\n</vector>\n'
    )


def adaptive_xml(icon: Icon, themed: bool) -> str:
    front = "@drawable/ic_launcher_foreground_safe" if icon.glyph.brand else f"@mipmap/ic_launcher_{icon.id}_foreground"
    lines = [
        '<?xml version="1.0" encoding="utf-8"?>',
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">',
        f'    <background android:drawable="@drawable/ic_launcher_{icon.id}_background" />',
        f'    <foreground android:drawable="{front}" />',
    ]
    if themed:
        lines.append('    <monochrome android:drawable="@drawable/ic_launcher_monochrome_safe" />')
    lines.append("</adaptive-icon>")
    return "\n".join(lines) + "\n"


def splash_foreground_xml(icon: Icon) -> str:
    inner = CANVAS_DP - 2 * SAFE_INSET_DP
    target = (CANVAS_DP - 2 * SPLASH_INSET_DP) / CANVAS_DP
    inset = round((CANVAS_DP - CANVAS_DP * target * CANVAS_DP / inner) / 2, 2)
    lines = [
        '<?xml version="1.0" encoding="utf-8"?>',
        '<inset xmlns:android="http://schemas.android.com/apk/res/android"',
        f'    android:drawable="@mipmap/ic_launcher_{icon.id}_foreground"',
        f'    android:insetLeft="{inset:g}dp"',
        f'    android:insetTop="{inset:g}dp"',
        f'    android:insetRight="{inset:g}dp"',
        f'    android:insetBottom="{inset:g}dp" />',
    ]
    return "\n".join(lines) + "\n"


def splash_xml(icon: Icon) -> str:
    front = "@drawable/ic_launcher_splash_foreground" if icon.glyph.brand else f"@drawable/ic_launcher_{icon.id}_splash_foreground"
    lines = [
        '<?xml version="1.0" encoding="utf-8"?>',
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">',
        f'    <background android:drawable="@drawable/ic_launcher_{icon.id}_background" />',
        f'    <foreground android:drawable="{front}" />',
        "</adaptive-icon>",
    ]
    return "\n".join(lines) + "\n"


def write_android() -> None:
    for icon in ICONS:
        (RES / "mipmap-anydpi-v26" / f"ic_launcher_{icon.id}_splash.xml").write_text(splash_xml(icon), encoding="utf-8", newline="\n")
        if not icon.glyph.brand:
            (RES / "drawable" / f"ic_launcher_{icon.id}_splash_foreground.xml").write_text(splash_foreground_xml(icon), encoding="utf-8", newline="\n")
        (RES / "drawable" / f"ic_launcher_{icon.id}_background.xml").write_text(vector_background(icon.background), encoding="utf-8", newline="\n")
        (RES / "mipmap-anydpi-v26" / f"ic_launcher_{icon.id}.xml").write_text(adaptive_xml(icon, themed=False), encoding="utf-8", newline="\n")
        (RES / "mipmap-anydpi-v33" / f"ic_launcher_{icon.id}.xml").write_text(adaptive_xml(icon, themed=True), encoding="utf-8", newline="\n")
        if icon.glyph.brand:
            continue
        for density, size in DENSITIES.items():
            safe_foreground(icon.glyph, size).save(RES / f"mipmap-{density}" / f"ic_launcher_{icon.id}_foreground.webp", "WEBP", lossless=True, quality=100, method=6)


def write_desktop() -> None:
    DESKTOP_ICONS.mkdir(parents=True, exist_ok=True)
    for icon in ICONS:
        desktop_icon(icon, DESKTOP_SIZE).save(DESKTOP_ICONS / f"levyra_icon_{icon.id}.png", optimize=True)


def write_preview(path: Path) -> None:
    cell = 160
    tiles = [adaptive_preview(None, cell + 2 * round(cell * 18 / 72))] + [adaptive_preview(icon, cell + 2 * round(cell * 18 / 72)) for icon in ICONS]
    desktop = [default_desktop(cell)] + [desktop_icon(icon, cell) for icon in ICONS]
    columns = len(tiles)
    sheet = Image.new("RGBA", (columns * (cell + 24) + 24, 2 * (cell + 24) + 24), (128, 128, 136, 255))
    for index, (tile, desk) in enumerate(zip(tiles, desktop)):
        x = 24 + index * (cell + 24)
        sheet.alpha_composite(tile.resize((cell, cell), Image.LANCZOS), (x, 24))
        sheet.alpha_composite(desk, (x, 48 + cell))
    sheet.save(path)


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate Levyra alternative launcher icons for Android and desktop.")
    parser.add_argument("--preview", type=Path, help="write a contact sheet instead of the resources")
    args = parser.parse_args()
    if args.preview:
        write_preview(args.preview)
        return
    write_android()
    write_desktop()


if __name__ == "__main__":
    main()
