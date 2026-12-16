"""Generate the small loader adapters and Minecraft-version-specific data."""
import json
import re
import sys
from pathlib import Path

from recipes import generate_data

ROOT = Path(__file__).resolve().parents[1]
PORT = sys.argv[1]
OUT = Path(sys.argv[2])
FORGE = PORT.startswith("forge-")
MODERN = "26." in PORT
NEWEST = PORT.endswith("26.3")
API = "net.minecraftforge" if FORGE else "net.neoforged.neoforge"
BUS = "net.minecraftforge.eventbus.api" if FORGE else "net.neoforged.bus.api"
FML = "net.minecraftforge.fml" if FORGE else "net.neoforged.fml"
LOCATION = "Identifier" if MODERN else "ResourceLocation"
TAB = "net.minecraft.world.item.CreativeModeTabs.TOOLS_AND_UTILITIES"
SUCCESS = "net.minecraft.world.InteractionResult.SUCCESS"

def java(template, values):
    source = ROOT / "src/port" / (template + ".java.in")
    result = re.sub(r"@([A-Z_]+)@", lambda match: values[match[1]], source.read_text(encoding="utf-8"))
    folder = OUT / "java/net/gasharaujo/soultech"
    folder.mkdir(parents=True, exist_ok=True)
    (folder / (template + ".java")).write_text(result, encoding="utf-8")

shared = {"BUS": BUS, "FML": FML, "API": API, "LOCATION": LOCATION}
modifier = (
    'new AttributeModifier(SPEED_ID, "Soul Tools", add, AttributeModifier.Operation.ADDITION)'
    if FORGE else 'new AttributeModifier(SPEED_ID, add, AttributeModifier.Operation.ADD_VALUE)'
)
forge_tier = """
        if (!SoulTools.mineable(block)) return !block.requiresCorrectToolForDrops();
        if (tier < 4 || tier == 3) {
            if (block.is(BlockTags.NEEDS_DIAMOND_TOOL)) return false;
            if ((tier < 2 || tier == 3) && block.is(BlockTags.NEEDS_IRON_TOOL)) return false;
            if ((tier == 0 || tier == 3) && block.is(BlockTags.NEEDS_STONE_TOOL)) return false;
        }
        return true;"""
neo_tier = """
        var incorrect = switch (tier) {
            case 0 -> BlockTags.INCORRECT_FOR_WOODEN_TOOL;
            case 1 -> BlockTags.INCORRECT_FOR_STONE_TOOL;
            case 2 -> BlockTags.INCORRECT_FOR_IRON_TOOL;
            case 3 -> BlockTags.INCORRECT_FOR_GOLD_TOOL;
            case 4 -> BlockTags.INCORRECT_FOR_DIAMOND_TOOL;
            default -> BlockTags.INCORRECT_FOR_NETHERITE_TOOL;
        };
        return !block.is(incorrect) && (SoulTools.mineable(block) || !block.requiresCorrectToolForDrops());"""
