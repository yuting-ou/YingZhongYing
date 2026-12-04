#!/usr/bin/env python3
"""Render static UI polish mockups for 影中影. No product code is generated."""
from __future__ import annotations

import math
from pathlib import Path
from typing import Iterable

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parents[3]
OUT = ROOT / "docs" / "design-previews" / "ui-polish-v3"
OUT.mkdir(parents=True, exist_ok=True)

W, H = 1080, 2400
S = 3  # 360 x 800 dp -> 1080 x 2400 px
FONT_REG = "/System/Library/Fonts/Hiragino Sans GB.ttc"
FONT_BOLD = FONT_REG


def px(v: float) -> int:
    return round(v * S)


def font(size: float, bold: bool = False) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(FONT_BOLD if bold else FONT_REG, px(size), index=2 if bold else 0)


def rgba(hex_color: str, alpha: int = 255) -> tuple[int, int, int, int]:
    value = hex_color.lstrip("#")
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (alpha,)


def mix(a: tuple[int, int, int, int], b: tuple[int, int, int, int], t: float) -> tuple[int, int, int, int]:
    return tuple(round(a[i] * (1 - t) + b[i] * t) for i in range(4))  # type: ignore[return-value]


def rounded_mask(size: tuple[int, int], radius: float) -> Image.Image:
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), radius=px(radius), fill=255)
    return mask


def paste_rounded(base: Image.Image, img: Image.Image, xy: tuple[int, int], radius: float) -> None:
    layer = img.convert("RGBA")
    layer.putalpha(rounded_mask(layer.size, radius))
    base.alpha_composite(layer, xy)


def text(
    draw: ImageDraw.ImageDraw,
    xy: tuple[float, float],
    value: str,
    size: float,
    color: tuple[int, int, int, int],
    bold: bool = False,
    anchor: str = "la",
    spacing: float = 4,
    align: str = "left",
) -> None:
    draw.multiline_text(
        (px(xy[0]), px(xy[1])),
        value,
        font=font(size, bold),
        fill=color,
        anchor=anchor,
        spacing=px(spacing),
        align=align,
    )


def text_width(value: str, size: float, bold: bool = False) -> float:
    return font(size, bold).getlength(value) / S


def ellipsis(value: str, max_width: float, size: float, bold: bool = False) -> str:
    if text_width(value, size, bold) <= max_width:
        return value
    suffix = "…"
    while value and text_width(value + suffix, size, bold) > max_width:
        value = value[:-1]
    return value + suffix


def line(draw: ImageDraw.ImageDraw, points: Iterable[tuple[float, float]], fill, width: float = 1.5) -> None:
    draw.line([(px(x), px(y)) for x, y in points], fill=fill, width=max(1, px(width)), joint="curve")


def circle(draw: ImageDraw.ImageDraw, cx: float, cy: float, r: float, fill=None, outline=None, width: float = 1) -> None:
    draw.ellipse((px(cx - r), px(cy - r), px(cx + r), px(cy + r)), fill=fill, outline=outline, width=max(1, px(width)))


def make_background(dark: bool, seed: int = 0) -> Image.Image:
    top = rgba("#F8F5FF") if not dark else rgba("#0D0E13")
    bottom = rgba("#E8E3F6") if not dark else rgba("#15141D")
    img = Image.new("RGBA", (W, H), top)
    d = ImageDraw.Draw(img)
    for y in range(H):
        t = y / (H - 1)
        d.line([(0, y), (W, y)], fill=mix(top, bottom, t))
    blobs = [
        (80, 260, 300, rgba("#B9C7FF", 150), rgba("#8FA7FF", 80)),
        (310, 80, 260, rgba("#F5C7E8", 135), rgba("#E7A6D8", 70)),
        (260, 690, 340, rgba("#C6B5FD", 120), rgba("#A78BFA", 65)),
    ] if not dark else [
        (70, 250, 320, rgba("#3B3568", 150), rgba("#26213F", 80)),
        (320, 60, 280, rgba("#4A2F55", 120), rgba("#2B2035", 70)),
        (250, 720, 360, rgba("#233A5A", 125), rgba("#182538", 70)),
    ]
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    for i, (cx, cy, r, c1, c2) in enumerate(blobs):
        cx = (cx + seed * 17) % 360
        for rr in range(px(r), 0, -px(6)):
            t = 1 - rr / px(r)
            gd.ellipse((px(cx) - rr, px(cy) - rr, px(cx) + rr, px(cy) + rr), fill=mix(c2, c1, t))
    glow = glow.filter(ImageFilter.GaussianBlur(px(42)))
    img.alpha_composite(glow)
    return img


