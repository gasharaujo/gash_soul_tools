"""Crafting, smithing and block data shared by the four ports."""
import json
from pathlib import Path


def namespaced(value):
    return value if ":" in value else "minecraft:" + value


def generate_data(root: Path, port: str):
    legacy = port.startswith("forge-")
    modern = "26." in port
    newest = port.endswith("26.3")
    recipes = "recipes" if legacy else "recipe"
    loot = "loot_tables" if legacy else "loot_table"

    def emit(path, body):
        file = root / (path + ".json")
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(json.dumps(body, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    def ingredient(value):
        if isinstance(value, list):
            return [ingredient(part) for part in value]
        if value.startswith("#"):
            return value if modern else {"tag": value[1:]}
        item = namespaced(value)
        return item if modern else {"item": item}

    def result(item):
        return {"item" if legacy else "id": namespaced(item), "count": 1}

    def shaped(output, pattern, key, name=None):
        emit(f"data/soultech/{recipes}/{name or output}", {
            "type": "minecraft:crafting_shaped", "pattern": pattern,
            "key": {symbol: ingredient(value) for symbol, value in key.items()},
            "result": result("soultech:" + output),
        })

    def shapeless(output, parts, name=None):
        emit(f"data/soultech/{recipes}/{name or output}", {
            "type": "minecraft:crafting_shapeless",
            "ingredients": [ingredient(part) for part in parts],
            "result": result("soultech:" + output),
        })

    def smith(output, template, base, addition):
        emit(f"data/soultech/{recipes}/{output}", {
            "type": "minecraft:smithing_transform", "template": ingredient(template),
            "base": ingredient(base), "addition": ingredient(addition),
            "result": result("soultech:" + output),
        })

    def soul(item):
        return "soultech:" + item

    shaped("rope", ["SSS", "SIS", "SSS"], {"S": "string", "I": "stick"})
    shaped("upgrade_base", [" I ", "IGI", " I "], {"I": "iron_ingot", "G": "glass"})
    for material in ("iron", "golden"):
        shaped("speed_" + ("gold" if material == "golden" else material), ["PPP", "RBR", "PPP"],
               {"P": material + "_pickaxe", "R": "redstone_block", "B": soul("upgrade_base")})
    smith("speed_netherite", "netherite_scrap", soul("speed_gold"), "netherite_scrap")
    shaped("speed_nether_star", [" N ", "NSN", " N "], {"N": soul("speed_netherite"), "S": "nether_star"})
    shaped("speed_stone", ["RSR", "SBS", "RSR"], {"B": soul("upgrade_base"), "S": "stone", "R": "redstone"})
    shaped("fortune_lapis", ["NLN", "LBL", "NLN"], {"B": soul("upgrade_base"), "L": "lapis_block", "N": "iron_nugget"})
    smith("fortune_rabbit", soul("upgrade_base"), soul("fortune_lapis"), "rabbit_foot")
    smith("multiply_iron", "iron_block", soul("fortune_lapis"), "nether_star")

    alloys = {"iron": ("iron_ingot", "iron_block"), "golden": ("gold_ingot", "gold_block"),
              "diamond": ("diamond", "diamond_block"), "netherite": ("netherite_ingot", "netherite_block")}
    for tier in ("wooden", "stone", *alloys):
        shapeless(tier + "_drill_frame", [tier + "_" + tool for tool in ("pickaxe", "axe", "shovel", "hoe", "sword")])
        if tier not in alloys:
            continue
        unit, block = alloys[tier]
        smith(tier + "_hammer_frame", block, unit, block)
        smith(tier + "_claws_frame", unit, tier + "_sword", unit)
        for armor in ("helmet", "chestplate", "leggings", "boots"):
            shapeless(tier + "_" + armor + "_frame", [tier + "_" + armor, soul("upgrade_base")])

    shaped("wooden_crank", [" R ", "RFR", " R "], {"R": soul("rope"), "F": "#minecraft:wooden_fences"})
    shaped("stone_crank", ["RRR", "RWR", "RRR"], {"R": soul("rope"), "W": "#minecraft:walls"})
    shaped("iron_motor", ["IFI", "RFR", "IFI"], {"I": "iron_block", "F": "furnace", "R": "redstone"})
    shaped("golden_motor", ["FFF", "RGR", "FFF"], {"F": "furnace", "G": "gold_block", "R": "redstone"})
    shaped("diamond_motor", ["DGD", "BIB", "DGD"], {"D": "diamond_block", "G": "glass", "B": "bucket", "I": soul("iron_motor")})
    smith("netherite_motor", "blast_furnace", soul("diamond_motor"), "netherite_block")

    shaped("stone_chamber", ["LSL", "SBS", "LSL"], {"L": "#minecraft:logs", "S": "stone", "B": "bundle"})
    if not modern:
        shaped("stone_chamber", ["LSL", "SBS", "LSL"], {"L": "#minecraft:logs", "S": "stone", "B": "rabbit_hide"},
               "stone_chamber_legacy")
    shaped("iron_chamber", ["RIR", "ICI", "RIR"], {"R": "redstone", "I": "iron_ingot", "C": soul("stone_chamber")})
    shaped("diamond_chamber", ["LDL", "DCD", "LDL"], {"L": "lapis_lazuli", "D": "diamond", "C": soul("iron_chamber")})
    smith("netherite_chamber", "shulker_box", soul("diamond_chamber"), "netherite_ingot")

    shaped("wooden_soul_workbench", ["LCL", "LBL"], {"L": "#minecraft:logs", "C": "crafting_table", "B": "barrel"})
    shaped("stone_soul_workbench", ["SSS", "SWS", "SFS"], {"S": "stone", "W": soul("wooden_soul_workbench"), "F": "furnace"})
    smith("iron_soul_workbench", "redstone_block", soul("stone_soul_workbench"), "iron_block")
    smith("diamond_soul_workbench", "lapis_block", soul("iron_soul_workbench"), "diamond_block")
    shaped("diamond_gear", [" D ", "D D", " D "], {"D": "diamond"})
    shaped("memory_accessor", ["FRF", "DOD", "FSF"],
           {"F": "iron_ingot", "R": "observer", "D": soul("diamond_gear"), "O": "gold_block", "S": "nether_star"})
    smith("soul_extractor", "nether_star", soul("memory_accessor"), "dragon_egg")

    for block in [f"{tier}_soul_workbench" for tier in ("wooden", "stone", "iron", "diamond", "netherite")] + ["soul_extractor"]:
        condition = {"type" if newest else "condition": "minecraft:survives_explosion"}
        emit(f"data/soultech/{loot}/blocks/{block}", {
            "type": "minecraft:block", "pools": [{
                "rolls": 1, "conditions": [condition],
                "entries": [{"type": "minecraft:item", "name": soul(block)}],
            }],
        })
    emit("data/soultech/damage_type/soul_hammer",
         {"message_id": "soultech_soul_hammer", "scaling": "never", "exhaustion": 0.1})
    for tag in ("bypasses_armor", "bypasses_enchantments", "bypasses_resistance", "bypasses_shield", "bypasses_effects"):
        emit("data/minecraft/tags/damage_type/" + tag, {"replace": False, "values": [soul("soul_hammer")]})
    if legacy:
        emit("data/forge/loot_modifiers/global_loot_modifiers", {"replace": False, "entries": [soul("block_drops")]})
        emit("data/soultech/loot_modifiers/block_drops", {"type": soul("block_drops"), "conditions": []})