forge_loot = """
    private static final DeferredRegister<com.mojang.serialization.Codec<? extends net.minecraftforge.common.loot.IGlobalLootModifier>>
            LOOT = DeferredRegister.create(net.minecraftforge.registries.ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Catalog.ID);

    public static final class BlockLoot extends net.minecraftforge.common.loot.LootModifier {
        static final com.mojang.serialization.Codec<BlockLoot> CODEC =
                com.mojang.serialization.codecs.RecordCodecBuilder.create(instance -> codecStart(instance).apply(instance, BlockLoot::new));

        private BlockLoot(net.minecraft.world.level.storage.loot.predicates.LootItemCondition[] conditions) { super(conditions); }

        @Override
        protected it.unimi.dsi.fastutil.objects.ObjectArrayList<ItemStack> doApply(
                it.unimi.dsi.fastutil.objects.ObjectArrayList<ItemStack> drops,
                net.minecraft.world.level.storage.loot.LootContext context) {
            var tool = context.getParamOrNull(net.minecraft.world.level.storage.loot.parameters.LootContextParams.TOOL);
            if (tool != null && context.hasParam(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_STATE)) {
                SoulTools.modifyLoot(tool, drops, context.getRandom());
            }
            return drops;
        }

        @Override
        public com.mojang.serialization.Codec<? extends net.minecraftforge.common.loot.IGlobalLootModifier> codec() { return CODEC; }
    }
"""
neo_loot = """
    private static void drops(net.neoforged.neoforge.event.level.BlockDropsEvent event) {
        var tool = event.getTool();
        if (event.getDrops().isEmpty() || !SoulTools.GEAR.containsKey(tool.getItem())) return;
        var drops = new java.util.ArrayList<ItemStack>();
        for (var entity : event.getDrops()) drops.add(entity.getItem());
        int original = drops.size();
        SoulTools.modifyLoot(tool, drops, event.getLevel().getRandom());
        var first = event.getDrops().get(0);
        for (int i = original; i < drops.size(); i++) {
            var extra = new net.minecraft.world.entity.item.ItemEntity(event.getLevel(),
                    first.getX(), first.getY(), first.getZ(), drops.get(i));
            extra.setDefaultPickUpDelay();
            event.getDrops().add(extra);
        }
    }
"""
java("Platform", shared | {
    "IMPORTS": ("\n".join([
        "import net.minecraftforge.common.ForgeConfigSpec;",
        "import net.minecraftforge.event.TickEvent;",
        "import net.minecraftforge.event.entity.living.LivingDamageEvent;",
        "import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;",
    ]) if FORGE else "\n".join([
        "import net.neoforged.neoforge.common.ModConfigSpec;",
        "import net.neoforged.neoforge.event.tick.PlayerTickEvent;",
        "import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;",
        "import net.minecraft.core.component.DataComponents;",
        "import net.minecraft.world.item.component.CustomData;",
    ] + (["import net.minecraft.world.item.component.CustomModelData;"] if MODERN else []))),
    "CONFIG": "ForgeConfigSpec" if FORGE else "ModConfigSpec",
    "ITEM_REGISTRY": "net.minecraftforge.registries.ForgeRegistries.ITEMS" if FORGE else "Registries.ITEM",
    "BLOCK_REGISTRY": "net.minecraftforge.registries.ForgeRegistries.BLOCKS" if FORGE else "Registries.BLOCK",
    "CONSTRUCTOR": "public Platform(FMLJavaModLoadingContext context)" if FORGE else "public Platform(IEventBus bus, ModContainer container)",
    "INIT": (
        'IEventBus bus = context.getModEventBus();\n        context.registerConfig(ModConfig.Type.COMMON, CONFIG);'
        if FORGE else 'container.registerConfig(ModConfig.Type.' + ('SYNCED' if NEWEST else 'SERVER') + ', CONFIG);'
    ) + '\n        Equipment.register(bus);\n        BalanceNetwork.register(bus);',
    "GAME_BUS": "net.minecraftforge.common.MinecraftForge.EVENT_BUS" if FORGE else "net.neoforged.neoforge.common.NeoForge.EVENT_BUS",
    "TAB_KEY": TAB,
    "TAB_INIT": 'LOOT.register("block_drops", () -> BlockLoot.CODEC);\n        LOOT.register(bus);' if FORGE else "",
    "CLIENT_INIT": (
        "net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> Client.register(bus));"
        if FORGE else "if (net.neoforged.fml.loading.FMLEnvironment." + ("getDist()" if MODERN else "dist") + ".isClient()) Client.register(bus);"
    ),
    "EXTRA_EVENTS": "" if FORGE else "game.addListener(Platform::drops);",
    "BLOCK_KEY": "properties.setId(ResourceKey.create(Registries.BLOCK, key(id)));" if MODERN else "",
    "BLOCK_ITEM_PROPERTIES": ".useBlockDescriptionPrefix()" if MODERN else "",
    "ITEM_KEY": ".setId(ResourceKey.create(Registries.ITEM, key(id)))" if MODERN else "",
    "KEY": "new ResourceLocation(Catalog.ID, path)" if FORGE else LOCATION + ".fromNamespaceAndPath(Catalog.ID, path)",
    "IS_CLIENT": "level.isClientSide()" if MODERN else "level.isClientSide",
    "GET_INT": "tag.getIntOr(key, 0)" if MODERN else "tag.getInt(key)",
    "GET_LONG": "tag.getLongOr(key, 0)" if MODERN else "tag.getLong(key)",
    "GET_STRING": 'tag.getStringOr(key, "")' if MODERN else "tag.getString(key)",
    "ITEM_DATA": (
        'stack.hasTag() ? stack.getTag().getCompound("soultech") : new CompoundTag()'
        if FORGE else 'stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()'
    ),
    "SET_ITEM_DATA": 'stack.getOrCreateTag().put("soultech", data);' if FORGE else
        'stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));',
    "SET_MODEL": ("stack.set(DataComponents.CUSTOM_MODEL_DATA,\n"
        "                new CustomModelData(List.of(), List.of(), List.of(motor.model, Catalog.CHAMBERS[chamber]), List.of()));") if MODERN else "",
    "MESSAGE": "player.sendOverlayMessage(message);" if MODERN else "player.displayClientMessage(message, true);",
    "REACH": "player.getBlockReach()" if FORGE else "player.blockInteractionRange()",
    "TIER_CHECK": forge_tier if FORGE else neo_tier,
    "SPEED_TYPE": "java.util.UUID" if FORGE else LOCATION,
    "SPEED_ID": ('java.util.UUID.fromString("447e8023-bf5b-414a-a991-98632decc3a3")' if FORGE else 'key("attack_speed")'),
    "SPEED_MODIFIER": modifier,
    "MODIFIER_AMOUNT": "old.getAmount()" if FORGE else "old.amount()",
    "DAMAGE_SOURCE": (
        "new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(SOUL_DAMAGE), player)"
        if not MODERN else "level.damageSources().source(SOUL_DAMAGE, player)"
    ),
    "HURT": ("if (target.hurtServer(level, damage, amount)) SoulTools.weaponHit(player);" if MODERN else "if (target.hurt(damage, amount)) SoulTools.weaponHit(player);"),
    "DAMAGE_EVENT": "LivingDamageEvent" if FORGE else "LivingDamageEvent.Pre",
    "DAMAGE_HANDLER": (
        "if (event.getAmount() > 0 && !event.getSource().is(SOUL_DAMAGE)) event.setAmount(SoulTools.absorb(event.getEntity(), event.getAmount()));"
        if FORGE else "if (event.getNewDamage() > 0 && !event.getSource().is(SOUL_DAMAGE)) event.setNewDamage(SoulTools.absorb(event.getEntity(), event.getNewDamage()));"
    ),
    "TICK_EVENT": "TickEvent.PlayerTickEvent" if FORGE else "PlayerTickEvent.Post",
    "TICK_HANDLER": "if (event.phase == TickEvent.Phase.END) SoulTools.tick(event.player);" if FORGE else "SoulTools.tick(event.getEntity());",
    "EXTRA_METHODS": neo_loot if not FORGE else "",
    "FIELDS": forge_loot if FORGE else "",
})

