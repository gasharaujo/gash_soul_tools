"""Package the two GuideME languages and assign each registered item to its chapter."""
import json
from pathlib import Path
from upgrades import definitions, guide_sections

LANGUAGES = ("en_us", "pt_br")
PAGES = {
    "index": ("wooden_soul_workbench", [], ("Getting started", "Primeiros passos")),
    "bancadas": ("diamond_soul_workbench", [
        "wooden_soul_workbench", "stone_soul_workbench", "iron_soul_workbench",
        "diamond_soul_workbench", "netherite_soul_workbench",
    ], ("Workbenches", "Bancadas")),
    "carcacas": ("iron_drill_frame", ["assembled_equipment"], ("Frames", "Carcaças")),
    "motores": ("iron_motor", [
        "wooden_crank", "stone_crank", "iron_motor", "golden_motor",
        "diamond_motor", "netherite_motor", "soul_motor",
    ], ("Motors", "Motores")),
    "camaras": ("stone_chamber", ["stone_chamber", "iron_chamber", "diamond_chamber", "netherite_chamber", "soul_chamber"],
                ("Chambers", "Câmaras")),
    "upgrades": ("speed_iron", [entry[0] for entry in definitions()] + ["speed_stone", "dropless_protection"], ("Upgrades", "Upgrades")),
    "almas": ("soul_extractor", ["soul_extractor"], ("Souls and extraction", "Almas e extração")),
    "componentes": ("diamond_gear", ["rope", "upgrade_base", "diamond_gear", "memory_accessor"],
                   ("Crafting components", "Componentes")),
    "addons": ("addon_upgrade", ["addon_upgrade", "addon_part"], ("Addons and data packs", "Addons e pacotes de dados")),
}

def generate_guide(root: Path, resources: Path, assembled_variants: list[str]):
    assets = resources / "assets/soultech"
    settings = assets / "guideme_guides/guide.json"
    settings.parent.mkdir(parents=True, exist_ok=True)
    settings.write_text(json.dumps({
        "item_settings": {"display_name": {"type": "translatable", "translate": "guide.soultech.title"}},
    }, indent=2) + "\n", encoding="utf-8")

    for index, language in enumerate(LANGUAGES):
        folder = assets / "guides/soultech/guide"
        if index > 0:
            folder /= f"_{language}"
        folder.mkdir(parents=True, exist_ok=True)
        for position, (page, (icon, items, titles)) in enumerate(PAGES.items()):
            item_ids = items + [f"{variant}_frame" for variant in assembled_variants] if page == "carcacas" else items
            header = [
                "---", "navigation:", f"  title: {titles[index]}", f"  icon: soultech:{icon}",
                f"  position: {position}",
            ]
            if item_ids:
                header += ["item_ids:", *[f"  - soultech:{item}" for item in item_ids]]
            header += ["---", "", ""]
            content = (root / "src/guide" / language / f"{page}.md").read_text(encoding="utf-8")
            if page == "upgrades":
                content += "\n\n" + guide_sections(language)
            (folder / f"{page}.md").write_text("\n".join(header) + content, encoding="utf-8")