def glass_box(
    base: Image.Image,
    box: tuple[float, float, float, float],
    radius: float,
    dark: bool,
    alpha: int = 170,
    liquid: bool = False,
    blur: float = 10,
) -> None:
    x1, y1, x2, y2 = box
    rect = (px(x1), px(y1), px(x2), px(y2))
    size = (rect[2] - rect[0], rect[3] - rect[1])
    crop = base.crop(rect).filter(ImageFilter.GaussianBlur(px(blur)))
    overlay = Image.new("RGBA", size, rgba("#171821" if dark else "#FFFFFF", alpha))
    crop.alpha_composite(overlay)
    if liquid:
        sheen = Image.new("RGBA", size, (0, 0, 0, 0))
        sd = ImageDraw.Draw(sheen)
        sd.rectangle((0, 0, size[0], px(34)), fill=(255, 255, 255, 24 if dark else 70))
        crop.alpha_composite(sheen)
    paste_rounded(base, crop, (rect[0], rect[1]), radius)
    d = ImageDraw.Draw(base)
    d.rounded_rectangle(rect, radius=px(radius), outline=(255, 255, 255, 60 if dark else 175), width=px(1))
    if liquid:
        d.arc(rect, 196, 342, fill=(255, 255, 255, 150), width=px(1.4))