armor_type = "ArmorType" if MODERN else "ArmorItem.Type"
armor_switch = '''
        return switch (gear.type()) {
            case "helmet" -> TYPE.HELMET;
            case "chestplate" -> TYPE.CHESTPLATE;
            case "leggings" -> TYPE.LEGGINGS;
            default -> TYPE.BOOTS;
        };
'''.replace("TYPE", armor_type)
types_method = "    private static " + armor_type + " armorType(Catalog.Gear gear) {" + armor_switch + "    }\n"
forge_equipment = """
    private record Material(int tier) implements ArmorMaterial {
        private ArmorMaterials vanilla() {
            return switch (tier) {
                case 2 -> ArmorMaterials.IRON;
                case 3 -> ArmorMaterials.GOLD;
                case 4 -> ArmorMaterials.DIAMOND;
                default -> ArmorMaterials.NETHERITE;
            };
        }

        public int getDurabilityForType(ArmorItem.Type type) { return 0; }
        public int getDefenseForType(ArmorItem.Type type) { return vanilla().getDefenseForType(type); }
        public int getEnchantmentValue() { return vanilla().getEnchantmentValue(); }
        public net.minecraft.sounds.SoundEvent getEquipSound() { return vanilla().getEquipSound(); }
        public net.minecraft.world.item.crafting.Ingredient getRepairIngredient() { return vanilla().getRepairIngredient(); }
        public String getName() { return Catalog.ID + ":" + Catalog.MATERIALS[tier]; }
        public float getToughness() { return vanilla().getToughness(); }
        public float getKnockbackResistance() { return vanilla().getKnockbackResistance(); }
    }
"""
neo_early_equipment = """
    private static final net.neoforged.neoforge.registries.DeferredRegister<ArmorMaterial> ARMORS =
            net.neoforged.neoforge.registries.DeferredRegister.create(net.minecraft.core.registries.Registries.ARMOR_MATERIAL, Catalog.ID);
    private static final java.util.List<net.neoforged.neoforge.registries.DeferredHolder<ArmorMaterial, ArmorMaterial>> MATERIALS =
            new java.util.ArrayList<>();

    private static ArmorMaterial material(int tier) {
        ArmorMaterial vanilla = switch (tier) {
            case 2 -> ArmorMaterials.IRON.value();
            case 3 -> ArmorMaterials.GOLD.value();
            case 4 -> ArmorMaterials.DIAMOND.value();
            default -> ArmorMaterials.NETHERITE.value();
        };
        return new ArmorMaterial(vanilla.defense(), vanilla.enchantmentValue(), vanilla.equipSound(),
                vanilla.repairIngredient(), java.util.List.of(new ArmorMaterial.Layer(Platform.key(Catalog.MATERIALS[tier]))),
                vanilla.toughness(), vanilla.knockbackResistance());
    }
"""
neo_modern_equipment = """
    private static ArmorMaterial material(int tier) {
        ArmorMaterial vanilla = switch (tier) {
            case 2 -> ArmorMaterials.IRON;
            case 3 -> ArmorMaterials.GOLD;
            case 4 -> ArmorMaterials.DIAMOND;
            default -> ArmorMaterials.NETHERITE;
        };
        return new ArmorMaterial(0, vanilla.defense(), vanilla.enchantmentValue(), vanilla.equipSound(),
                vanilla.toughness(), vanilla.knockbackResistance(), vanilla.repairIngredient(),
                net.minecraft.resources.ResourceKey.create(EquipmentAssets.ROOT_ID, Platform.key(Catalog.MATERIALS[tier])));
    }
"""
modern_weapon = """
            properties.attributes(ItemAttributeModifiers.builder()
                    .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_DAMAGE, SoulTools.damage(gear) - 1,
                            AttributeModifier.Operation.ADD_VALUE), net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                    .build());
"""
forge_weapon = """
            var attributes = com.google.common.collect.ImmutableMultimap.<net.minecraft.world.entity.ai.attributes.Attribute, AttributeModifier>builder()
                    .put(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_DAMAGE, "Weapon modifier", SoulTools.damage(gear) - 1,
                            AttributeModifier.Operation.ADDITION)).build();
"""
weapon_impl = """
            return new Item(properties) {
                @Override
                public RETURN hurtEnemy(ItemStack stack, LivingEntity victim, LivingEntity attacker) {
                    if (attacker instanceof net.minecraft.world.entity.player.Player player) SoulTools.weaponHit(player);
                    RETURN_CODE
                }
                CUSTOM_ATTRIBUTES
            };
"""
imports = ["import net.minecraft.world.entity.ai.attributes.AttributeModifier;", "import net.minecraft.world.entity.ai.attributes.Attributes;"]
if MODERN:
    imports += [f"import net.minecraft.world.item.equipment.{typ};" for typ in ("ArmorMaterial", "ArmorMaterials", "ArmorType", "EquipmentAssets")]
