#!/usr/bin/env python3
"""M2 主页消息面合一 · 例图：现状 / 甲②单事件 / 乙P2合一 / 透镜钉住变体。
3x 比例（1080px = 360dp），同一场景只比消息区结构；透镜提示位置是本图关键差异。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

OUT = Path(__file__).resolve().parent
FONT = "/System/Library/Fonts/Hiragino Sans GB.ttc"
INK = (29, 28, 36, 255)
SUB = (110, 106, 122, 255)
PRIMARY = (91, 91, 214, 255)
WARNING = (165, 106, 27, 255)
TERTIARY = (122, 84, 197, 255)
WHITE = (255, 255, 255, 255)
CARD = (255, 255, 255, 238)
LINE = (110, 106, 122, 42)

PANEL_W, CARD_R, ROW_H = 1080, 84, 162
MX = 48  # 16dp 页边距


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


def glyph(d, name, cx, cy, c):
    if name == "pin":
        d.ellipse((cx - 16, cy - 28, cx + 16, cy + 4), fill=c)
        d.polygon([(cx - 11, cy), (cx + 11, cy), (cx, cy + 26)], fill=c)
        d.ellipse((cx - 6, cy - 18, cx + 6, cy - 6), fill=WHITE)
    elif name == "info":
        d.ellipse((cx - 20, cy - 20, cx + 20, cy + 20), outline=c, width=6)
        d.ellipse((cx - 4, cy - 13, cx + 4, cy - 5), fill=c)
        d.rectangle((cx - 4, cy - 1, cx + 4, cy + 13), fill=c)
    elif name == "refresh":
        d.arc((cx - 17, cy - 17, cx + 17, cy + 17), 300, 225, fill=c, width=6)
        d.polygon([(cx + 10, cy - 20), (cx + 24, cy - 10), (cx + 6, cy - 4)], fill=c)


def wrap(s, size, max_w):
    """按宽度断行；拉丁词不拆断。"""
    lines, cur = [], ""
    for word in s.split(" "):
        cand = (cur + " " + word).strip() if cur else word
        if cur and f(size).getlength(cand) > max_w:
            lines.append(cur)
            cur = word
        else:
            cur = cand
    # 单词超宽或 CJK 长串兜底：逐字断
    final = []
    for ln in (lines + [cur] if cur else lines):
        if f(size).getlength(ln) <= max_w:
            final.append(ln)
            continue
        run = ""
        for ch in ln:
            if run and f(size).getlength(run + ch) > max_w:
                final.append(run)
                run = ch
            else:
                run += ch
        if run:
            final.append(run)
    return final


def notice_row_h(txt, act):
    tx = MX + 174
    ax = tw(act, 39, True) + 36 if act else 0
    lines = wrap(txt, 39, PANEL_W - MX - 24 - ax - tx)
    return max(ROW_H, len(lines) * 54 + 108)


def draw_notice_row(d, y, icon, accent, txt, act=None, acolor=PRIMARY):
    ty = y + 30
    rr(d, (MX + 36, ty, MX + 138, ty + 102), 30, (accent[0], accent[1], accent[2], 34))
    glyph(d, icon, MX + 87, ty + 51, accent)
    tx = MX + 174
    ax = tw(act, 39, True) + 36 if act else 0
    lines = wrap(txt, 39, PANEL_W - MX - 24 - ax - tx)
    row_h = max(ROW_H, len(lines) * 54 + 108)
    ly = y + (row_h - len(lines) * 54) // 2
    for i, ln in enumerate(lines):
        T(d, (tx, ly + i * 54), ln, 39, INK)
    if act:
        T(d, (PANEL_W - MX - 24, y + row_h // 2), act, 39, acolor, True, "rm")
    return row_h


def divider(d, y):
    d.line([(MX + 174, y), (PANEL_W - MX, y)], fill=LINE, width=2)


def status_block_h(txt, inside_card):
    if inside_card:
        lines = wrap(txt, 39, PANEL_W - MX * 2 - 200)
        return max(140, len(lines) * 54 + 56)
    lines = wrap(txt, 39, PANEL_W - MX * 2 - 210)
    return max(96, len(lines) * 54 + 24)


def draw_status_block(d, y, txt, inside_card=False, muted=False):
    if inside_card:
        lines = wrap(txt, 39, PANEL_W - MX * 2 - 200)
        rh = max(140, len(lines) * 54 + 56)
        for i, ln in enumerate(lines):
            T(d, (MX + 36, y + 28 + i * 54), ln, 39, SUB)
        cy = y + rh // 2
        d.line([(PANEL_W - MX - 78, cy - 13), (PANEL_W - MX - 56, cy),
                (PANEL_W - MX - 78, cy + 13)], fill=SUB, width=6, joint="curve")
        return rh
    lines = wrap(txt, 39, PANEL_W - MX * 2 - 210)
    rh = max(96, len(lines) * 54 + 24)
    for i, ln in enumerate(lines):
        T(d, (MX + 48, y + 6 + i * 54), ln, 39, SUB)
    lcol = SUB if muted else PRIMARY
    cxr = PANEL_W - MX - 56
    d.line([(cxr, y + rh // 2 - 13), (cxr + 22, y + rh // 2), (cxr, y + rh // 2 + 13)],
           fill=lcol, width=6, joint="curve")
    if not muted:
        T(d, (cxr - 16, y + rh // 2), "详情", 36, lcol, anchor="rm")
    return rh


def panel(items, hidden=None, status=None, muted=False, card_status=None):
    """items: (icon, accent, text, act, acolor)；hidden: 沉入「还有 N 项」的条数；
    status: 卡外独立状态行；card_status: 卡内末行状态。"""
    card_total = 0
    for i, (icon, accent, txt, act, acolor) in enumerate(items):
        card_total += notice_row_h(txt, act)
    if hidden:
        card_total += 2 + notice_row_h("还有 N 项提醒", "详情")
    cs_h = 0
    if card_status:
        cs_h = status_block_h(card_status, True)
        card_total += 2 + cs_h
    st_h = 0
    if status:
        st_h = status_block_h(status, False)
    GAP, MARK = 24, 84
    img_h = int(24 + card_total + (GAP + st_h if status else 0) + MARK + 40)
    img = grad(PANEL_W, img_h)
    d = ImageDraw.Draw(img)
    rr(d, (MX, 24, PANEL_W - MX, 24 + card_total), CARD_R, CARD, (110, 106, 122, 30), 2)
    y = 24
    for i, (icon, accent, txt, act, acolor) in enumerate(items):
        if i:
            divider(d, y)
        y += draw_notice_row(d, y, icon, accent, txt, act, acolor)
    if hidden:
        divider(d, y)
        y += 2 + draw_notice_row(d, y + 2, "info", SUB, f"还有 {hidden} 项提醒", "详情", PRIMARY)
    if card_status:
        divider(d, y)
        y += 2 + draw_status_block(d, y + 2, card_status, inside_card=True)
    if status:
        y += GAP
        y += draw_status_block(d, y, status, muted=muted)
    y += 48
    for xk in range(MX, PANEL_W - MX, 36):
        d.line([(xk, y), (xk + 18, y)], fill=(110, 106, 122, 90), width=3)
    T(d, (MX, y + 16), "↓ 首张照片起点", 33, SUB)
    return img


def sheet():
    STATUS = "转换完成：成功 2 个，失败 0 个（输出目录：DCIM/Camera）"
    loc = ("pin", WARNING, "未授予「位置」权限，转换会丢失 GPS 地点信息", "去授权", PRIMARY)
    lens = ("info", PRIMARY, "按住底栏试试液态透镜——拖动它选择操作", "明白", PRIMARY)
    regps = ("refresh", TERTIARY, "3 张照片缺位置信息", "重新转换", TERTIARY)

    panels = [
        ("现状 · test3 折叠架构（可见 2 条 + 还有 N 项）+ 独立状态行",
         "透镜提示可见；「查看」与「详情 ›」两个入口指向同一个详情弹窗",
         panel([loc, lens], hidden=2, status=STATUS)),
        ("乙案 · 业务提醒优先，透镜提示排最后，状态行并入卡底",
         "透镜提示沉入「还有 2 项」；动作词统一为「详情」",
         panel([loc, regps], hidden=2, card_status=STATUS)),
        ("甲案 · 只留一条（take 1）+ 状态行降为中性",
         "透镜提示被权限提醒永久挤掉，直到授权才轮得到它",
         panel([loc], status=STATUS, muted=True)),
        ("变体 · 透镜提示钉住（未看时必占一位）+ 状态行并入卡底",
         "业务提醒与引导各占一行，其余沉入「还有 2 项」——可见性与优先级兼得",
         panel([loc, lens], hidden=2, card_status=STATUS)),
    ]

    head, gap = 108, 44
    H = 170 + sum(head + p.height + gap for _, _, p in panels)
    canvas = Image.new("RGBA", (PANEL_W, H), (247, 245, 252, 255))
    d = ImageDraw.Draw(canvas)
    T(d, (54, 42), "M2 · 主页消息面合一（例图）", 46, INK, True)
    T(d, (54, 106), "同一场景同一数据；虚线 = 首张照片起点，比较各自位置高低", 26, SUB)
    y = 170
    for title, note, p in panels:
        T(d, (54, y), title, 32, INK, True)
        T(d, (54, y + 48), note, 26, SUB)
        canvas.alpha_composite(p, (0, y + 84))
        y += head + p.height + gap
    out = OUT / "00-message-compare.png"
    canvas.convert("RGB").save(out, quality=95)
    print(out)


if __name__ == "__main__":
    sheet()