def icon(draw: ImageDraw.ImageDraw, name: str, cx: float, cy: float, size: float, color) -> None:
    s = size / 2
    if name == "close":
        line(draw, [(cx - s * .55, cy - s * .55), (cx + s * .55, cy + s * .55)], color, 1.8)
        line(draw, [(cx + s * .55, cy - s * .55), (cx - s * .55, cy + s * .55)], color, 1.8)
    elif name == "check":
        line(draw, [(cx - s * .62, cy), (cx - s * .12, cy + s * .48), (cx + s * .68, cy - s * .52)], color, 2)
    elif name == "chevron":
        line(draw, [(cx - s * .28, cy - s * .52), (cx + s * .22, cy), (cx - s * .28, cy + s * .52)], color, 1.8)
    elif name == "back":
        line(draw, [(cx + s * .35, cy - s * .62), (cx - s * .32, cy), (cx + s * .35, cy + s * .62)], color, 1.8)
        line(draw, [(cx - s * .32, cy), (cx + s * .62, cy)], color, 1.8)
    elif name == "plus":
        line(draw, [(cx - s * .6, cy), (cx + s * .6, cy)], color, 1.8)
        line(draw, [(cx, cy - s * .6), (cx, cy + s * .6)], color, 1.8)
    elif name == "location":
        circle(draw, cx, cy - s * .18, s * .46, outline=color, width=1.7)
        circle(draw, cx, cy - s * .18, s * .13, fill=color)
        line(draw, [(cx - s * .32, cy + s * .12), (cx, cy + s * .66), (cx + s * .32, cy + s * .12)], color, 1.7)
    elif name == "refresh":
        draw.arc((px(cx - s * .62), px(cy - s * .62), px(cx + s * .62), px(cy + s * .62)), 205, 515, fill=color, width=px(1.8))
        line(draw, [(cx + s * .58, cy - s * .42), (cx + s * .64, cy - s * .02), (cx + s * .22, cy - s * .12)], color, 1.8)
    elif name == "trash":
        draw.rounded_rectangle((px(cx - s * .43), px(cy - s * .34), px(cx + s * .43), px(cy + s * .62)), radius=px(3), outline=color, width=px(1.6))
        line(draw, [(cx - s * .62, cy - s * .45), (cx + s * .62, cy - s * .45)], color, 1.8)
        line(draw, [(cx - s * .2, cy - s * .62), (cx + s * .2, cy - s * .62)], color, 1.8)
        line(draw, [(cx - s * .16, cy - s * .12), (cx - s * .16, cy + s * .38)], color, 1.3)
        line(draw, [(cx + s * .16, cy - s * .12), (cx + s * .16, cy + s * .38)], color, 1.3)
    elif name == "share":
        circle(draw, cx - s * .48, cy, s * .13, fill=color)
        circle(draw, cx + s * .46, cy - s * .44, s * .13, fill=color)
        circle(draw, cx + s * .46, cy + s * .44, s * .13, fill=color)
        line(draw, [(cx - s * .34, cy - s * .04), (cx + s * .31, cy - s * .35)], color, 1.5)
        line(draw, [(cx - s * .34, cy + s * .04), (cx + s * .31, cy + s * .35)], color, 1.5)
    elif name == "settings":
        circle(draw, cx, cy, s * .42, outline=color, width=1.7)
        circle(draw, cx, cy, s * .14, outline=color, width=1.5)
        for i in range(8):
            a = i * math.pi / 4
            line(draw, [(cx + math.cos(a) * s * .48, cy + math.sin(a) * s * .48), (cx + math.cos(a) * s * .72, cy + math.sin(a) * s * .72)], color, 1.8)
    elif name == "image":
        draw.rounded_rectangle((px(cx - s * .68), px(cy - s * .55), px(cx + s * .68), px(cy + s * .55)), radius=px(5), outline=color, width=px(1.6))
        circle(draw, cx + s * .3, cy - s * .22, s * .11, fill=color)
        line(draw, [(cx - s * .52, cy + s * .34), (cx - s * .12, cy - s * .08), (cx + s * .12, cy + s * .18), (cx + s * .36, cy - s * .02), (cx + s * .55, cy + s * .34)], color, 1.5)
    elif name == "play":
        draw.polygon([(px(cx - s * .32), px(cy - s * .55)), (px(cx + s * .58), px(cy)), (px(cx - s * .32), px(cy + s * .55))], fill=color)
    elif name == "shield":
        line(draw, [(cx, cy - s * .68), (cx + s * .52, cy - s * .44), (cx + s * .42, cy + s * .28), (cx, cy + s * .66), (cx - s * .42, cy + s * .28), (cx - s * .52, cy - s * .44), (cx, cy - s * .68)], color, 1.6)
        line(draw, [(cx - s * .2, cy), (cx - s * .02, cy + s * .2), (cx + s * .26, cy - s * .22)], color, 1.6)
    elif name == "move":
        line(draw, [(cx - s * .55, cy), (cx + s * .55, cy)], color, 1.8)
        line(draw, [(cx + s * .18, cy - s * .38), (cx + s * .58, cy), (cx + s * .18, cy + s * .38)], color, 1.8)
    elif name == "grid":
        for dx in (-.42, .12):
            for dy in (-.42, .12):
                draw.rounded_rectangle((px(cx + s * dx), px(cy + s * dy), px(cx + s * dx + s * .3), px(cy + s * dy + s * .3)), radius=px(3), outline=color, width=px(1.4))
    elif name == "warning":
        line(draw, [(cx, cy - s * .65), (cx + s * .66, cy + s * .52), (cx - s * .66, cy + s * .52), (cx, cy - s * .65)], color, 1.7)
        line(draw, [(cx, cy - s * .2), (cx, cy + s * .16)], color, 1.8)
        circle(draw, cx, cy + s * .34, s * .045, fill=color)


def status_bar(img: Image.Image, dark: bool) -> None:
    d = ImageDraw.Draw(img)
    c = rgba("#F6F4FB") if dark else rgba("#1D1C24")
    text(d, (28, 20), "9:41", 13, c, bold=True)
    for i, h in enumerate((5, 8, 11, 14)):
        d.rounded_rectangle((px(286 + i * 5), px(33 - h), px(288 + i * 5), px(33)), radius=px(1), fill=c)
    d.rounded_rectangle((px(312), px(20), px(334), px(32)), radius=px(3), outline=c, width=px(1.2))
    d.rectangle((px(314), px(22), px(330), px(30)), fill=c)
    d.rectangle((px(335), px(24), px(337), px(28)), fill=c)