else:
    imports += [f"import net.minecraft.world.item.{typ};" for typ in ("ArmorItem", "ArmorMaterial", "ArmorMaterials")]
if not FORGE:
    imports += ["import net.minecraft.world.item.component.ItemAttributeModifiers;"]
java("Equipment", shared | {
    "IMPORTS": "\n".join(imports),
    "REGISTER": (
        """for (int tier = 2; tier < Catalog.MATERIALS.length; tier++) {
            int index = tier;
            MATERIALS.add(ARMORS.register(Catalog.MATERIALS[tier], () -> material(index)));
        }
        ARMORS.register(bus);""" if not MODERN and not FORGE else ""
    ),
    "ARMOR": (
        '''var material = material(gear.tier());
            var type = armorType(gear);
            return new Item(properties.attributes(material.createAttributes(type))
                    .enchantable(material.enchantmentValue())
                    .component(net.minecraft.core.component.DataComponents.EQUIPPABLE,
                            net.minecraft.world.item.equipment.Equippable.builder(type.getSlot())
                                    .setEquipSound(material.equipSound()).setAsset(material.assetId()).build()));''' if MODERN else
        'return new ArmorItem(new Material(gear.tier()), armorType(gear), properties);' if FORGE else
        'return new ArmorItem(MATERIALS.get(gear.tier() - 2), armorType(gear), properties);'
    ),
    "WEAPON": (forge_weapon if FORGE else modern_weapon) + weapon_impl
        .replace("RETURN_CODE", "" if MODERN else "return true;")
        .replace("RETURN", "void" if MODERN else "boolean")
        .replace("CUSTOM_ATTRIBUTES", """
                @Override
                public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, AttributeModifier> getDefaultAttributeModifiers(
                        net.minecraft.world.entity.EquipmentSlot slot) {
                    return slot == net.minecraft.world.entity.EquipmentSlot.MAINHAND ? attributes : super.getDefaultAttributeModifiers(slot);
                }""" if FORGE else ""),
    "CORRECT_TOOL": "isCorrectToolForDrops",
    "EXTRA": types_method + (forge_equipment if FORGE else neo_modern_equipment if MODERN else neo_early_equipment)
        + ("\n    private static final java.util.UUID BASE_DAMAGE = java.util.UUID.fromString(\"CB3F55D3-645C-4F38-A497-9C13A33DB5CF\");\n"
           if FORGE else "\n    private static final net.minecraft.resources." + LOCATION + " BASE_DAMAGE = " + (
               "Item.BASE_ATTACK_DAMAGE_ID;" if MODERN else 'net.minecraft.resources.ResourceLocation.withDefaultNamespace("base_attack_damage");') + "\n"),
})

