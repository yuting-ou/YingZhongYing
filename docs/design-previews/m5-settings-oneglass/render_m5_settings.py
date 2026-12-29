#!/usr/bin/env python3
"""M5 设置页一段一块玻璃 · 例图：现状（标题条卡+双列磁贴）/ 方案A 一段一卡标准行 / 方案B 标题条与内容分卡行式。
3x 比例（1080px = 360dp）。守 bake-off D 边界：行高 ≥56dp、整组仍是一张玻璃卡。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

OUT = Path(__file__).resolve().parent
FONT = "/System/Library/Fonts/Hiragino Sans GB.ttc"
INK = (29, 28, 36, 255)
SUB = (110, 106, 122, 255)
PRIMARY = (91, 91, 214, 255)
RED = (203, 61, 61, 255)
WHITE = (255, 255, 255, 255)
CARD = (255, 255, 255, 238)
LINE = (110, 106, 122, 42)

W, MX = 1080, 48
CW = W - MX * 2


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


def switch(d, cx, cy, on=True):
    w, h = 150, 90
    track = PRIMARY if on else (178, 176, 190, 255)
    rr(d, (cx - w // 2, cy - h // 2, cx + w // 2, cy + h // 2), h // 2, track)
    kx = cx + w // 2 - h // 2 if on else cx - w // 2 + h // 2
    d.ellipse((kx - 36, cy - 36, kx + 36, cy + 36), fill=WHITE)


def glyph_tile(d, x, y, name, accent=PRIMARY):
    rr(d, (x, y, x + 102, y + 102), 30, (accent[0], accent[1], accent[2], 34))
    cx, cy = x + 51, y + 51
    if name == "arrow":
        d.line([(cx - 24, cy), (cx + 20, cy)], fill=accent, width=7)
        d.polygon([(cx + 14, cy - 14), (cx + 30, cy), (cx + 14, cy + 14)], fill=accent)
    elif name == "trash":
        d.rectangle((cx - 16, cy - 8, cx + 16, cy + 22), fill=accent)
        d.rectangle((cx - 21, cy - 15, cx + 21, cy - 10), fill=accent)
        d.rectangle((cx - 7, cy - 22, cx + 7, cy - 17), fill=accent)
    elif name == "star":
        pts = []
        import math
        for i in range(10):
            ang = -math.pi / 2 + i * math.pi / 5
            r_ = 26 if i % 2 == 0 else 12
            pts.append((cx + r_ * math.cos(ang), cy + r_ * math.sin(ang)))
        d.polygon(pts, fill=accent)
    elif name == "play":
        d.polygon([(cx - 10, cy - 20), (cx + 22, cy), (cx - 10, cy + 20)], fill=accent)


def chevron(d, cx, cy, up=False, color=SUB):
    a, b = -1, 1
    if up:
        a, b = 1, -1
    d.line([(cx - 18, cy + a * 12), (cx, cy + b * 0), (cx + 18, cy + a * 12)],
           fill=color, width=7, joint="curve")


def status_card_old(d, y):
    rr(d, (MX, y, MX + CW, y + 216), 60, CARD, (110, 106, 122, 30), 2)
    T(d, (MX + 48, y + 40), "已添加 0 张照片", 51, INK, True)
    x = MX + 48
    T(d, (x, y + 130), "输出 DCIM/Camera · ", 39, SUB)
    x += tw("输出 DCIM/Camera · ", 39)
    T(d, (x, y + 130), "删除原图", 39, RED)
    return 216


def status_caption(d, y):
    T(d, (MX + 12, y + 16), "已添加 0 张 · 输出 DCIM/Camera · 保留原图", 36, SUB)
    return 76


def header_bar(d, y, title, dash=True, up=True, merged_top=False):
    h = 144
    x0, x1 = MX, MX + CW
    rr(d, (x0, y, x1, y + h), (60 if not merged_top else 60), CARD, (110, 106, 122, 30), 2)
    x = x0 + 72
    if dash:
        d.rounded_rectangle((x, y + h // 2 - 5, x + 36, y + h // 2 + 4), 5, PRIMARY)
        x += 36 + 24
    T(d, (x, y + h // 2), title, 45, INK, True, "lm")
    chevron(d, x1 - 66, y + h // 2, up)
    return h


def tile_pair_old(d, y, items):
    tw_, gap = (CW - 24) // 2, 24
    h = 330
    for i in range(2):
        x = MX + i * (tw_ + gap)
        rr(d, (x, y, x + tw_, y + h), 60, CARD, (110, 106, 122, 30), 2)
        name, desc, icon, on = items[i]
        glyph_tile(d, x + 48, y + 48, icon)
        switch(d, x + tw_ - 48 - 75, y + 48 + 45, on)
        T(d, (x + 48, y + 180), name, 45, INK, True)
        T(d, (x + 48, y + 244), desc, 36, SUB)
    return h


def switch_row(d, y, name, desc, on=True, divider_above=False, x0=MX, x1=None, radius_bottom=60, radius_top=0):
    x1 = x1 or MX + CW
    h = 186
    rr(d, (x0, y, x1, y + h), 0, CARD)
    if divider_above:
        d.line([(x0 + 72, y), (x1 - 48, y)], fill=LINE, width=2)
    T(d, (x0 + 72, y + 38), name, 45, INK, True)
    T(d, (x0 + 72, y + 104), desc, 36, SUB)
    switch(d, x1 - 72 - 75, y + h // 2, on)
    return h


def group_card_a(d, y, title, rows):
    """方案A：标题条 + 内容行同一张玻璃卡。rows: (name, desc, on)[]"""
    head_h = 144
    body_h = 186 * len(rows)
    total = head_h + body_h
    rr(d, (MX, y, MX + CW, y + total), 60, CARD, (110, 106, 122, 30), 2)
    x = MX + 72
    T(d, (x, y + head_h // 2), title, 45, INK, True, "lm")
    chevron(d, MX + CW - 66, y + head_h // 2, up=True)
    ry = y + head_h
    for i, (name, desc, on) in enumerate(rows):
        switch_row(d, ry, name, desc, on, divider_above=True, radius_top=0)
        ry += 186
    return total


def group_split_b(d, y, title, rows):
    """方案B：标题条卡与内容卡分开（行式内容）。"""
    h1 = header_bar(d, y, title, dash=False, up=True)
    y2 = y + h1 + 24
    body_h = 186 * len(rows)
    rr(d, (MX, y2, MX + CW, y2 + body_h), 60, CARD, (110, 106, 122, 30), 2)
    ry = y2
    for i, (name, desc, on) in enumerate(rows):
        switch_row(d, ry, name, desc, on, divider_above=(i > 0))
        ry += 186
    return h1 + 24 + body_h


def panel_old():
    img = grad(W, 1560)
    d = ImageDraw.Draw(img)
    y = 36
    y += status_card_old(d, y) + 36
    y += header_bar(d, y, "转换后处理", dash=True, up=True) + 30
    y += tile_pair_old(d, y, [("移到相册相册", "保存到 DCIM/Camera", "arrow", True),
                              ("删除原图", "转换成功后处理原文件", "trash", True)]) + 42
    y += header_bar(d, y, "外观", dash=True, up=True) + 30
    y += tile_pair_old(d, y, [("跟随系统取色", "莫奈取色，关闭回品牌蓝", "star", True),
                              ("减少动效", "减少高光与弹窗动画", "play", False)]) + 42
    y += header_bar(d, y, "玻璃效果", dash=True, up=False)
    T(d, (W - 54, y + 90), "↓ 继续滚动还有 4 个分组", 33, SUB, anchor="ra")
    return img


def panel_a():
    img = grad(W, 1330)
    d = ImageDraw.Draw(img)
    y = 36
    y += status_caption(d, y) + 20
    y += group_card_a(d, y, "转换后处理",
                      [("移到相册相册", "保存到 DCIM/Camera", True),
                       ("删除原图", "转换成功后处理原文件", True)]) + 36
    y += group_card_a(d, y, "外观",
                      [("跟随系统取色", "莫奈取色，关闭回品牌蓝", True),
                       ("减少动效", "减少高光与弹窗动画", False)]) + 36
    y += group_card_a(d, y, "玻璃效果",
                      [("液态玻璃", "按压、透镜与扫光效果", False)])
    return img


def panel_b():
    img = grad(W, 1450)
    d = ImageDraw.Draw(img)
    y = 36
    y += status_caption(d, y) + 20
    y += group_split_b(d, y, "转换后处理",
                       [("移到相册相册", "保存到 DCIM/Camera", True),
                        ("删除原图", "转换成功后处理原文件", True)]) + 36
    y += group_split_b(d, y, "外观",
                       [("跟随系统取色", "莫奈取色，关闭回品牌蓝", True),
                        ("减少动效", "减少高光与弹窗动画", False)])
    return img


def sheet():
    blocks = [
        ("现状 · 顶部状态卡 + 标题条卡 + 双列磁贴", "图标/开关在上、文字在下，一个布尔值占 110dp 高",
         panel_old()),
        ("方案A · 一段一块玻璃：标题条 + 标准开关行同卡", "去短横线；状态卡压成一行 caption；磁贴改「文字左、开关右」",
         panel_a()),
        ("方案B · 保留标题条与内容分卡，内容改标准行", "过渡选项：折叠形态与现状一致，只换行式",
         panel_b()),
    ]
    label_h, gap = 150, 44
    H = 170 + sum(label_h + b.height + gap for _, _, b in blocks)
    canvas = Image.new("RGBA", (W, H), (247, 245, 252, 255))
    d = ImageDraw.Draw(canvas)
    T(d, (54, 42), "M5 · 设置页一段一块玻璃（例图）", 46, INK, True)
    T(d, (54, 106), "行高 62dp ≥48dp 红线；手风琴折叠、220/160ms、默认策略全部不动", 26, SUB)
    y = 170
    for title, note, b in blocks:
        T(d, (54, y), title, 32, INK, True)
        T(d, (54, y + 48), note, 26, SUB)
        canvas.alpha_composite(b, (0, y + 84))
        y += label_h + b.height + gap
    out = OUT / "00-settings-compare.png"
    canvas.convert("RGB").save(out, quality=95)
    print(out)


if __name__ == "__main__":
    sheet()
