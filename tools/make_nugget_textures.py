#!/usr/bin/env python3
"""Recolour the silver-nugget template into tungsten / cobalt / tungstensteel.

The shape and alpha mask come from tools/nugget_sources/nugget_silver.png.
Each material's colour ramp is read from that material's existing ingot
texture, so the nuggets stay in the same palette as the rest of the series.

Run from the project root:
  python tools/make_nugget_textures.py
"""

from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
SILVER = ROOT / "tools" / "nugget_sources" / "nugget_silver.png"
TEXTURE_DIR = ROOT / "src/main/resources/assets/mekanism_processing_line_extension/textures/item"
PREVIEW = ROOT / "run/screenshots/nuggets.png"

MATERIALS = {
    "tungsten": "tungsten_ingot.png",
    "cobalt": "cobalt_ingot.png",
    "tungstensteel": "tungstensteel_ingot.png",
}


def luminance(rgb):
    r, g, b = rgb
    return 0.299 * r + 0.587 * g + 0.114 * b


def ramp_from_ingot(path):
    image = Image.open(path).convert("RGBA")
    colors = {
        pixel[:3]
        for pixel in image.getdata()
        if pixel[3] > 0
    }
    return sorted(colors, key=luminance)


def interpolate(ramp, t):
    if len(ramp) == 1:
        return ramp[0]
    position = max(0.0, min(1.0, t)) * (len(ramp) - 1)
    low = int(position)
    high = min(len(ramp) - 1, low + 1)
    blend = position - low
    a = ramp[low]
    b = ramp[high]
    return tuple(round(a[i] + (b[i] - a[i]) * blend) for i in range(3))


def recolour(template, ramp):
    opaque = [pixel[:3] for pixel in template.getdata() if pixel[3] > 0]
    values = [luminance(rgb) for rgb in opaque]
    low, high = min(values), max(values)
    span = max(1.0, high - low)
    output = Image.new("RGBA", template.size, (0, 0, 0, 0))
    for y in range(template.height):
        for x in range(template.width):
            r, g, b, a = template.getpixel((x, y))
            if a == 0:
                continue
            t = (luminance((r, g, b)) - low) / span
            rr, gg, bb = interpolate(ramp, t)
            output.putpixel((x, y), (rr, gg, bb, a))
    return output


def preview(images):
    scale = 8
    cell = 16 * scale
    label_width = 220
    sheet = Image.new("RGBA", (len(images) * cell + label_width, cell),
                      (24, 24, 24, 255))
    draw = ImageDraw.Draw(sheet)
    try:
        font = ImageFont.load_default()
    except Exception:
        font = None
    for index, (name, image) in enumerate(images):
        scaled = image.resize((cell, cell), Image.Resampling.NEAREST)
        sheet.paste(scaled, (index * cell, 0), scaled)
        if font is not None:
            draw.text((index * cell + 8, cell - 18),
                      f"{name}_nugget", fill=(230, 230, 230, 255), font=font)
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEW)
    return PREVIEW


def main():
    template = Image.open(SILVER).convert("RGBA")
    built = []
    for name, ingot in MATERIALS.items():
        ramp = ramp_from_ingot(TEXTURE_DIR / ingot)
        image = recolour(template, ramp)
        output = TEXTURE_DIR / f"{name}_nugget.png"
        image.save(output)
        built.append((name, image))
        print(f"{output} ({len(ramp)} colours)")
    print(f"preview {preview(built)}")


if __name__ == "__main__":
    main()