java("BalanceNetwork", shared | ({
    "IMPORTS": """import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.simple.SimpleChannel;""",
    "REGISTER": """CHANNEL.messageBuilder(Balance.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeVarInt(message.amount()))
                .decoder(buffer -> new Balance(buffer.readVarInt()))
                .consumerMainThread((message, context) -> clientBalance = message.amount())
                .add();""",
    "SEND": "CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Balance(amount));",
    "EXTRA": """private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(Platform.key("balance"),
            () -> "1", "1"::equals, "1"::equals);

    private record Balance(int amount) {}""",
} if FORGE else {
    "IMPORTS": """import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;""",
    "REGISTER": "bus.addListener(BalanceNetwork::payloads);",
    "SEND": "PacketDistributor.sendToPlayer(player, new Balance(amount));",
    "EXTRA": """private static void payloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Balance.TYPE, Balance.CODEC, (message, context) -> clientBalance = message.amount());
    }

    private record Balance(int amount) implements CustomPacketPayload {
        static final Type<Balance> TYPE = new Type<>(Platform.key("balance"));
        static final StreamCodec<RegistryFriendlyByteBuf, Balance> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, Balance::amount, Balance::new);

        @Override
        public Type<Balance> type() { return TYPE; }
    }""",
}))
legacy_models = """
    private static void models(net.PACKAGE.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> SoulTools.GEAR.keySet().forEach(item -> {
            net.minecraft.client.renderer.item.ItemProperties.register(item, Platform.key("motor"),
                    (stack, level, entity, seed) -> SoulTools.state(stack).motor.ordinal() / 10f);
            net.minecraft.client.renderer.item.ItemProperties.register(item, Platform.key("chamber"),
                    (stack, level, entity, seed) -> SoulTools.state(stack).chamber / 10f);
        }));
    }
""".replace("PACKAGE", "minecraftforge" if FORGE else "neoforged")
java("Client", shared | {
    "IMPORTS": "import net.minecraft.client.gui." + ("GuiGraphicsExtractor" if MODERN else "GuiGraphics") + ";",
    "GUI_HIDDEN": "false" if NEWEST else "minecraft.options.hideGui",
    "GRAPHICS": "GuiGraphicsExtractor" if MODERN else "GuiGraphics",
    "REGISTER": (
        """bus.addListener((net.minecraftforge.client.event.RegisterGuiOverlaysEvent event) ->
                event.registerAboveAll("soul_balance", (gui, graphics, partialTick, width, height) -> draw(graphics)));"""
        if FORGE else
        """bus.addListener((net.neoforged.neoforge.client.event.RegisterGuiLayersEvent event) ->
                event.registerAboveAll(Platform.key("soul_balance"), (graphics, delta) -> draw(graphics)));"""
    ) + ("\n        bus.addListener(Client::models);" if not MODERN else ""),
    "MODELS": legacy_models if not MODERN else "",
    "SMOKE": "",

    "SPRITE": (
        'graphics.blit(Platform.key("textures/gui/soul_icons.png"), x + index * 9, y, fill * 9, 0, 9, 9, 45, 9);'
        if FORGE else
        'graphics.blitSprite(' + ('net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, ' if MODERN else '') +
        'Platform.key("hud/soul_" + ICONS[fill]), x + index * 9, y, 9, 9);'
    ),
    "TEXT": ("graphics.text" if MODERN else "graphics.drawString") +
        '(minecraft.font, Component.literal("× " + balance / 4.0), x + icons * 9 + 2, y, 0xFFFFFFFF, true);',
})

java("TestPlayer", shared | {"RECIPE_KEY": (
    "net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, Platform.key(path))"
    if MODERN else "Platform.key(path)"
)})
generate_data(OUT / "resources", PORT)
asset_version = "26.1" if PORT.endswith("26.1.2") else PORT.split("-", 1)[1]
lang = Path("assets/soultech/lang")
for source in (ROOT / "assets" / asset_version / lang).glob("*.json"):
    contents = json.loads(source.read_text(encoding="utf-8"))
    additional = ROOT / "src/lang" / source.name
    if additional.exists():
        contents.update(json.loads(additional.read_text(encoding="utf-8")))
    out = OUT / "resources" / lang / source.name
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(contents, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