def thumbnail(kind: int, size: int = 256) -> Image.Image:
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    if kind == 0:
        for y in range(size):
            d.line([(0, y), (size, y)], fill=mix(rgba("#BFE3EA"), rgba("#E9F4EC"), y / size))
        d.polygon([(0, 170), (70, 78), (142, 170)], fill=rgba("#6FA88F"))
        d.polygon([(82, 170), (166, 58), (256, 170)], fill=rgba("#3F7D6C"))
        d.rectangle((0, 170, size, size), fill=rgba("#8EC6C7"))
        for y in (196, 214, 232):
            d.line([(30, y), (210, y)], fill=(255, 255, 255, 120), width=4)
    elif kind == 1:
        for y in range(size):
            d.line([(0, y), (size, y)], fill=mix(rgba("#F4B183"), rgba("#8E79C9"), y / size))
        d.polygon([(0, 220), (92, 70), (190, 220)], fill=rgba("#5D4B91"))
        d.polygon([(110, 220), (202, 92), (256, 220)], fill=rgba("#403561"))
        d.polygon([(58, 108), (92, 70), (126, 108)], fill=rgba("#FFF4EA"))
        d.polygon([(174, 124), (202, 92), (230, 124)], fill=rgba("#F8E7E2"))
    elif kind == 2:
        d.rectangle((0, 0, size, size), fill=rgba("#E8D5BA"))
        d.rounded_rectangle((28, 24, 126, 174), radius=10, fill=rgba("#B9D8E5"), outline=rgba("#8A6C4F"), width=8)
        d.ellipse((142, 142, 238, 210), fill=rgba("#D98A45"))
        d.polygon([(154, 158), (146, 108), (184, 138)], fill=rgba("#D98A45"))
        d.polygon([(214, 158), (226, 110), (194, 138)], fill=rgba("#D98A45"))
        circle(d, 176, 164, 5, fill=rgba("#3B2B24"))
        circle(d, 208, 164, 5, fill=rgba("#3B2B24"))
    elif kind == 3:
        for y in range(size):
            d.line([(0, y), (size, y)], fill=mix(rgba("#171B3D"), rgba("#3B3468"), y / size))
        circle(d, 204, 54, 24, fill=rgba("#F5E9B0"))
        for i, h in enumerate((86, 128, 104, 156, 118, 92)):
            x = i * 44 - 8
            d.rectangle((x, 256 - h, x + 38, 256), fill=rgba("#11162F"))
            for wy in range(256 - h + 14, 242, 22):
                for wx in range(x + 8, x + 32, 14):
                    if (wx + wy + i) % 3:
                        d.rectangle((wx, wy, wx + 5, wy + 7), fill=rgba("#F2C66D"))
    elif kind == 4:
        for y in range(size):
            d.line([(0, y), (size, y)], fill=mix(rgba("#F7C9DC"), rgba("#B9B5F2"), y / size))
        for cx, cy, r in ((54, 150, 42), (104, 132, 54), (166, 150, 48), (218, 170, 36)):
            circle(d, cx, cy, r, fill=(255, 255, 255, 220))
    else:
        d.rectangle((0, 0, size, size), fill=rgba("#9A6847"))
        circle(d, 128, 132, 82, fill=rgba("#F3E6CF"))
        circle(d, 128, 132, 60, fill=rgba("#6B3F2A"))
        d.arc((78, 82, 178, 182), 205, 335, fill=rgba("#D8B98F"), width=12)
        d.arc((92, 96, 164, 168), 205, 335, fill=rgba("#F7EEDC"), width=8)
    return img


def primary_button(img: Image.Image, box: tuple[float, float, float, float], label: str, dark: bool, enabled: bool = True) -> None:
    x1, y1, x2, y2 = box
    d = ImageDraw.Draw(img)
    fill = rgba("#5B5BD6") if not dark else rgba("#A7A5FF")
    if not enabled:
        fill = rgba("#8D8BA0", 120)
    d.rounded_rectangle((px(x1), px(y1), px(x2), px(y2)), radius=px((y2 - y1) / 2), fill=fill)
    d.arc((px(x1), px(y1), px(x2), px(y2)), 200, 338, fill=(255, 255, 255, 120), width=px(1.4))
    text(d, ((x1 + x2) / 2, (y1 + y2) / 2), label, 16, rgba("#FFFFFF") if not dark else rgba("#17161E"), bold=True, anchor="mm")


