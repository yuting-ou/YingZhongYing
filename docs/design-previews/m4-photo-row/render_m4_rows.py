#!/usr/bin/env python3
"""M4 列表行降噪 · 例图：四个行状态（待转换/转换中/完成/失败）现状 vs 方案。
现状=三芯片恒显+状态重复（test5 形态）；方案=去 JPG 芯片、状态单点表达、缩略图 48→56dp。
3x 比例（1080px = 360dp）。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

OUT = Path(__file__).resolve().parent
FONT = "/System/Library/Fonts/Hiragino Sans GB.ttc"
INK = (29, 28, 36, 255)
SUB = (110, 106, 122, 255)
PRIMARY = (91, 91, 214, 255)
SUCCESS = (39, 138, 99, 255)
RED = (203, 61, 61, 255)
WHITE = (255, 255, 255, 255)
CARD = (255, 255, 255, 238)

W, MX = 1080, 48
CW = W - MX * 2          # 卡宽 984
CHIP_X = MX + 210        # 芯片/文本与文件名同列（70dp）
ROW_R = 60


def f(size, bold=False):
    return ImageFont.truetype(FONT, size, index=2 if bold else 0)


def T(d, xy, s, size, color=INK, bold=False, anchor="la"):
    d.text(xy, s, font=f(size, bold), fill=color, anchor=anchor)


def tw(s, size, bold=False):
    return f(size, bold).getlength(s)


def rr(d, box, r, fill, outline=None, w=1):
    d.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=w)


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def grad(w, h):
    top, mid, bot = (240, 235, 250), (249, 240, 246), (236, 238, 252)
    img = Image.new("RGBA", (w, h))
    d = ImageDraw.Draw(img)
    for y in range(h):
        t = y / max(h - 1, 1)
        c = lerp(top, mid, t * 2) if t < .5 else lerp(mid, bot, (t - .5) * 2)
        d.line([(0, y), (w, y)], fill=c + (255,))
    return img


def chip(d, x, y, label, color):
    w = tw(label, 36, True) + 48
    rr(d, (x, y, x + w, y + 72), 36, (color[0], color[1], color[2], 26))
    T(d, (x + w // 2, y + 36), label, 36, color, True, "mm")
    return w


def thumb(d, x, y, size, busy=False, state="idle"):
    rr(d, (x, y, x + size, y + size), 36, (226, 224, 238, 255))
    cx, cy = x + size // 2, y + size // 2
    d.rounded_rectangle((cx - 34, cy - 26, cx + 34, cy + 26), 10, (255, 255, 255, 255))
    d.ellipse((cx - 20, cy - 16, cx - 8, cy - 4), outline=(150, 146, 165), width=4)
    d.line([(cx - 26, cy + 18), (cx - 6, cy - 2), (cx + 8, cy + 10), (cx + 26, cy - 6)],
           fill=(150, 146, 165), width=4, joint="curve")
    rr(d, (x - 6, y + size - 42, x + 34, y + size - 2), 20, (255, 255, 255, 255), (110, 106, 122, 40), 2)
    d.polygon([(x + 6, y + size - 32), (x + 24, y + size - 22), (x + 6, y + size - 12)], fill=(110, 106, 122))
    if state == "done":
        d.ellipse((x + size - 38, y + size - 38, x + size - 4, y + size - 4), fill=SUCCESS)
        d.line([(x + size - 29, y + size - 21), (x + size - 22, y + size - 14),
                (x + size - 10, y + size - 27)], fill=WHITE, width=4, joint="curve")
    if state == "failed":
        d.ellipse((x + size - 38, y + size - 38, x + size - 4, y + size - 4), fill=RED)
        d.rectangle((x + size - 23, y + size - 29, x + size - 19, y + size - 15), fill=WHITE)
        d.rectangle((x + size - 23, y + size - 12, x + size - 19, y + size - 8), fill=WHITE)
    if busy:
        d.arc((x - 8, y - 8, x + size + 8, y + size + 8), 300, 120, fill=PRIMARY, width=8)


def action(d, cx, cy, name, color=SUB):
    d.ellipse((cx - 42, cy - 42, cx + 42, cy + 42), fill=(255, 255, 255, 220), outline=(110, 106, 122, 35), width=2)
    if name == "share":
        for px, py in ((cx - 12, cy), (cx + 12, cy - 13), (cx + 12, cy + 13)):
            d.ellipse((px - 8, py - 8, px + 8, py + 8), fill=color)
        d.line([(cx - 9, cy - 2), (cx + 9, cy - 11)], fill=color, width=4)
        d.line([(cx - 9, cy + 2), (cx + 9, cy + 11)], fill=color, width=4)
    elif name == "close":
        d.line([(cx - 14, cy - 14), (cx + 14, cy + 14)], fill=color, width=5)
        d.line([(cx + 14, cy - 14), (cx - 14, cy + 14)], fill=color, width=5)


def row_h(name, chips, note_line=None, busy=False, actions=(), thumb_dp=48):
    """按内容累计行高，与 row() 的绘制逻辑一致。"""
    del name
    max_x = MX + CW - 48
    x, n_lines = CHIP_X, 1
    for label, _ in chips:
        w = tw(label, 36, True) + 48
        if x + w > max_x and x > CHIP_X:
            n_lines += 1
            x = CHIP_X
        x += w + 12
    return (30 + 52 + n_lines * 84 + (54 if note_line else 0)
            + (22 if busy else 0) + (108 if actions else 0) + 18)


def row(d, y, name, chips, note_line=None, note_color=SUB, busy=False,
        actions=(), tint=None, thumb_dp=48, state="idle"):
    th = thumb_dp * 3
    h = row_h(name, chips, note_line, busy, actions, thumb_dp)
    rr(d, (MX, y, MX + CW, y + h), ROW_R, CARD, (110, 106, 122, 30), 2)
    if tint:
        rr(d, (MX, y, MX + CW, y + h), ROW_R, (tint[0], tint[1], tint[2], 24))
    thumb(d, MX + 36, y + 30, th, busy, state)
    ty = y + 30
    T(d, (CHIP_X, ty), name, 39, INK, True)
    cy = ty + 52
    max_x = MX + CW - 48
    x = CHIP_X
    for label, color in chips:
        w = tw(label, 36, True) + 48
        if x + w > max_x and x > CHIP_X:
            cy += 84
            x = CHIP_X
        chip(d, x, cy, label, color)
        x += w + 12
    ny = cy + 78
    if note_line:
        T(d, (CHIP_X, ny), note_line, 36, note_color)
        ny += 54
    if busy:
        rr(d, (CHIP_X, ny, MX + CW - 48, ny + 14), 7, (110, 106, 122, 40))
        rr(d, (CHIP_X, ny, CHIP_X + int((MX + CW - 48 - CHIP_X) * 0.42), ny + 14), 7, PRIMARY)
        ny += 22
    if actions:
        ax = MX + CW - 96
        ay = y + h - 78
        for name_a in reversed(actions):
            action(d, ax, ay, name_a)
            ax -= 108
    return h


def sheet():
    NAME_DONE = "IMG_20250801_153402.jpg"
    NAME_BUSY = "IMG_20250801_113045.jpg"
    NAME_FAIL = "IMG_20260831_102233.jpg"
    NAME_WAIT = "IMG_20260831_194501.jpg"

    def block(kind):
        img = grad(W, 20)
        d = ImageDraw.Draw(img)
        y = 0
        y += row(d, y, NAME_WAIT,
                 [("待转换", SUB), ("JPG", SUB), ("位置待检查", SUB)]) + 26
        y += row(d, y, NAME_BUSY,
                 [("转换中… 42%", PRIMARY), ("JPG", SUB), ("处理中", PRIMARY)],
                 busy=True, thumb_dp=56 if kind == "new" else 48) + 26
        if kind == "old":
            y += row(d, y, NAME_DONE,
                     [("完成：已以原名移入相机相册", SUCCESS), ("JPG", SUB), ("位置正常", SUCCESS)],
                     note_line="完成：已以原名移入相机相册", note_color=SUCCESS,
                     actions=("share", "close"), state="done") + 26
            y += row(d, y, NAME_FAIL,
                     [("失败", RED), ("JPG", SUB), ("位置待检查", SUB)],
                     note_line="失败：源文件已丢失", note_color=RED,
                     actions=("close",), tint=RED, state="failed")
        else:
            y += row(d, y, NAME_DONE,
                     [("完成", SUCCESS), ("位置正常", SUCCESS)],
                     note_line="已以原名移入相机相册", note_color=SUCCESS,
                     actions=("share", "close"), state="done", thumb_dp=56) + 26
            y += row(d, y, NAME_FAIL,
                     [("失败", RED), ("位置待检查", SUB)],
                     note_line="源文件已丢失", note_color=RED,
                     actions=("close",), tint=RED, state="failed", thumb_dp=56)
        return y

    # 先测高再渲染
    h_old = block_h = row_h(NAME_WAIT, [("待转换", SUB), ("JPG", SUB), ("位置待检查", SUB)]) + 26 \
        + row_h(NAME_BUSY, [("转换中… 42%", PRIMARY), ("JPG", SUB), ("处理中", PRIMARY)], busy=True) + 26 \
        + row_h(NAME_DONE, [("完成：已以原名移入相机相册", SUCCESS), ("JPG", SUB), ("位置正常", SUCCESS)],
                note_line="x", actions=("share", "close")) + 26 \
        + row_h(NAME_FAIL, [("失败", RED), ("JPG", SUB), ("位置待检查", SUB)],
                note_line="x", actions=("close",))
    h_new = row_h(NAME_WAIT, [("待转换", SUB), ("位置待检查", SUB)]) + 26 \
        + row_h(NAME_BUSY, [("转换中 42%", PRIMARY)], busy=True) + 26 \
        + row_h(NAME_DONE, [("完成", SUCCESS), ("位置正常", SUCCESS)],
                note_line="x", actions=("share", "close")) + 26 \
        + row_h(NAME_FAIL, [("失败", RED), ("位置待检查", SUB)],
                note_line="x", actions=("close",))

    def render(kind, height):
        img = grad(W, height + 40)
        d = ImageDraw.Draw(img)
        y = 20
        if kind == "old":
            y += row(d, y, NAME_WAIT,
                     [("待转换", SUB), ("JPG", SUB), ("位置待检查", SUB)]) + 26
            y += row(d, y, NAME_BUSY,
                     [("转换中… 42%", PRIMARY), ("JPG", SUB), ("处理中", PRIMARY)],
                     busy=True) + 26
            y += row(d, y, NAME_DONE,
                     [("完成：已以原名移入相机相册", SUCCESS), ("JPG", SUB), ("位置正常", SUCCESS)],
                     note_line="完成：已以原名移入相机相册", note_color=SUCCESS,
                     actions=("share", "close"), state="done") + 26
            y += row(d, y, NAME_FAIL,
                     [("失败", RED), ("JPG", SUB), ("位置待检查", SUB)],
                     note_line="失败：源文件已丢失", note_color=RED,
                     actions=("close",), tint=RED, state="failed")
        else:
            y += row(d, y, NAME_WAIT,
                     [("待转换", SUB), ("位置待检查", SUB)], thumb_dp=56) + 26
            y += row(d, y, NAME_BUSY,
                     [("转换中 42%", PRIMARY)], busy=True, thumb_dp=56) + 26
            y += row(d, y, NAME_DONE,
                     [("完成", SUCCESS), ("位置正常", SUCCESS)],
                     note_line="已以原名移入相机相册", note_color=SUCCESS,
                     actions=("share", "close"), state="done", thumb_dp=56) + 26
            y += row(d, y, NAME_FAIL,
                     [("失败", RED), ("位置待检查", SUB)],
                     note_line="源文件已丢失", note_color=RED,
                     actions=("close",), tint=RED, state="failed", thumb_dp=56)
        return img

    blocks = [
        ("现状 · 三芯片恒显 + 状态双重表达（test5 形态）", render("old", h_old)),
        ("方案 · 去 JPG 芯片，状态单点表达，说明行只在有增量信息时出现", render("new", h_new)),
    ]
    label_h, gap = 118, 44
    H = 160 + sum(label_h + b.height + gap for _, b in blocks)
    canvas = Image.new("RGBA", (W, H), (247, 245, 252, 255))
    d = ImageDraw.Draw(canvas)
    T(d, (54, 42), "M4 · 列表行降噪（例图）", 46, INK, True)
    T(d, (54, 106), "同一队列四态对比；文件名维持行标题（13sp）不动，缩略图 48→56dp", 26, SUB)
    y = 160
    for title, b in blocks:
        T(d, (54, y), title, 32, INK, True)
        canvas.alpha_composite(b, (0, y + 66))
        y += label_h + b.height + gap
    out = OUT / "00-row-compare.png"
    canvas.convert("RGB").save(out, quality=95)
    print(out)


if __name__ == "__main__":
    sheet()
