"""Crafting, smithing and block data shared by the four ports."""
import json
from pathlib import Path
from upgrades import KINDS, DAMAGE_TYPES, TIERS, material_tier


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

    def shaped(output, pattern, key, name=None, conditions=None):
        body = {
            "type": "minecraft:crafting_shaped", "pattern": pattern,
            "key": {symbol: ingredient(value) for symbol, value in key.items()},
            "result": result("soultech:" + output),
        }
        if conditions:
            body["conditions" if legacy else "neoforge:conditions"] = conditions
        emit(f"data/soultech/{recipes}/{name or output}", body)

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

    for obsolete in ("speed_nether_star", "fortune_lapis", "fortune_rabbit"):
        (root / f"data/soultech/{recipes}/{obsolete}.json").unlink(missing_ok=True)

    shaped("rope", ["SSS", "SIS", "SSS"], {"S": "string", "I": "stick"})
    shaped("upgrade_base", [" I ", "IGI", " I "], {"I": "iron_ingot", "G": "glass"})
    shaped("speed_stone", ["RSR", "SBS", "RSR"], {"B": soul("upgrade_base"), "S": "stone", "R": "redstone"})

    shapeless("dropless_protection", [soul("speed_stone"), "string", "string"])

    tag_dir = "items" if legacy else "item"
    def item_tag(name, values):
        emit(f"data/soultech/tags/{tag_dir}/{name}", {"replace": False, "values": values})

    item_tag("quartz_blocks", [f"minecraft:{name}" for name in
             ("quartz_block", "chiseled_quartz_block", "quartz_pillar", "quartz_bricks", "smooth_quartz")])
    item_tag("heads", [f"minecraft:{name}" for name in
             ("skeleton_skull", "wither_skeleton_skull", "player_head", "zombie_head", "creeper_head", "dragon_head", "piglin_head")]
             + [{"id": "#c:heads", "required": False}, {"id": "#forge:heads", "required": False}, {"id": "#minecraft:skulls", "required": False}])
    item_tag("potions", [f"minecraft:{name}" for name in ("potion", "splash_potion", "lingering_potion")])
    item_tag("ores", [{"id": "#forge:ores" if legacy else "#c:ores", "required": False}] + ["minecraft:" + ore for ore in
             ("coal_ore", "iron_ore", "copper_ore", "gold_ore", "redstone_ore", "lapis_ore", "diamond_ore", "emerald_ore", "nether_gold_ore", "nether_quartz_ore", "ancient_debris")])
    item_tag("uranium", [{"id": "#forge:ingots/uranium" if legacy else "#c:ingots/uranium", "required": False},
                         {"id": "mekanism:ingot_uranium", "required": False}])
    upgrade_metals = {"iron": "iron_ingot", "gold": "gold_ingot", "diamond": "diamond", "netherite": "netherite_ingot"}

    def upgrade_ingredient(value, tier):
        if isinstance(value, str) and value.startswith("$"):
            return material_tier(tier) + "_" + value[1:]
        if legacy and value == "wind_charge":
            return "feather"
        return value

    for kind, _, _, _, levelled, primary, secondary in KINDS:
        previous = soul("upgrade_base")
        for tier in TIERS if levelled else TIERS[:1]:
            output = f"{kind}_{tier}"
            if kind == "trash" and tier != "iron":
                emit(f"data/soultech/{recipes}/{output}", {"type": "soultech:trash_upgrade_" + tier, **({"category": "misc"} if not modern else {})})
                previous = soul(output)
                continue
            namespace = "forge" if legacy else "neoforge"
            conditions = [{"type": namespace + ":not", "value": {"type": namespace + ":tag_empty", "tag": "soultech:uranium"}}] if kind == "radiation_shielding" else None
            shaped(output, ["TMT", "NBN", "TMT"], {
                "T": "nether_star" if kind == "monk" else upgrade_metals[tier],
                "M": upgrade_ingredient(primary, tier),
                "N": upgrade_ingredient(secondary or primary, tier),
                "B": previous,
            }, conditions=conditions)
            previous = soul(output)

    for name, _, _, _, primary, secondary in DAMAGE_TYPES:
        shaped(f"damage_type_{name}", ["TMT", "NBN", "TMT"], {
            "T": "iron_ingot", "M": primary, "N": secondary or primary,
            "B": soul("damage_type_corrosive" if name == "gravitational" else "upgrade_base"),
        })
    emit(f"data/soultech/{recipes}/lava_immunity_tanks", {"type": "soultech:lava_upgrade", **({"category": "misc"} if not modern else {})})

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
    for dye in "white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black".split():
        shaped("transmog_table", ["DDD", "DSD", "DDD"], {"D": dye + "_dye", "S": "smooth_stone_slab"}, "transmog_table_" + dye)
    smith("soul_extractor", "nether_star", soul("memory_accessor"), "dragon_egg")

    for block in [f"{tier}_soul_workbench" for tier in ("wooden", "stone", "iron", "diamond", "netherite")] + ["soul_extractor", "transmog_table"]:
        condition = {"type" if newest else "condition": "minecraft:survives_explosion"}
        emit(f"data/soultech/{loot}/blocks/{block}", {
            "type": "minecraft:block", "pools": [{
                "rolls": 1, "conditions": [condition],
                "entries": [{"type": "minecraft:item", "name": soul(block)}],
            }],
        })
    emit("data/soultech/damage_type/soul_hammer",
         {"message_id": "soultech_soul_hammer", "scaling": "never", "exhaustion": 0.1})
    emit("data/soultech/damage_type/soul_upgrade",
         {"message_id": "soultech_soul_upgrade", "scaling": "never", "exhaustion": 0.1})
    for tag in ("bypasses_armor", "bypasses_enchantments", "bypasses_resistance", "bypasses_shield", "bypasses_effects", "bypasses_invulnerability", "bypasses_cooldown"):
        values = [soul("soul_upgrade")]
        if tag not in ("bypasses_invulnerability", "bypasses_cooldown"):
            values.append(soul("soul_hammer"))
        emit("data/minecraft/tags/damage_type/" + tag, {"replace": False, "values": values})
    if legacy:
        emit("data/forge/loot_modifiers/global_loot_modifiers", {"replace": False, "entries": [soul("block_drops")]})
        emit("data/soultech/loot_modifiers/block_drops", {"type": soul("block_drops"), "conditions": []})
