#!/usr/bin/env python3
"""P1 细节打磨 · 例图：设置页开关行统一（M6）/ 网格卡转换中去重（M7）。

M6 现状=「玻璃效果」组里的手写 Row（无 62dp 下限、无按压反馈、标题与说明贴死）；
    方案=改用标准 SettingsToggleRow，与「转换后处理 / 外观」组的开关行同一套。
M7 现状=网格卡转换中时图片上叠「转换中…」+ 卡片下方状态行再写一遍同文；
    方案=撤掉图片叠字，状态统一由下方一行表达（与列表行 test3 去重同一口径）。

3x 比例（1080px = 360dp）。重新生成：python3 docs/design-previews/p1-polish/render_p1_polish.py
"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

OUT = Path(__file__).resolve().parent
FONT = "/System/Library/Fonts/Hiragino Sans GB.ttc"
INK = (29, 28, 36, 255)
SUB = (110, 106, 122, 255)
FAINT = (150, 146, 165, 255)
PRIMARY = (91, 91, 214, 255)
SUCCESS = (39, 138, 99, 255)
RED = (203, 61, 61, 255)
WHITE = (255, 255, 255, 255)
CARD = (255, 255, 255, 240)
WARN = (196, 106, 20, 255)
GOOD = (24, 128, 86, 255)

S = 3                      # px per dp
CONTENT_W = 1080           # 360dp 内容区
MX = 48                    # 16dp 页边距
CW = CONTENT_W - MX * 2    # 卡宽 984px = 328dp
NOTE_X = CONTENT_W + 40    # 右侧标注区起点
W = NOTE_X + 500


def f(px, bold=False):
    return ImageFont.truetype(FONT, px, index=2 if bold else 0)


def T(d, xy, s, sp, color=INK, bold=False, anchor="la"):
    """sp = sp/dp 尺寸（按 3x 换算成 px）。"""
    d.text(xy, s, font=f(int(sp * S)), fill=color, anchor=anchor)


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


def glass_switch(d, x, y, on):
    """玻璃开关：50x30dp 轨道 + 26dp 滑块。"""
    w, h = 50 * S, 30 * S
    rr(d, (x, y, x + w, y + h), h // 2,
       (91, 91, 214, 255) if on else (217, 215, 227, 255))
    knob = 26 * S
    kx = x + 2 * S + (20 * S if on else 0)
    d.ellipse((kx, y + 2 * S, kx + knob, y + 2 * S + knob), fill=(255, 255, 255, 255))


def toggle_row(d, x, y, title, desc, on, height_dp, gap_dp, width):
    """一条开关行（文字左、开关右）；返回占用高度 px。"""
    title_h, desc_h = 20 * S, 19 * S
    content = title_h + gap_dp * S + desc_h
    top = y + max(0, (height_dp * S - content) // 2)
    T(d, (x, top), title, 15, INK, True)
    T(d, (x, top + title_h + gap_dp * S), desc, 13, SUB)
    glass_switch(d, x + width - 50 * S, y + (height_dp * S - 30 * S) // 2, on)
    return height_dp * S


def measure_note(d, y, h_px, lines, color):
    """右侧高度标注：竖线 + 文字块。"""
    x = NOTE_X
    d.line([(x, y), (x, y + h_px)], fill=color, width=4)
    d.line([(x - 10, y), (x + 10, y)], fill=color, width=4)
    d.line([(x - 10, y + h_px), (x + 10, y + h_px)], fill=color, width=4)
    d.multiline_text((x + 24, y + max(0, h_px // 2 - 14 * len(lines))),
                     "\n".join(lines), font=f(26), fill=color, spacing=10)


def glass_group_card(d, y, row_height, row_gap, row_title, row_desc):
    """「玻璃效果」组卡：标题条 + 画质分段 + 说明 + 争议开关行。返回卡高 px。"""
    head_h = 44 * S
    inner_w = CW - 32 * S
    x0 = MX + 16 * S
    body = 16 * S + 20 * S + 2 * S + 44 * S + 4 * S + 19 * S + 12 * S
    card_h = head_h + body + row_height * S + 16 * S
    rr(d, (MX, y, MX + CW, y + card_h), 28 * S // 2 + 8, CARD)
    T(d, (x0, y + 16 * S), "玻璃效果", 15, INK, True)
    T(d, (MX + CW - 36 * S, y + 18 * S), "▲", 9, SUB)
    by = y + head_h + 16 * S
    T(d, (x0, by), "玻璃画质", 15, INK, True)
    by += 22 * S
    rr(d, (x0, by, x0 + inner_w, by + 44 * S), 22 * S,
       (255, 255, 255, 150), (255, 255, 255, 220), 2)
    seg_w = inner_w // 2
    rr(d, (x0 + 4 * S, by + 4 * S, x0 + seg_w - 4 * S, by + 40 * S), 20 * S,
       (255, 255, 255, 235))
    T(d, (x0 + seg_w // 2, by + 22 * S), "标准", 13, PRIMARY, True, "mm")
    T(d, (x0 + seg_w + seg_w // 2, by + 22 * S), "流畅", 13, SUB, False, "mm")
    by += 48 * S
    T(d, (x0, by), "只降光学成本，不改变「是玻璃」；标准=当前观感。", 13, SUB)
    by += 19 * S + 12 * S
    used = toggle_row(d, x0, by, row_title, row_desc, False, row_height, row_gap, inner_w)
    measure_note(d, by, used, row_height_notes(row_height), WARN if row_height < 48 else GOOD)
    return card_h


def row_height_notes(h):
    if h < 48:
        return [f"行高 {h}dp", "低于 48dp 无障碍下限", "标题与说明 0dp 贴死", "无按压反馈"]
    return [f"行高 {h}dp（与标准行同高）", "标题与说明 2dp", "按压双轴液滴抖动", "整行 toggleable"]


def settings_compare():
    H = 2460
    img = grad(W, H)
    d = ImageDraw.Draw(img, "RGBA")
    T(d, (MX, 40), "M6 · 设置页开关行统一", 15, INK, True)
    d.text((MX, 100), "上=现状（手写 Row）｜中=方案（标准 SettingsToggleRow）｜下=对照组（其它组现有标准行）",
           font=f(26), fill=SUB)

    y = 170
    T(d, (MX, y), "现状", 12, WARN, True)
    y += 46
    y += glass_group_card(d, y, 40, 0, "滚动时降低玻璃成本",
                          "滚动/惯性期间临时降采样，停手即恢复") + 56

    T(d, (MX, y), "方案", 12, GOOD, True)
    y += 46
    y += glass_group_card(d, y, 62, 2, "滚动时降低玻璃成本",
                          "滚动/惯性期间临时降采样，停手即恢复") + 56

    T(d, (MX, y), "对照组 · 现有标准开关行（转换后处理组）", 12, SUB, True)
    y += 46
    head_h = 44 * S
    card_h = head_h + 16 * S + 62 * S + 62 * S + 16 * S
    rr(d, (MX, y, MX + CW, y + card_h), 28 * S // 2 + 8, CARD)
    T(d, (MX + 16 * S, y + 16 * S), "转换后处理", 15, INK, True)
    T(d, (MX + CW - 36 * S, y + 18 * S), "▲", 9, SUB)
    ry = y + head_h + 16 * S
    inner_w = CW - 32 * S
    toggle_row(d, MX + 16 * S, ry, "移到相机相册", "保存到 DCIM/Camera", True, 62, 2, inner_w)
    ry += 62 * S
    d.line([(MX + 16 * S, ry), (MX + CW - 16 * S, ry)], fill=(110, 106, 122, 40), width=2)
    toggle_row(d, MX + 16 * S, ry, "删除原图", "转换成功后处理原文件", False, 62, 2, inner_w)
    measure_note(d, y + head_h + 16 * S, 62 * S, ["行高 62dp", "与方案完全同构"], SUB)

    img.save(OUT / "00-settings-toggle-compare.png")


def ellipsize(s, px, avail):
    """中间省略：相机长文件名保住尾部时间戳（与线上 maxLines=1 + Ellipsis 同观感）。"""
    if f(px).getlength(s) <= avail:
        return s
    return f"{s[:10]}…{s[-8:]}"


def grid_card(d, x, y, size, name, state, status_text, overlay_text):
    """一张网格卡：state ∈ idle/busy/done/failed。返回卡片高度 px。"""
    r = 16 * S // 2 + 6
    name_h, status_h = 26 * S, 22 * S
    card_h = size + name_h + status_h + 6 * S
    rr(d, (x, y, x + size, y + card_h), r, (255, 255, 255, 230))
    rr(d, (x, y, x + size, y + size), r, (226, 224, 238, 255))
    cx, cy = x + size // 2, y + size // 2
    d.rounded_rectangle((cx - 40, cy - 30, cx + 40, cy + 30), 12, (255, 255, 255, 255))
    d.ellipse((cx - 24, cy - 20, cx - 8, cy - 4), outline=FAINT, width=4)
    d.line([(cx - 30, cy + 20), (cx - 8, cy - 2), (cx + 10, cy + 12), (cx + 30, cy - 8)],
           fill=FAINT, width=4, joint="curve")
    if state == "busy":
        d.rounded_rectangle((x, y, x + size, y + size), r, (0, 0, 0, 92))
        arc = 64 * S
        d.arc((cx - arc // 2, cy - arc // 2, cx + arc // 2, cy + arc // 2),
              start=-90, end=20, fill=PRIMARY, width=3 * S)
        if overlay_text:
            T(d, (cx, y + size - 18 * S), overlay_text, 12, WHITE, True, "mm")
    elif state in ("done", "failed"):
        bx, by = x + size - 28 * S, y + size - 28 * S
        d.ellipse((bx, by, bx + 22 * S, by + 22 * S),
                  fill=SUCCESS if state == "done" else RED)
        if state == "done":
            d.line([(bx + 6 * S, by + 11 * S), (bx + 10 * S, by + 15 * S), (bx + 16 * S, by + 7 * S)],
                   fill=WHITE, width=2 * S, joint="curve")
        else:
            T(d, (bx + 11 * S, by + 11 * S), "!", 13, WHITE, True, "mm")
    T(d, (x + 8 * S, y + size + 6 * S), ellipsize(name, 13 * S, size - 16 * S), 13, SUB)
    color = {"idle": SUB, "busy": PRIMARY, "done": SUCCESS, "failed": RED}[state]
    T(d, (x + 8 * S, y + size + name_h + 6 * S), status_text, 13, color)
    return card_h


def grid_compare():
    """M7：网格卡转换中状态去重，现状 vs 方案。真实网格：3 列、列宽 ~99dp。"""
    H = 1010
    img = grad(W, H)
    d = ImageDraw.Draw(img, "RGBA")
    T(d, (MX, 40), "M7 · 网格卡「转换中」文案去重", 15, INK, True)
    d.text((MX, 100), "上=现状（同一句话出现两次）｜下=方案（状态统一由下方一行表达）",
           font=f(26), fill=SUB)

    col = (CW - 16 * S - 2 * 8 * S) // 3      # 3 列，列间距 8dp
    cards = [
        ("IMG_20260831_134432.jpg", "idle", "待转换", None),
        ("IMG_20260831_140512.jpg", "busy", "转换中…", "转换中…"),
        ("IMG_20260831_151803.jpg", "done", "完成", None),
    ]
    y = 170
    for tag, color, keep_overlay in (("现状", WARN, True), ("方案", GOOD, False)):
        T(d, (MX, y), tag, 12, color, True)
        y += 46
        cy = y
        for i, (name, state, status, ov) in enumerate(cards):
            shown = ov if (keep_overlay and state == "busy") else None
            grid_card(d, MX + 8 * S + i * (col + 8 * S), cy, col, name, state, status, shown)
        y = cy + col + 26 * S + 22 * S + 6 * S + 30
        note = (["图片叠字「转换中…」＋ 下方状态行「转换中…」＝ 同一句出现两次"]
                if keep_overlay else
                ["图片上只留旋转弧，下方状态行「转换中…」＝ 与待转换/完成同一位置，信息不丢"])
        d.text((MX, y), note[0], font=f(26), fill=color)
        y += 56

    img.save(OUT / "01-grid-busy-compare.png")


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    settings_compare()
    grid_compare()
    print("已生成：")
    for p in sorted(OUT.glob("*.png")):
        print(" -", p.name)