def icon_button(img: Image.Image, cx: float, cy: float, name: str, dark: bool, size: float = 44, tint=None) -> None:
    d = ImageDraw.Draw(img)
    c = tint or (rgba("#F2F0F8") if dark else rgba("#24232B"))
    d.ellipse((px(cx - size / 2), px(cy - size / 2), px(cx + size / 2), px(cy + size / 2)), fill=(255, 255, 255, 24 if dark else 95))
    icon(d, name, cx, cy, 18, c)


def toggle(draw: ImageDraw.ImageDraw, x: float, y: float, on: bool, dark: bool) -> None:
    fill = rgba("#6B69E8") if on else (rgba("#3A3945") if dark else rgba("#D8D5E2"))
    draw.rounded_rectangle((px(x), px(y), px(x + 46), px(y + 28)), radius=px(14), fill=fill)
    circle(draw, x + (32 if on else 14), y + 14, 11, fill=rgba("#FFFFFF"))


def render_main() -> Path:
    img = make_background(False)
    d = ImageDraw.Draw(img)
    status_bar(img, False)
    ink = rgba("#1D1C24")
    sub = rgba("#6E6A7A")
    primary = rgba("#5B5BD6")
    success = rgba("#278A63")
    warning = rgba("#A56A1B")

    text(d, (24, 58), "影中影", 34, ink, bold=True)
    text(d, (24, 103), "vivo 实况转换 · 双文件无损合一", 13, sub)

    glass_box(img, (24, 150, 336, 268), 24, False, alpha=185, blur=12)
    d = ImageDraw.Draw(img)
    icon(d, "location", 48, 178, 20, warning)
    text(d, (70, 164), "位置权限未开启", 14, ink, bold=True)
    text(d, (70, 186), "转换后可能丢失 GPS 地点", 12, sub)
    text(d, (318, 176), "去开启", 12, primary, bold=True, anchor="ra")
    line(d, [(40, 210), (320, 210)], (80, 70, 110, 35), 1)
    icon(d, "trash", 48, 236, 19, primary)
    text(d, (70, 222), "3 张原图可在 30 天内恢复", 13, ink)
    text(d, (318, 234), "查看", 12, primary, bold=True, anchor="ra")

    text(d, (24, 294), "已选 4 张", 20, ink, bold=True)
    text(d, (282, 300), "网格", 13, sub, anchor="ra")
    text(d, (334, 300), "清空", 13, primary, bold=True, anchor="ra")

    glass_box(img, (24, 332, 336, 604), 28, False, alpha=205, blur=9)
    d = ImageDraw.Draw(img)
    rows = [
        ("IMG_20250801_153402.jpg", "待转换", sub, 0, "pending"),
        ("IMG_20250801_113045.jpg", "转换中 42%", primary, 1, "busy"),
        ("IMG_20250801_141208.jpg", "完成", success, 2, "done"),
        ("IMG_20250801_185637.jpg", "完成 · 已恢复位置", success, 3, "done"),
    ]
    for i, (name, status, color, kind, state) in enumerate(rows):
        y = 344 + i * 64
        if i:
            line(d, [(40, y - 4), (320, y - 4)], (80, 70, 110, 28), 1)
        paste_rounded(img, thumbnail(kind, 192).resize((px(44), px(44)), Image.Resampling.LANCZOS), (px(40), px(y + 6)), 12)
        d = ImageDraw.Draw(img)
        text(d, (96, y + 4), ellipsis(name, 218, 13), 13, ink, bold=True)
        text(d, (96, y + 27), status, 12, color)
        if state == "busy":
            d.rounded_rectangle((px(96), px(y + 48), px(240), px(y + 51)), radius=px(2), fill=(91, 91, 214, 45))
            d.rounded_rectangle((px(96), px(y + 48), px(157), px(y + 51)), radius=px(2), fill=primary)
        if state in ("done", "pending"):
            icon_button(img, 292 if state == "done" else 316, y + 36, "share" if state == "done" else "close", False, 40, sub)
        if state == "done":
            icon_button(img, 322, y + 36, "close", False, 40, sub)

    glass_box(img, (24, 620, 336, 684), 26, False, alpha=150, liquid=True, blur=7)
    d = ImageDraw.Draw(img)
    text(d, (40, 632), "已处理 2/4 张", 14, ink, bold=True)
    text(d, (302, 633), "50%", 12, primary, bold=True, anchor="ra")
    icon(d, "chevron", 320, 642, 10, primary)
    d.rounded_rectangle((px(40), px(657), px(320), px(661)), radius=px(2), fill=(91, 91, 214, 40))
    d.rounded_rectangle((px(40), px(657), px(180), px(661)), radius=px(2), fill=primary)
    text(d, (40, 666), "输出 DCIM/Camera · 保留原图", 11, sub)

    glass_box(img, (24, 706, 336, 772), 33, False, alpha=175, liquid=True, blur=6)
    d = ImageDraw.Draw(img)
    icon(d, "image", 72, 730, 21, ink)
    text(d, (72, 748), "选择", 11, sub, anchor="ma")
    primary_button(img, (112, 716, 248, 762), "开始转换（2）", False)
    icon(d, "settings", 288, 730, 21, ink)
    text(d, (288, 748), "设置", 11, sub, anchor="ma")
    d.rounded_rectangle((px(138), px(792), px(222), px(796)), radius=px(2), fill=(40, 38, 50, 150))

    path = OUT / "01-main-light.png"
    img.convert("RGB").save(path, quality=95)
    return path


