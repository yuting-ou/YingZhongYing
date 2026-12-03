#!/usr/bin/env python3
"""测量 Material 图标字形的**视觉重心**相对几何中心的偏移。

用法：
    1) ./gradlew :app:testDebugUnitTest --tests "*IconOpticalDiagnosticTest"
    2) python3 tools/measure_icon_optical.py app/build/ui-shots/icon-optical-measure.png

格宽与图标名单由 Kotlin 侧输出到 icon-optical-meta.txt，本脚本不硬编码。

为什么需要它：Material 图标的**字形边界框 ≠ 视觉重心**（三角偏左、勾偏左下、
箭头偏左……）。几何居中会让这些图标看着「歪」，要按字形给一点点光学偏移。
偏移量不能靠推理定，也不能靠整页截图目视（1~2dp 的差异看不出来），
所以：**离屏渲染出纯图标条 → 这里按像素求重心 → 得到需要的偏移比例**。

输出的 need = −质心偏移（正值表示需要向右/向上移动）。
注意：纯质心对三角类字形会**过冲**（PlayArrow 的理论修正量高达 16.7%），
人眼判断的是「注意力重心」而不是面积重心，取质心修正的 5~7 成、上限 8%
（代码里按 0.5 给出「按质心取用」一列；PlayArrow 最终取 1.2%，
是实测 1.6% 经探针目视复核后略收的结果）。
"""

import sys
import os

try:
    from PIL import Image
except ImportError:
    print("需要 Pillow：pip install pillow", file=sys.stderr)
    sys.exit(1)

def load_meta(path):
    """读 Kotlin 侧输出的边车文件（格宽 + 图标名单）。

    名单不在这边硬编码：两边各写一份的话，加/删图标后会**静默对不上号**——
    测出来的偏移会安到别的字形上，而且不报错。
    """
    meta_path = os.path.join(os.path.dirname(path), "icon-optical-meta.txt")
    if not os.path.exists(meta_path):
        raise SystemExit(
            f"找不到 {meta_path}（Kotlin 侧 IconOpticalDiagnosticTest 输出的名单）；\n"
            f"请先跑：./gradlew :app:testDebugUnitTest --tests \"*IconOpticalDiagnosticTest\""
        )
    cell = None
    names = []
    with open(meta_path, encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line:
                continue
            if line.startswith("cell="):
                cell = int(line.split("=", 1)[1])
            else:
                names.append(line)
    if cell is None or not names:
        raise SystemExit(f"{meta_path} 内容不完整（缺 cell= 或图标名）")
    return cell, names


def centroid(cell):
    """返回该格内墨迹的 alpha 加权重心 (x, y)；没有墨迹返回 None。"""
    px = cell.load()
    w, h = cell.size
    total = 0.0
    sx = 0.0
    sy = 0.0
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a < 16:
                continue
            # 只看深色墨迹（图标是黑色）；抗锯齿边缘按 alpha 加权
            if (r + g + b) / 3 > 140:
                continue
            weight = a / 255.0
            total += weight
            sx += weight * x
            sy += weight * y
    if total <= 0:
        return None
    return sx / total, sy / total


def bbox(cell):
    """返回墨迹的**包围盒**中心 (x, y)；没有墨迹返回 None。

    包围盒中心回答的是另一个问题：字形在 24dp 视口里是不是居中画的。
    Compose 居中的是「图标控件」（视口），不是字形——所以视口居中 ≠ 字形居中，
    这正是图标看着歪的根因。质心则回答「墨迹的视觉重量落在哪」。
    """
    px = cell.load()
    w, h = cell.size
    min_x, min_y, max_x, max_y = w, h, -1, -1
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a < 16:
                continue
            if (r + g + b) / 3 > 140:
                continue
            if x < min_x:
                min_x = x
            if x > max_x:
                max_x = x
            if y < min_y:
                min_y = y
            if y > max_y:
                max_y = y
    if max_x < 0:
        return None
    return (min_x + max_x) / 2.0, (min_y + max_y) / 2.0


def main():
    path = sys.argv[1] if len(sys.argv) > 1 else \
        "app/build/ui-shots/icon-optical-measure.png"
    if not os.path.exists(path):
        print(f"找不到 {path}；先跑 IconOpticalDiagnosticTest", file=sys.stderr)
        sys.exit(1)
    img = Image.open(path).convert("RGBA")
    cell_px, names = load_meta(path)
    print(f"源图 {path}  {img.size[0]}×{img.size[1]}")
    print()
    print("质心＝墨迹视觉重量的落点；包围盒＝字形在视口里的几何中心。")
    print("Compose 居中的是**图标控件（视口）**，所以「视口居中」不等于「字形居中」。")
    print()
    print(f"{'图标':<12}{'质心dx':>9}{'质心dy':>9}{'盒心dx':>9}{'盒心dy':>9}"
          f"{'按质心取用':>18}{'按盒心取用':>18}")
    for i, name in enumerate(names):
        left = i * cell_px
        if left + cell_px > img.size[0]:
            print(f"{name:<12}（图里没有这一格）")
            continue
        cell = img.crop((left, 0, left + cell_px, min(cell_px, img.size[1])))
        c = centroid(cell)
        b = bbox(cell)
        if c is None:
            print(f"{name:<12}（该格没有墨迹）")
            continue
        cdx = (c[0] - cell_px / 2) / cell_px
        cdy = (c[1] - cell_px / 2) / cell_px
        bdx = (b[0] - cell_px / 2) / cell_px
        bdy = (b[1] - cell_px / 2) / cell_px
        # 质心取 5 成、盒心取 7 成，都封顶 8%（实际取用值见 opticalShift）
        ux = max(-0.08, min(0.08, -cdx * 0.5))
        uy = max(-0.08, min(0.08, -cdy * 0.5))
        vx = max(-0.08, min(0.08, -bdx * 0.7))
        vy = max(-0.08, min(0.08, -bdy * 0.7))
        print(f"{name:<12}{cdx:>+9.4f}{cdy:>+9.4f}{bdx:>+9.4f}{bdy:>+9.4f}"
              f"{ux:>+10.4f},{uy:<+7.4f}{vx:>+10.4f},{vy:<+7.4f}")


if __name__ == "__main__":
    main()
