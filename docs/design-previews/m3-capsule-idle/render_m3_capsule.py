#!/usr/bin/env python3
"""M3 胶囊空闲态文案 + 列表头去重 · 例图：现状 / 乙A 全量 / 乙A2 精简 / 乙B 目录为主 / A@320 挤压。
3x 比例（1080px = 360dp，320 档 = 960px）。重点验证单行浮岛塞不塞得下。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

OUT = Path(__file__).resolve().parent
FONT = "/System/Library/Fonts/Hiragino Sans GB.ttc"
INK = (29, 28, 36, 255)
SUB = (110, 106, 122, 255)
PRIMARY = (91, 91, 214, 255)
WHITE = (255, 255, 255, 255)
CARD = (255, 255, 255, 238)


def f(size, bold=False):
    return ImageFont.truetype(FONT, size, index=2 if bold else 0)


def T(d, xy, s, size, color=INK, bold=False, anchor="la"):
    d.text(xy, s, font=f(size, bold), fill=color, anchor=anchor)


def tw(s, size, bold=False):
    return f(size, bold).getlength(s)


def rr(d, box, r, fill, outline=None, w=1):
    d.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=w)


def ellipsize(s, size, bold, max_w):
    if tw(s, size, bold) <= max_w:
        return s
    out = s
    while out and tw(out + "…", size, bold) > max_w:
        out = out[:-1]
    return out + "…"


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


def list_header(d, y, W):
    T(d, (48, y), "已选 5 张", 60, INK, True)
    T(d, (W - 48, y + 14), "清空", 42, PRIMARY, anchor="ra")
    T(d, (W - 48 - tw("清空", 42, False) - 60, y + 14), "网格", 42, SUB, anchor="ra")


def capsule(d, x, y, w, headline, sub=None, ring="track", dot=False):
    """空闲态胶囊：ring=track 只画轨道 / none 不画；dot=True 画小圆点。"""
    h, r = 144, 72
    rr(d, (x, y, x + w, y + h), r, CARD, (110, 106, 122, 30), 2)
    cx = x + 36
    if ring == "track":
        d.arc((cx, y + 30, cx + 84, y + 114), 0, 360, fill=(110, 106, 122, 60), width=10)
        cx += 84 + 30
    elif dot:
        d.ellipse((cx + 30, y + 62, cx + 54, y + 86), fill=PRIMARY)
        cx += 84 + 30
    chev = 66
    avail = x + w - 30 - chev - cx
    if sub:
        head_w = tw(headline, 45, True)
        T(d, (cx, y + h // 2), headline, 45, INK, True, "lm")
        rest = avail - head_w - 30
        if rest > 0:
            T(d, (cx + head_w + 30, y + h // 2), ellipsize(sub, 36, False, rest), 36, SUB, anchor="lm")
    else:
        T(d, (cx, y + h // 2), ellipsize(headline, 45, True, avail), 45, INK, True, "lm")
    ex = x + w - 30
    d.line([(ex - 40, y + h // 2 - 16), (ex - 18, y + h // 2), (ex - 40, y + h // 2 + 16)],
           fill=PRIMARY, width=7, joint="curve")


def dock(d, x, y, w):
    h = 234
    rr(d, (x, y, x + w, y + h), 117, (255, 255, 255, 242), (110, 106, 122, 30), 2)
    bw, bh = 420, 156
    bx = x + w // 2 - bw // 2
    rr(d, (bx, y + (h - bh) // 2, bx + bw, y + (h - bh) // 2 + bh), 78, PRIMARY)
    T(d, (bx + bw // 2, y + h // 2), "开始转换（5）", 51, WHITE, True, "mm")
    lx = x + 150
    d.rounded_rectangle((lx - 36, y + 48, lx + 36, y + 120), 20, (110, 106, 122, 34))
    T(d, (lx, y + 168), "选择", 36, SUB, anchor="ma")
    rx = x + w - 150
    d.ellipse((rx - 30, y + 54, rx + 30, y + 114), outline=INK, width=6)
    d.ellipse((rx - 8, y + 76, rx + 8, y + 92), fill=INK)
    T(d, (rx, y + 168), "设置", 36, SUB, anchor="ma")


def panel(W, cap_head, cap_sub=None, ring="track", dot=False):
    PW = W
    img = grad(PW, 780)
    d = ImageDraw.Draw(img)
    list_header(d, 40, PW)
    capsule(d, 48, 190, PW - 96, cap_head, cap_sub, ring, dot)
    dock(d, 48, 430, PW - 96)
    return img


def sheet():
    panels = [
        ("现状 · 空闲胶囊只显「已选 5 张」",
         "与列表头同词重复；输出目录只在状态行/设置里出现",
         panel(1080, "已选 5 张")),
        ("乙A · 全量：已选 5 张 + → DCIM/Camera · 保留原图", None,
         panel(1080, "已选 5 张", "→ DCIM/Camera · 保留原图")),
        ("乙A2 · 精简：圆点代替进度环，副信息只留目录", None,
         panel(1080, "已选 5 张", "→ DCIM/Camera", ring="none", dot=True)),
        ("乙B · 目录为主：数量完全交给列表头", None,
         panel(1080, "→ DCIM/Camera · 保留原图", ring="none")),
        ("乙A @320dp 挤压测试（960px 宽）",
         "放不下就诚实截断——这是 A 案的硬伤",
         panel(960, "已选 5 张", "→ DCIM/Camera · 保留原图")),
    ]
    label_h, gap = 150, 40
    H = 170 + sum(label_h + p.height + gap for _, _, p in panels)
    canvas = Image.new("RGBA", (1080, H), (247, 245, 252, 255))
    d = ImageDraw.Draw(canvas)
    T(d, (54, 42), "M3 · 胶囊空闲态 + 列表头去重（例图）", 46, INK, True)
    T(d, (54, 106), "空闲场景；所有胶囊同高，只验证单行浮岛里塞什么", 26, SUB)
    y = 170
    for title, note, p in panels:
        T(d, (54, y), title, 32, INK, True)
        if note:
            T(d, (54, y + 48), note, 26, (203, 61, 61))
        canvas.alpha_composite(p, (0, y + 84))
        y += label_h + p.height + gap
    out = OUT / "00-capsule-idle-compare.png"
    canvas.convert("RGB").save(out, quality=95)
    print(out)


if __name__ == "__main__":
    sheet()