def section_label(draw: ImageDraw.ImageDraw, y: float, label: str, dark: bool) -> None:
    c = rgba("#F4F2FA") if dark else rgba("#211F29")
    draw.rounded_rectangle((px(24), px(y + 7), px(38), px(y + 10)), radius=px(2), fill=rgba("#A7A5FF") if dark else rgba("#5B5BD6"))
    text(draw, (46, y), label, 14, c, bold=True)


def slider(draw: ImageDraw.ImageDraw, x: float, y: float, width: float, value: float, dark: bool) -> None:
    track = rgba("#43414F") if dark else rgba("#D9D6E3")
    fill = rgba("#A7A5FF") if dark else rgba("#5B5BD6")
    draw.rounded_rectangle((px(x), px(y), px(x + width), px(y + 5)), radius=px(3), fill=track)
    draw.rounded_rectangle((px(x), px(y), px(x + width * value), px(y + 5)), radius=px(3), fill=fill)
    circle(draw, x + width * value, y + 2.5, 8, fill=rgba("#FFFFFF"), outline=fill, width=1.2)


def render_settings() -> Path:
    img = make_background(True, seed=2)
    d = ImageDraw.Draw(img)
    status_bar(img, True)
    ink = rgba("#F5F3FA")
    sub = rgba("#AAA6B7")
    primary = rgba("#A7A5FF")
    success = rgba("#79D7AE")

    icon_button(img, 44, 76, "back", True, 44, ink)
    text(d, (76, 58), "设置", 28, ink, bold=True)

    glass_box(img, (24, 112, 336, 182), 26, True, alpha=205, blur=10)
    d = ImageDraw.Draw(img)
    text(d, (40, 124), "已添加 4 张照片", 16, ink, bold=True)
    text(d, (40, 150), "保存到 DCIM/Camera · 保留原图", 12, sub)
    icon(d, "shield", 312, 142, 22, success)

    section_label(d, 202, "输出", True)
    glass_box(img, (24, 228, 336, 288), 24, True, alpha=190, blur=9)
    d = ImageDraw.Draw(img)
    text(d, (40, 240), "输出目录", 14, ink, bold=True)
    text(d, (40, 262), "DCIM/Camera", 12, sub)
    icon(d, "chevron", 314, 258, 12, sub)

    section_label(d, 308, "转换后处理", True)
    glass_box(img, (24, 334, 174, 438), 24, True, alpha=185, blur=9)
    glass_box(img, (186, 334, 336, 438), 24, True, alpha=185, blur=9)
    d = ImageDraw.Draw(img)
    icon(d, "move", 48, 358, 19, primary)
    toggle(d, 116, 348, True, True)
    text(d, (40, 382), "移到相机相册", 13, ink, bold=True)
    text(d, (40, 404), "保存到 DCIM/Camera", 11, sub)
    icon(d, "trash", 210, 358, 19, sub)
    toggle(d, 278, 348, False, True)
    text(d, (202, 382), "删除原图", 13, ink, bold=True)
    text(d, (202, 404), "转换成功后处理", 11, sub)

    section_label(d, 458, "转换性能", True)
    glass_box(img, (24, 484, 336, 636), 26, True, alpha=205, blur=9)
    d = ImageDraw.Draw(img)
    icon(d, "refresh", 48, 508, 19, primary)
    text(d, (70, 496), "手动调节", 14, ink, bold=True)
    text(d, (70, 518), "按下方参数执行", 11, sub)
    toggle(d, 290, 498, True, True)
    labels = ["省电", "均衡", "性能"]
    for i, label in enumerate(labels):
        x1 = 40 + i * 94
        selected = i == 1
        d.rounded_rectangle((px(x1), px(544), px(x1 + 86), px(574)), radius=px(15), fill=(167, 165, 255, 45 if selected else 18), outline=(167, 165, 255, 120 if selected else 40), width=px(1))
        text(d, (x1 + 43, 559), label, 12, primary if selected else sub, bold=selected, anchor="mm")
    text(d, (40, 588), "转换并发", 12, ink)
    text(d, (320, 588), "2 张", 12, primary, bold=True, anchor="ra")
    slider(d, 40, 610, 280, .25, True)

    section_label(d, 656, "玻璃效果", True)
    glass_box(img, (24, 682, 336, 770), 26, True, alpha=195, blur=9)
    d = ImageDraw.Draw(img)
    text(d, (40, 694), "玻璃画质", 13, ink, bold=True)
    d.rounded_rectangle((px(210), px(690), px(320), px(722)), radius=px(16), fill=(255, 255, 255, 18), outline=(255, 255, 255, 45), width=px(1))
    d.rounded_rectangle((px(263), px(694), px(316), px(718)), radius=px(12), fill=(255, 255, 255, 52))
    text(d, (236, 706), "流畅", 11, sub, anchor="mm")
    text(d, (289, 706), "标准", 11, primary, bold=True, anchor="mm")
    line(d, [(40, 734), (320, 734)], (255, 255, 255, 28), 1)
    text(d, (40, 744), "滚动时降低玻璃成本", 12, ink)
    toggle(d, 290, 740, False, True)

    d.rounded_rectangle((px(138), px(790), px(222), px(794)), radius=px(2), fill=(235, 232, 245, 130))
    path = OUT / "02-settings-dark.png"
    img.convert("RGB").save(path, quality=95)
    return path


