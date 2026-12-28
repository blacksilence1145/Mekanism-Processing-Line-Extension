#!/usr/bin/env python3
"""Generate the 16x16 Guide item texture."""

from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "src/main/resources/assets/mekanism_processing_line_extension/textures/item/guide.png"

img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
d = ImageDraw.Draw(img)

# Dark teal hardcover with a darker spine and a pale page edge.
d.rounded_rectangle((2, 2, 13, 14), radius=2, fill=(34, 82, 104, 255),
                    outline=(14, 32, 44, 255))
d.rectangle((2, 2, 4, 14), fill=(22, 54, 70, 255))
d.rectangle((12, 3, 13, 13), fill=(224, 226, 228, 255))

# Gold "M" / gear mark on the cover.
d.rectangle((6, 6, 6, 11), fill=(214, 176, 82, 255))
d.rectangle((10, 6, 10, 11), fill=(214, 176, 82, 255))
d.rectangle((7, 7, 7, 8), fill=(214, 176, 82, 255))
d.rectangle((9, 7, 9, 8), fill=(214, 176, 82, 255))
d.rectangle((8, 8, 8, 9), fill=(214, 176, 82, 255))

OUT.parent.mkdir(parents=True, exist_ok=True)
img.save(OUT)
print(f"wrote {OUT} ({img.size[0]}x{img.size[1]})")
