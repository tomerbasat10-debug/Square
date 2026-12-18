"""Says where each failed screenshot differs from its reference.

Run after verifyRoborazziDebug fails. For every *_actual.png Roborazzi wrote,
prints the box that changed and how many pixels, then the reference and the
new image side by side over that box, scaled down and base64-encoded, so the
change can be seen from the job log alone (decode the line between the
markers into a .jpg).
"""
import base64
import io
import pathlib
import sys

from PIL import Image, ImageChops

OUT = pathlib.Path("app/build/outputs/roborazzi")
REF = pathlib.Path("app/src/test/screenshots")

found = False
for actual_path in sorted(OUT.rglob("*_actual.png")):
    found = True
    name = actual_path.name.replace("_actual.png", ".png")
    ref_path = REF / name
    print(f"== {name}")
    if not ref_path.exists():
        print("   no reference image")
        continue
    ref = Image.open(ref_path).convert("RGB")
    actual = Image.open(actual_path).convert("RGB")
    if ref.size != actual.size:
        print(f"   size differs: reference {ref.size}, new {actual.size}")
        continue
    diff = ImageChops.difference(ref, actual).convert("L").point(lambda v: 255 if v > 8 else 0)
    box = diff.getbbox()
    changed = diff.histogram()[255]
    print(f"   changed pixels: {changed} of {ref.width * ref.height}, box: {box}")
    if not box:
        continue
    pad = 40
    box = (max(0, box[0] - pad), max(0, box[1] - pad),
           min(ref.width, box[2] + pad), min(ref.height, box[3] + pad))
    a, b = ref.crop(box), actual.crop(box)
    pair = Image.new("RGB", (a.width * 2 + 10, a.height), "red")
    pair.paste(a, (0, 0))
    pair.paste(b, (a.width + 10, 0))
    pair.thumbnail((900, 900))
    buf = io.BytesIO()
    pair.save(buf, "JPEG", quality=70)
    print(f"   BEGIN-DIFF {name} (reference left, new right)")
    print(base64.b64encode(buf.getvalue()).decode())
    print("   END-DIFF")

if not found:
    print("No changed screenshots were written.", file=sys.stderr)
