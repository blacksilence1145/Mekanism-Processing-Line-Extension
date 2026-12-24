#!/usr/bin/env python3
"""Generate 1.2.0 grinder models from MEKMM stamping factory geometry.

The geometry is copied into our namespace; only our own textures/current LED models are referenced.
Run: python tools/make_grinding_models.py
"""
import json
import pathlib
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
MODID = "mekanism_processing_line_extension"
ASSETS = ROOT / "src/main/resources/assets" / MODID
MODELS = ASSETS / "models/block"
TEXTURES = ASSETS / "textures/block"
MEKMM = ROOT / "libs" / "mekmm-1.21.1-1.4.2.jar"

TIERS = [
    "basic", "advanced", "elite", "ultimate", "overclocked", "absolute",
    "absolute_overclocked", "quantum", "supreme", "supreme_quantum", "dense",
    "cosmic", "cosmic_dense", "multiversal", "infinite", "infinite_multiversal",
    "creative",
]


def load_stamping_body():
    with zipfile.ZipFile(MEKMM) as jar:
        raw = jar.read("assets/mekmm/models/block/factory/stamping/base.json")
    body = json.loads(raw.decode("utf-8"))
    body.pop("format_version", None)
    body.pop("credit", None)
    body["parent"] = "block/block"
    body["render_type"] = "cutout"
    body["textures"] = {
        "1": "mekanism:block/models/ports_led",
        "2": "mekanism:block/models/ports",
        "3": f"{MODID}:block/factory_back_plain",
        "4": f"{MODID}:block/factory_back_plain",
        "5": f"{MODID}:block/factory_bottom",
        "6": f"{MODID}:block/factory_front",
        "7": f"{MODID}:block/factory_side",
        "8": f"{MODID}:block/factory_top_simple",
        "particle": f"{MODID}:block/factory_side",
    }
    return body


def write_json(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def main():
    body = load_stamping_body()
    grinding_dir = MODELS / "factory/grinding"
    write_json(grinding_dir / "body.json", body)

    for tier in TIERS:
        for active in (False, True):
            composite = {
                "loader": "neoforge:composite",
                "parent": "block/block",
                "textures": {"particle": f"{MODID}:block/factory_front"},
                "item_render_order": ["base", "front_led"],
                "children": {
                    "base": {"parent": f"{MODID}:block/factory/grinding/body"},
                    "front_led": {
                        "parent": f"{MODID}:block/factory/led/{'active/' if active else ''}{tier}"
                    },
                },
            }
            target = grinding_dir / (f"active/{tier}.json" if active else f"{tier}.json")
            write_json(target, composite)

    single = json.loads(json.dumps(body))
    single["textures"].update({
        "3": f"{MODID}:block/machine_back_plain",
        "4": f"{MODID}:block/machine_back_plain",
        "5": f"{MODID}:block/machine_bottom",
        "6": f"{MODID}:block/machine_front_grinder",
        "7": f"{MODID}:block/machine_side",
        "8": f"{MODID}:block/machine_top_simple",
        "particle": f"{MODID}:block/machine_side",
    })
    write_json(MODELS / "grinder.json", single)
    print(f"[grinder models] {len(TIERS)} tiers + body + single")


if __name__ == "__main__":
    main()