def render_viewer_error() -> Path:
    img = make_background(True, seed=4)
    bg = thumbnail(3, 512).resize((W, H), Image.Resampling.LANCZOS).filter(ImageFilter.GaussianBlur(px(34)))
    bg = bg.convert("RGBA")
    bg.putalpha(120)
    img.alpha_composite(bg)
    scrim = Image.new("RGBA", (W, H), (5, 6, 12, 188))
    img.alpha_composite(scrim)
    d = ImageDraw.Draw(img)
    status_bar(img, True)
    ink = rgba("#F7F5FB")
    sub = rgba("#B7B3C2")
    primary = rgba("#A7A5FF")
    danger = rgba("#FF9C9C")

    icon_button(img, 44, 78, "close", True, 44, ink)
    text(d, (76, 62), "IMG_20250801_153402.jpg", 13, ink, bold=True)
    text(d, (76, 84), "3 / 4", 11, sub)
    d.rounded_rectangle((px(286), px(62), px(334), px(90)), radius=px(14), fill=(255, 255, 255, 28), outline=(255, 255, 255, 55), width=px(1))
    text(d, (310, 76), "原图", 11, ink, anchor="mm")

    # Two offset photo cards: the product's "photo inside a photo" motif.
    card1 = Image.new("RGBA", (px(150), px(174)), (255, 255, 255, 20))
    cd1 = ImageDraw.Draw(card1)
    cd1.rounded_rectangle((0, 0, card1.width - 1, card1.height - 1), radius=px(24), outline=(255, 255, 255, 45), width=px(1))
    card1 = card1.rotate(8, resample=Image.Resampling.BICUBIC, expand=True)
    img.alpha_composite(card1, (px(96), px(238)))
    card2 = Image.new("RGBA", (px(150), px(174)), (18, 18, 26, 235))
    cd2 = ImageDraw.Draw(card2)
    cd2.rounded_rectangle((0, 0, card2.width - 1, card2.height - 1), radius=px(24), fill=(18, 18, 26, 235), outline=(255, 255, 255, 90), width=px(1))
    icon(cd2, "image", 75, 78, 46, (255, 255, 255, 150))
    line(cd2, [(112, 112), (136, 136)], (255, 156, 156, 220), 3)
    card2 = card2.rotate(-5, resample=Image.Resampling.BICUBIC, expand=True)
    img.alpha_composite(card2, (px(112), px(226)))
    d = ImageDraw.Draw(img)

    text(d, (180, 448), "暂时无法打开这张照片", 20, ink, bold=True, anchor="ma")
    text(d, (180, 482), "文件可能已被移动或删除。\n你可以重试，或到系统相册中查看。", 13, sub, anchor="ma", spacing=7, align="center")

    primary_button(img, (92, 556, 268, 604), "重试", True)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((px(92), px(556), px(268), px(604)), radius=px(24), outline=(255, 255, 255, 70), width=px(1))
    text(d, (180, 626), "在相册中打开", 13, primary, bold=True, anchor="ma")
    text(d, (180, 724), "从列表移除", 12, danger, anchor="ma")
    text(d, (180, 758), "不会删除系统相册中的原文件", 10, sub, anchor="ma")

    d.rounded_rectangle((px(138), px(790), px(222), px(794)), radius=px(2), fill=(235, 232, 245, 130))
    path = OUT / "03-viewer-error-dark.png"
    img.convert("RGB").save(path, quality=95)
    return path


