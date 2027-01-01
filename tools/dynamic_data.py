"""Models and adapters for equipment saved by the registry-per-frame release."""
import json
from guide_data import generate_guide
from pathlib import Path
from visual_models import generate_visuals


def generate_dynamic_data(root, out, port, java, shared):
    forge = port.startswith("forge-")
    modern = "26." in port
    resources = out / "resources"

    def write(path, value):
        file = resources / path
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    materials = ("wooden", "stone", "iron", "golden", "diamond", "netherite", "soul")
    types = ("drill", "hammer", "claws", "helmet", "chestplate", "leggings", "boots")
    variants = [f"{tier}_{type_}" for i, tier in enumerate(materials) for type_ in types
                if i >= 2 or type_ == "drill"]
    generate_guide(root, resources, variants)
    generate_visuals(resources, variants, modern)
    table = "soultech:block/transmog_table"
    write("assets/soultech/blockstates/transmog_table.json", {"variants": {"": {"model": table}}})
    elements = [{"from": [0, 0, 0], "to": [16, 8, 16], "faces": {
        side: {"texture": "#side", "uv": [0, 0, 16, 8]} for side in ("north", "south", "east", "west")}}]
    elements[0]["faces"]["down"] = {"texture": "#bottom"}
    for start, end, key in [(0, 5.5, "frame"), (5.5, 10.5, "motor"), (10.5, 16, "chamber")]:
        elements.append({"from": [start, 0, 0], "to": [end, 8, 16], "faces": {"up": {"texture": "#" + key}}})
    write("assets/soultech/models/block/transmog_table.json", {"parent": "minecraft:block/block", "textures": {
        "particle": "minecraft:block/smooth_stone", "side": "minecraft:block/smooth_stone_slab_side",
        "bottom": "minecraft:block/smooth_stone", "frame": "minecraft:block/iron_block",
        "motor": "minecraft:block/gold_block", "chamber": "minecraft:block/diamond_block"}, "elements": elements})
    write("assets/soultech/models/item/transmog_table.json", {"parent": table})
    if modern:
        write("assets/soultech/items/transmog_table.json", {"model": {"type": "minecraft:model", "model": table}})

    write("soultech.mixins.json", {
        "required": True, "plugin": "net.gasharaujo.soultech.compat.IntegrationPlugin", "minVersion": "0.8", "package": "net.gasharaujo.soultech.mixin",
        "compatibilityLevel": "JAVA_17" if forge else "JAVA_21",
        "mixins": ["MobRollMixin", "BibliomaniaWeaponMixin", "BibliomaniaLegacyMixin", "BibliomaniaEssenceMixin", "BetterCombatMixin", "SavedEquipmentMixin", "UpgradePlayerMixin", "PhaseMovementMixin", "PhaseServerMixin", "UpgradeStepMixin"] + (["BibliomaniaHarvestMixin"] if modern else []) + (["LootingMixin"] if not modern and not forge else []) + (["ChestLootMixin"] if not forge else []) + (["GildedMixin"] if modern else ["UpgradeFlightMixin"]),
        "client": ["CreativeUpgradeMixin", "PhaseClientMixin", "PhaseOverlayMixin", "PhaseCameraMixin" if port.endswith("26.3") else "PhaseTerrainMixin", "CombatModelMixin"] + ([] if modern else ["EquipmentLayerMixin", "HammerHeldMixin"]),
        "injectors": {"defaultRequire": 1},
    })
    java("BibliomaniaWeaponMixin", shared | {"COLLECTED": ", @org.spongepowered.asm.mixin.injection.Coerce Object collected"})
    java("BibliomaniaLegacyMixin", shared | {"COLLECTED": ""})
    java("BibliomaniaEssenceMixin", shared)
    if modern:
        java("BibliomaniaHarvestMixin", shared)
    roll = "(Lnet/minecraft/world/level/storage/loot/LootParams;JLjava/util/function/Consumer;)V"
    java("MobRollMixin", {
        "ROLL_METHOD": '{"getRandomItems' + roll + '", "m_287276_' + roll + '"}' if forge else '"getRandomItems' + roll + '"',
        "PARAM": ("contextMap().get" if port.endswith("26.3") else "contextMap().getOptional" if modern else "getOptionalParameter"),
    })
    java("BetterCombatMixin", shared)
    load_desc = "(Ljava/io/DataInput;" + ("I" if forge else "") + "Lnet/minecraft/nbt/NbtAccounter;)Lnet/minecraft/nbt/CompoundTag;"
    methods = ['"load' + load_desc + '"']
    if forge:
        methods += ['"m_7300_' + load_desc + '"']
    java("SavedEquipmentMixin", shared | {"LOAD": ", ".join(methods)})
    java("CreativeUpgradeMixin", {
        "CLICK_TYPE": "ContainerInput" if modern else "ClickType",
        "METHOD": '{"slotClicked", "m_6597_"}' if forge else '"slotClicked"',
    })
    java("PhaseMovementMixin", {
        "COLLIDE": '{"collide", "m_20272_"}' if forge else '"collide"',
        "IN_WALL": '{"isInWall", "m_5830_"}' if forge else '"isInWall"',
    })
    java("PhaseClientMixin", {
        "MOVE": '{"move", "m_6478_"}' if forge else '"move"',
        "PUSH_OUT": '{"moveTowardsClosestSpace", "m_108704_"}' if forge else '"moveTowardsClosestSpace"',
    })
    extracted = port.endswith("26.3")
    java("PhaseOverlayMixin", {
        "RENDERER": "net.minecraft.client.renderer.extract.LevelExtractor" if extracted else "net.minecraft.client.renderer.ScreenEffectRenderer",
        "OVERLAY": '"getViewBlockingStateAndPos"' if extracted else '"getOverlayBlock"',
    })
    if extracted:
        java("PhaseCameraMixin", {})
    else:
        java("PhaseTerrainMixin", {
            "CULL": '"cullTerrain"' if modern else ('{"setupRender", "m_194338_"}' if forge else '"setupRender"'),
            "SPECTATOR": '0' if modern else '1',
        })
    java("PhaseServerMixin", {
        "NEW_COLLISION": '"isEntityCollidingWithAnythingNew"' if modern else (
            '{"isPlayerCollidingWithAnythingNew", "m_288208_"}' if forge else '"isPlayerCollidingWithAnythingNew"'),
        "ENTITY_ARG": 'net.minecraft.world.entity.Entity entity, ' if modern else '',
        "GUARD": 'entity == player && ' if modern else '',
    })
    java("UpgradePlayerMixin", {
        "ATTACK_METHOD": '{"getAttackStrengthScale(F)F", "m_36403_(F)F"}' if forge else '"getAttackStrengthScale(F)F"',
        "REQUIRE": '0' if forge else '1',
        "FLIGHT": '' if modern else '''@org.spongepowered.asm.mixin.injection.ModifyVariable(method = ''' + ('{"tryToStartFallFlying()Z", "m_36319_()Z"}' if forge else '"tryToStartFallFlying()Z"') + ''', at = @At("STORE"), ordinal = 0, remap = false, require = ''' + ('0' if forge else '1') + ''')
    private net.minecraft.world.item.ItemStack soultech$findGlider(net.minecraft.world.item.ItemStack chest) {
        return SoulTools.gliderStack((Player) (Object) this, chest);
    }''',
    })
    java("UpgradeStepMixin", {
        "STEP_METHOD": '{"maxUpStep()F", "m_274421_()F"}' if forge else '"maxUpStep()F"',
        "REQUIRE": '0' if forge else '1',
    })
    if modern:
        java("GildedMixin", shared)
    else:
        java("UpgradeFlightMixin", {
            "FLIGHT_METHOD": '{"updateFallFlying()V", "m_21323_()V"}' if forge else '"updateFallFlying()V"',
            "REQUIRE": '0' if forge else '1',
        })
    if not modern and not forge:
        java("LootingMixin", shared)
    if not forge:
        java("ChestLootMixin", {"GET_PARAM": "getOptional" if port.endswith("26.3") else "getOptionalParameter" if modern else "getParamOrNull"})
    animate_desc = "(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V" if modern else "(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"
    animate_targets = [f'"setupAnim{animate_desc}"']
    if forge:
        animate_targets.append(f'"m_6973_{animate_desc}"')
    java("CombatModelMixin", shared | {
        "COMBAT_MIXIN_IMPORTS": """import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;""" if modern else """import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;""",
        "COMBAT_ANIMATE_TARGETS": ", ".join(animate_targets),
        "COMBAT_ANIMATE_PARAMS": "HumanoidRenderState state" if modern else
            "LivingEntity entity, float limbSwing, float limbAmount, float age, float yaw, float pitch",
        "COMBAT_ANIMATE_BODY": "if (state instanceof AvatarRenderState avatar) CombatPose.animate(model, CombatPose.read(avatar));"
            if modern else "if (entity instanceof Player) CombatPose.animate(model, CombatPose.frame(entity, model.attackTime));",
    })
    if not modern:
        desc = "(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"
        methods = [f'"renderArmWithItem{desc}"']
        if forge:
            methods.append(f'"m_117184_{desc}"')
        java("HammerHeldMixin", shared | {"HAMMER_HELD_TARGETS": ", ".join(methods)})
    legacy_slot = """
    public static net.minecraft.world.entity.EquipmentSlot slot(net.minecraft.world.item.ItemStack stack,
            net.minecraft.world.entity.EquipmentSlot fallback) {
        var gear = SoulTools.gear(stack);
        return gear != null ? (gear.armor() ? Equipment.slot(gear) : net.minecraft.world.entity.EquipmentSlot.MAINHAND) : fallback;
    }
"""
    legacy_material = """
    public static net.minecraft.core.Holder<net.minecraft.world.item.ArmorMaterial> material(
            net.minecraft.world.item.ItemStack stack, net.minecraft.core.Holder<net.minecraft.world.item.ArmorMaterial> fallback) {
        return Equipment.renderMaterial(stack, fallback);
    }
"""
    java("EquipmentCompatibility", shared | {
        "ARMOR": "" if modern else legacy_slot + ("" if forge else legacy_material),
        "COUNT": "Count" if forge else "count",
        "GET_ID": 'stack.getStringOr("id", "")' if modern else 'stack.getString("id")',
        "STORAGE": (
            """var outer = stack.getCompound("tag");
        var data = outer.getCompound("soultech");
        data.putString("frame", gear.id());
        outer.put("soultech", data);
        stack.put("tag", outer);""" if forge else
            """var outer = stack.getCompound("components");
        var data = outer.getCompound("minecraft:custom_data");
        data.putString("frame", gear.id());
        outer.put("minecraft:custom_data", data);
        stack.put("components", outer);""" if not modern else
            """var outer = stack.getCompound("components").orElseGet(CompoundTag::new);
        var data = outer.getCompound("minecraft:custom_data").orElseGet(CompoundTag::new);
        data.putString("frame", gear.id());
        outer.put("minecraft:custom_data", data);

        var model = outer.getCompound("minecraft:custom_model_data").orElseGet(CompoundTag::new);
        var strings = new net.minecraft.nbt.ListTag();
        int chamber = Math.max(0, Math.min(Catalog.CHAMBERS.length - 1, data.getIntOr("chamber", 0)));
        strings.add(net.minecraft.nbt.StringTag.valueOf(Catalog.Motor.byId(data.getStringOr("motor", "")).model));
        strings.add(net.minecraft.nbt.StringTag.valueOf(Catalog.CHAMBERS[chamber]));
        strings.add(net.minecraft.nbt.StringTag.valueOf(gear.id()));
        model.put("strings", strings);
        outer.put("minecraft:custom_model_data", model);
        int[] toolEnchantability = {15, 5, 14, 22, 10, 15, 15};
        int[] armorEnchantability = {0, 0, 9, 25, 10, 15, 15};
        var enchantable = new CompoundTag();
        enchantable.putInt("value", (gear.armor() ? armorEnchantability : toolEnchantability)[gear.tier()]);
        outer.put("minecraft:enchantable", enchantable);
        if (gear.armor()) {
            var equip = new CompoundTag();
            equip.putString("slot", Equipment.slot(gear).getName());
            equip.putString("asset_id", Catalog.ID + ":" + gear.material());
            outer.put("minecraft:equippable", equip);
        }
        stack.put("components", outer);"""
        ),
    })

    if not modern:
        base = ("Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
                "Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;"
                "ILnet/minecraft/client/model/HumanoidModel;")
        entity_args = "PoseStack pose, MultiBufferSource buffers, LivingEntity entity, EquipmentSlot worn, int light, HumanoidModel<?> model"
        if not forge:
            base += "FFFFFF"
            entity_args += ", float swing, float amount, float partial, float time, float yaw, float pitch"
        desc = "(" + base + ")V"
        armor = "Lnet/minecraft/world/item/ArmorItem;"
        slot_desc = "()Lnet/minecraft/world/entity/EquipmentSlot;"
        slot = """
    @Redirect(method = "METHOD", at = @At(value = "INVOKE", target = "INVOKE", remap = false), remap = false, require = NEEDED)
    private EquipmentSlot TAG(ArmorItem item, PARAMETERS) {
        return EquipmentCompatibility.slot(entity.getItemBySlot(worn), item.getEquipmentSlot());
    }"""
        code = slot.replace("METHOD", "renderArmorPiece" + desc).replace(
            'target = "INVOKE"', f'target = "{armor}getEquipmentSlot{slot_desc}"').replace(
            "PARAMETERS", entity_args).replace("NEEDED", "0" if forge else "1").replace("TAG", "soultech$slot")
        if forge:
            code += slot.replace("METHOD", "m_117118_" + desc).replace(
                'target = "INVOKE"', f'target = "{armor}m_40402_{slot_desc}"').replace(
                "PARAMETERS", entity_args).replace("NEEDED", "0").replace("TAG", "soultech$slotSrg")
        else:
            code += """
    @Redirect(method = "renderArmorPieceDESC", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ArmorItem;getMaterial()Lnet/minecraft/core/Holder;"))
    private net.minecraft.core.Holder<net.minecraft.world.item.ArmorMaterial> soultech$material(
            ArmorItem item, PARAMETERS) {
        return EquipmentCompatibility.material(entity.getItemBySlot(worn), item.getMaterial());
    }
""".replace("DESC", desc).replace("PARAMETERS", entity_args)
        java("EquipmentLayerMixin", shared | {"REDIRECTS": code})
