#!/usr/bin/env python3
"""生成「破损 vivo 实况」夹具（议题 #2 修复页的真机/模拟器验证素材）。

破损形态 = vivo 相机目录里的「糊 JPG + 同名 MP4」，JPG **无** cameralbum! footer、
XMP 无 MotionPhoto 标记；两档：
  F  可修（MP4 带 moov）
  T  不可修（MP4 只有 ftyp+mdat，moov 缺失 = 拍摄中断截断）

与 tools/make_location_fixtures.py 共用同一套 footer/EXIF 构造，避免两份口径。
用法：
    python3 tools/make_broken_fixtures.py --out build/broken-fixtures
"""

import argparse
import importlib.util
import io
import os
import random
import sys

from PIL import Image, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location(
    "loc_fixtures", os.path.join(HERE, "make_location_fixtures.py"))
loc = importlib.util.module_from_spec(spec)
spec.loader.exec_module(loc)


def broken_jpeg(dim, seed, blur):
    """真实像素的糊图（320×240 上采样 + 轻微模糊），EXIF 带 vivo 机型、无 footer"""
    small = Image.new("RGB", (dim // 4, dim // 5))
    rnd = random.Random(seed)
    px = small.load()
    w, h = small.size
    for y in range(h):
        for x in range(w):
            px[x, y] = (
                (x * 2 + seed * 3) % 256,
                (y * 3 + seed * 7) % 256,
                (x + y + seed * 11) % 256,
            )
    img = small.resize((dim, dim * 3 // 4), Image.BILINEAR)
    if blur:
        img = img.filter(ImageFilter.GaussianBlur(1.2))
    buf = io.BytesIO()
    img.save(buf, format="JPEG", quality=72)
    raw = buf.getvalue()
    exif = loc.app1(b"Exif\x00\x00", loc.Tiff(None).build())
    body = raw[:2] + exif + raw[2:]
    stream = b"streamdataDEGS" + bytes(rnd.randrange(256) for _ in range(64))
    return body + stream


def mp4_without_moov():
    rnd = random.Random(7)
    ftyp = loc.box(b"ftyp", b"isom\x00\x00\x02\x00isommp41")
    mdat = loc.box(b"mdat", bytes(rnd.randrange(256) for _ in range(2048)))
    return ftyp + mdat


def main():
    ap = argparse.ArgumentParser(description="生成破损 vivo 实况夹具")
    ap.add_argument("--out", default="build/broken-fixtures")
    ap.add_argument("--prefix", default="IMG_9201")
    args = ap.parse_args()

    os.makedirs(args.out, exist_ok=True)
    stem, _, num = os.path.basename(args.prefix).rpartition("_")
    start = int(num) if num.isdigit() else 1
    width = max(3, len(num))

    plans = [
        ("F", 1080, 5, True),   # 可修：糊 JPG + 完整 MP4
        ("F", 1440, 9, True),
        ("F", 1080, 13, True),
        ("T", 1080, 17, False),  # 不可修：MP4 截断
    ]
    for i, (kind, dim, seed, full) in enumerate(plans):
        name = f"{stem}_{start + i:0{width}d}"
        with open(os.path.join(args.out, name + ".jpg"), "wb") as f:
            f.write(broken_jpeg(dim, seed, blur=True))
        mp4 = loc.make_mp4() if full else mp4_without_moov()
        with open(os.path.join(args.out, name + ".mp4"), "wb") as f:
            f.write(mp4)
        print(f"{kind} {name}: jpg={os.path.getsize(os.path.join(args.out, name + '.jpg'))} "
              f"mp4={os.path.getsize(os.path.join(args.out, name + '.mp4'))}")

    print(f"\n输出目录：{os.path.abspath(args.out)}")
    print("F=可合并（MP4 完整）；T=视频截断（页面应标注不可合并）")


if __name__ == "__main__":
    sys.exit(main())