def render_overview(paths: list[Path]) -> Path:
    canvas = Image.new("RGBA", (1500, 1020), rgba("#111117"))
    d = ImageDraw.Draw(canvas)
    title_font = ImageFont.truetype(FONT_BOLD, 34, index=2)
    sub_font = ImageFont.truetype(FONT_REG, 18, index=0)
    label_font = ImageFont.truetype(FONT_BOLD, 18, index=2)
    d.text((70, 40), "影中影 · UI 打磨方向 A / 静镜", font=title_font, fill=rgba("#F5F3FA"))
    d.text((70, 88), "更清晰的字号层级 · 更少的玻璃层 · 更明确的状态语义", font=sub_font, fill=rgba("#AAA6B7"))
    labels = ["主界面 / 信息做减", "设置 / 分组与留白", "异常状态 / 可恢复"]
    for i, (path, label) in enumerate(zip(paths, labels)):
        phone = Image.open(path).convert("RGBA").resize((360, 800), Image.Resampling.LANCZOS)
        x = 70 + i * 470
        y = 140
        shadow = Image.new("RGBA", phone.size, (0, 0, 0, 0))
        sd = ImageDraw.Draw(shadow)
        sd.rounded_rectangle((0, 0, phone.width - 1, phone.height - 1), radius=42, fill=(0, 0, 0, 150))
        shadow = shadow.filter(ImageFilter.GaussianBlur(18))
        canvas.alpha_composite(shadow, (x + 10, y + 14))
        mask = Image.new("L", phone.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, phone.width - 1, phone.height - 1), radius=42, fill=255)
        phone.putalpha(mask)
        canvas.alpha_composite(phone, (x, y))
        bbox = d.textbbox((0, 0), label, font=label_font)
        tw = bbox[2] - bbox[0]
        d.text((x + 180 - tw / 2, 962), label, font=label_font, fill=rgba("#F5F3FA"))
    path = OUT / "00-overview.png"
    canvas.convert("RGB").save(path, quality=95)
    return path


def main() -> None:
    paths = [render_main(), render_settings(), render_viewer_error()]
    overview = render_overview(paths)
    for path in [overview, *paths]:
        print(path)


if __name__ == "__main__":
    main()
