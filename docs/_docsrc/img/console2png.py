# コンソール出力テキストを PowerShell 風の画像にする (撮影用補助。実際の出力をそのまま描く)
import sys
from PIL import Image, ImageDraw, ImageFont
src, dst = sys.argv[1], sys.argv[2]
lines = open(src, encoding="utf-8-sig").read().splitlines()
font = ImageFont.truetype(r"C:\Windows\Fonts\msgothic.ttc", 16)
W = 1300; lh = 20
img = Image.new("RGB", (W, 24 + lh * len(lines)), (12, 12, 12))
d = ImageDraw.Draw(img)
for i, l in enumerate(lines):
    col = (240, 240, 240)
    if l.startswith("PS>"): col = (249, 241, 165)
    elif any(k in l for k in ("Error", "+ ", "At C:", "Cannot", "throw")) or "指定します" in l and not l.startswith("PS"): col = (255, 120, 120)
    d.text((12, 12 + i * lh), l, font=font, fill=col)
img.save(dst)
