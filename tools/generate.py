"""Generate the small loader adapters and Minecraft-version-specific data."""
import json
import re
import sys
from pathlib import Path

from recipes import generate_data
from equipment import equipment
from dynamic_data import generate_dynamic_data
from upgrades import java_entries, names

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
    name = "BibliomaniaWeaponMixin" if template == "BibliomaniaLegacyMixin" else template
    source = ROOT / "src/port" / (name + ".java.in")
    result = re.sub(r"@([A-Z_]+)@", lambda match: values[match[1]], source.read_text(encoding="utf-8"))
    result = result.replace("class " + name, "class " + template)
    folder = OUT / "java/net/gasharaujo/soultech"
    folder.mkdir(parents=True, exist_ok=True)
    (folder / (template + ".java")).write_text(result, encoding="utf-8")

shared = {"BUS": BUS, "FML": FML, "API": API, "LOCATION": LOCATION}
java("Transmog", {"LOOKUP": "getValue" if MODERN else "get",
                  "DISPLAY_ID": 'new net.minecraft.resources.ResourceLocation("minecraft", "item_display")' if FORGE else 'net.minecraft.resources.' + LOCATION + '.withDefaultNamespace("item_display")'})
java("UpgradeCatalog", {"ENTRIES": java_entries()})
java("BoonWeights", {
    "INT_PROVIDER": "net.minecraft.util.valueproviders.IntProviders" if MODERN else "net.minecraft.util.valueproviders.IntProvider",
    "ORE_FEATURE": '''if (!(placed.feature().value() instanceof net.minecraft.world.level.levelgen.feature.AbstractOreFeature ore)) continue;
            int size = ore.size();
            var items = new java.util.LinkedHashSet<Item>();
            for (var target : ore.targetStates()) if (target.target().test(source, pos, random) && target.state().getBlock().asItem() != Items.AIR)
                items.add(target.state().getBlock().asItem());''' if NEWEST else '''if (!(placed.feature().value().config() instanceof net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration ore)) continue;
            int size = ore.size;
            var items = new java.util.LinkedHashSet<Item>();
            for (var target : ore.targetStates) if (target.target.test(source, random) && target.state.getBlock().asItem() != Items.AIR)
                items.add(target.state.getBlock().asItem());''',
})
java("AddonReload", shared | {
    "RELOAD_EVENT": API + ('.event.AddServerReloadListenersEvent' if MODERN else '.event.AddReloadListenerEvent'),
    "ADD_LISTENER": 'event.addListener(Platform.key("addons"), new AddonReload());' if MODERN else 'event.addListener(new AddonReload());',
})
java("UpgradePlatform", shared | {
    "STEP": "net.minecraftforge.common.ForgeMod.STEP_HEIGHT_ADDITION.get()" if FORGE else "Attributes.STEP_HEIGHT",
    "BLOCK_REACH": "net.minecraftforge.common.ForgeMod.BLOCK_REACH.get()" if FORGE else "Attributes.BLOCK_INTERACTION_RANGE",
    "ENTITY_REACH": "net.minecraftforge.common.ForgeMod.ENTITY_REACH.get()" if FORGE else "Attributes.ENTITY_INTERACTION_RANGE",
    "ATTRIBUTE_ID": 'UUID.nameUUIDFromBytes(("soultech:" + name).getBytes(java.nio.charset.StandardCharsets.UTF_8))' if FORGE else 'Platform.key("upgrade_" + name)',
    "ATTRIBUTE_AMOUNT": "old.getAmount()" if FORGE else "old.amount()",
    "ATTRIBUTE_MODIFIER": 'new AttributeModifier(id, "Soul Tools " + name, amount, multiply ? AttributeModifier.Operation.MULTIPLY_TOTAL : AttributeModifier.Operation.ADDITION)' if FORGE else 'new AttributeModifier(id, amount, multiply ? AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL : AttributeModifier.Operation.ADD_VALUE)',
    "CAN_GLIDE": 'stack.canElytraFly(entity)' if not MODERN else 'stack.has(net.minecraft.core.component.DataComponents.GLIDER)',
    "ABSORPTION_ATTRIBUTE": '' if FORGE else '''var attribute = player.getAttribute(Attributes.MAX_ABSORPTION);
        if (attribute == null) return;
        var id = Platform.key("upgrade_absorption");
        var old = attribute.getModifier(id);
        if (old != null && old.amount() == amount) return;
        if (old != null) attribute.removeModifier(id);
        if (amount > 0) attribute.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));''',
    "STEP_HEIGHT": '(float) (original + Math.max(0, level - 512))' if FORGE else 'level == 0 ? original : (float) Math.max(original, level + .6)',
    "EFFECT": (f'var effect = BuiltInRegistries.MOB_EFFECT.get(new {LOCATION}("minecraft", name));\n        if (effect != null) entity.addEffect(new MobEffectInstance(effect, ticks, Math.min(255, level), true, false));' if FORGE else
        ('var effect = BuiltInRegistries.MOB_EFFECT.getHolder(' + LOCATION + '.withDefaultNamespace(name));' if not MODERN else
         'var effect = BuiltInRegistries.MOB_EFFECT.get(' + LOCATION + '.withDefaultNamespace(name));') + '\n        effect.ifPresent(value -> entity.addEffect(new MobEffectInstance(value, ticks, Math.min(255, level), true, false)));'),
    "EFFECT_VALUE": "effect.getEffect()" if FORGE else "effect.getEffect().value()",
    "FOOD": 'stack.getFoodProperties(player) != null' if not MODERN else 'stack.has(net.minecraft.core.component.DataComponents.FOOD)',
    "ENCODE_STACK": 'return stack.save(new CompoundTag());' if FORGE else '''var ops = net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE, player.registryAccess());
        var result = ItemStack.CODEC.encodeStart(ops, stack).result().orElseThrow();
        if (!(result instanceof CompoundTag tag)) throw new IllegalStateException("Item data is not a compound");
        return tag;''',
    "DECODE_STACK": 'return ItemStack.of(tag);' if FORGE else '''var ops = net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE, player.registryAccess());
        return ItemStack.CODEC.parse(ops, tag).result().orElse(ItemStack.EMPTY);''',
    "KEY_PATH": "key.location()" if not MODERN else "key.identifier()",
    "PROJECTILE_ITEM": ('''if (entity instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) {
            for (String name : List.of("getPickupItem", "m_7941_")) try {
                var method = net.minecraft.world.entity.projectile.AbstractArrow.class.getDeclaredMethod(name);
                method.setAccessible(true);
                return ((ItemStack) method.invoke(arrow)).copy();
            } catch (ReflectiveOperationException ignored) { }
        }''' if FORGE else
        'if (entity instanceof net.minecraft.world.entity.projectile.' + ('arrow.' if MODERN else '') + 'AbstractArrow arrow) return arrow.getPickupItemStackOrigin().copy();') + '\n        if (entity instanceof net.minecraft.world.entity.projectile.ItemSupplier supplier) return supplier.getItem().copy();\n        return ItemStack.EMPTY;',
    "PARSE_TYPE": ('new ResourceLocation(type)' if FORGE else LOCATION + '.parse(type)'),
    "GET_DAMAGE": 'source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key), player);' if not MODERN else 'source = level.damageSources().source(key, player);',
    "EXPLOSION_SOUND": 'net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE' if FORGE else 'net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value()',
    "DAMAGE_TARGET": 'target.hurtServer(level, source, amount)' if MODERN else 'target.hurt(source, amount)',
    "RADIATION": '''var capability = Class.forName("mekanism.common.capabilities.Capabilities").getField("RADIATION_ENTITY").get(null);
                Object handler = player.getCapability((net.minecraftforge.common.capabilities.Capability<?>) capability).orElse(null);''' if FORGE else '''var capability = Class.forName("mekanism.common.capabilities.Capabilities").getField("RADIATION_ENTITY").get(null);
                Object handler = player.getCapability((net.neoforged.neoforge.capabilities.EntityCapability<?, Void>) capability);''',
    "RADIATION_SHIELD_GET": 'return stack.getCapability((net.minecraftforge.common.capabilities.Capability<?>) capability).orElse(null);' if FORGE else
        'return stack.getCapability((net.neoforged.neoforge.capabilities.ItemCapability<?, Void>) capability);' if not MODERN else
        'return net.neoforged.neoforge.transfer.access.ItemAccess.forStack(stack).getCapability((net.neoforged.neoforge.capabilities.ItemCapability<?, net.neoforged.neoforge.transfer.access.ItemAccess>) capability);',
    "RAD_CAPABILITY": '''static net.minecraftforge.common.capabilities.ICapabilityProvider radiationProvider(ItemStack stack) {
        if (!net.minecraftforge.fml.ModList.get().isLoaded("mekanism")) return null;
        try {
            Object capability = Class.forName("mekanism.common.capabilities.Capabilities").getField("RADIATION_SHIELDING").get(null);
            var shield = net.minecraftforge.common.util.LazyOptional.of(() -> radiationShielding(stack));
            return new net.minecraftforge.common.capabilities.ICapabilityProvider() {
                @Override public <T> net.minecraftforge.common.util.LazyOptional<T> getCapability(net.minecraftforge.common.capabilities.Capability<T> requested, net.minecraft.core.Direction side) {
                    return requested == capability ? shield.cast() : net.minecraftforge.common.util.LazyOptional.empty();
                }
            };
        } catch (ReflectiveOperationException | LinkageError ignored) { return null; }
    }
    static void registerCapabilities(net.minecraftforge.eventbus.api.IEventBus bus) {}''' if FORGE else '''static void registerCapabilities(net.neoforged.bus.api.IEventBus bus) {
        bus.addListener(UpgradePlatform::registerRadiationCapability);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void registerRadiationCapability(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        if (!net.neoforged.fml.ModList.get().isLoaded("mekanism")) return;
        try {
            var capability = (net.neoforged.neoforge.capabilities.ItemCapability) Class.forName("mekanism.common.capabilities.Capabilities")
                    .getField("RADIATION_SHIELDING").get(null);
            event.registerItem(capability, (stack, access) -> radiationShielding((ItemStack) stack), Platform.item(Catalog.ASSEMBLED));
        } catch (ReflectiveOperationException | LinkageError failure) {
            org.slf4j.LoggerFactory.getLogger("soultech/integrations").warn("Mekanism radiation capability unavailable", failure);
        }
    }''',
})
java("LootPlatform", shared | {
    "COPY_ENCHANTS": ('EnchantmentHelper.setEnchantments(EnchantmentHelper.getEnchantments(original), reference);' if FORGE else
                      'reference.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS, original.getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY));'),
    "ENCHANT": '''var enchants = EnchantmentHelper.getEnchantments(stack);
        if (silk) enchants.put(Enchantments.SILK_TOUCH, 1);
        else enchants.merge(Enchantments.BLOCK_FORTUNE, fortune, (a, b) -> Math.min(255, a + b));
        EnchantmentHelper.setEnchantments(enchants, stack);''' if FORGE else '''var lookup = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        var silkTouch = lookup.getOrThrow(Enchantments.SILK_TOUCH);
        var fortuneEnchant = lookup.getOrThrow(Enchantments.FORTUNE);
        EnchantmentHelper.updateEnchantments(stack, enchantments -> {
            if (silk) enchantments.set(silkTouch, 1);
            else enchantments.set(fortuneEnchant, Math.min(255, enchantments.getLevel(fortuneEnchant) + fortune));
        });''',
    "SMELT": '''var input = new net.minecraft.world.SimpleContainer(stack);
        return level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level)
                .map(recipe -> recipe.getResultItem(level.registryAccess()).copy()).orElse(ItemStack.EMPTY);''' if FORGE else '''var input = new net.minecraft.world.item.crafting.SingleRecipeInput(stack);
        return ''' + ('level.getServer().getRecipeManager()' if MODERN else 'level.getRecipeManager()') + '''.getRecipeFor(RecipeType.SMELTING, input, level)
                .map(recipe -> recipe.value().assemble(input''' + ('' if MODERN else ', level.registryAccess()') + ''')).orElse(ItemStack.EMPTY);''',
    "HEAD": '''if (victim instanceof Player player && name.equals("player_head")) head.getOrCreateTag().put("SkullOwner", net.minecraft.nbt.NbtUtils.writeGameProfile(new net.minecraft.nbt.CompoundTag(), player.getGameProfile()));''' if FORGE else
        'if (victim instanceof Player player && name.equals("player_head")) head.set(net.minecraft.core.component.DataComponents.PROFILE, ' + ('net.minecraft.world.item.component.ResolvableProfile.createResolved(player.getGameProfile())' if MODERN else 'new net.minecraft.world.item.component.ResolvableProfile(player.getGameProfile())') + ');',
    "DIMENSION": 'identifier()' if MODERN else 'location()',
    "TARGET_DIMENSION": 'new net.minecraft.resources.ResourceLocation(target[0])' if FORGE else 'net.minecraft.resources.' + LOCATION + '.parse(target[0])',
    "SAME_STACK": 'ItemStack.isSameItemSameTags' if FORGE else 'ItemStack.isSameItemSameComponents',
    "CONTAINER_CHECK": '''var block = level.getBlockEntity(pos);
        return block != null && block.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER).isPresent();''' if FORGE else
        'return level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.' + ('Item.BLOCK' if MODERN else 'ItemHandler.BLOCK') + ', pos, null) != null;',
    "CONTAINER_INSERT": '''var block = level.getBlockEntity(pos);
        var handler = block == null ? null : block.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER).orElse(null);
        if (handler != null) {
            ItemStack remainder = net.minecraftforge.items.ItemHandlerHelper.insertItemStacked(handler, stack.copy(), false);
            stack.setCount(remainder.getCount());
            return;
        }''' if FORGE else ('''var handler = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, pos, null);
        if (handler != null) {
            ItemStack remainder = net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(handler, stack.copy(), false);
            stack.setCount(remainder.getCount());
            return;
        }''' if not MODERN else '''var handler = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, pos, null);
        if (handler != null) {
            try (var transaction = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                int inserted = handler.insert(net.neoforged.neoforge.transfer.item.ItemResource.of(stack), stack.getCount(), transaction);
                transaction.commit();
                stack.shrink(inserted);
            }
            return;
        }'''),
})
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
            var block = context.getParamOrNull(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_STATE);
            var entity = context.getParamOrNull(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY);
            var origin = context.getParamOrNull(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN);
            if (entity instanceof Player player && context.getQueriedLootTableId().getPath().startsWith("chests/"))
                UpgradeLoot.chest(player, drops);
            if (!UpgradeLoot.recomputing() && block != null && tool != null && origin != null && entity instanceof Player player) {
                var pos = BlockPos.containing(origin);
                var blockEntity = context.getParamOrNull(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY);
                var result = UpgradeLoot.block(context.getLevel(), pos, block, blockEntity, player, player.getMainHandItem(), tool, drops);
                return new it.unimi.dsi.fastutil.objects.ObjectArrayList<>(result);
            }
            return drops;
        }

        @Override
        public com.mojang.serialization.Codec<? extends net.minecraftforge.common.loot.IGlobalLootModifier> codec() { return CODEC; }
    }
"""
neo_loot = """
    private static void drops(net.neoforged.neoforge.event.level.BlockDropsEvent event) {
        if (UpgradeLoot.recomputing() || !(event.getBreaker() instanceof Player player)) return;
        var tool = player.getMainHandItem();
        var drops = new java.util.ArrayList<ItemStack>();
        for (var entity : event.getDrops()) drops.add(entity.getItem());
        drops = new java.util.ArrayList<>(UpgradeLoot.block(event.getLevel(), event.getPos(), event.getState(), event.getBlockEntity(), player, tool, event.getTool(), drops));
        UpgradeLoot.updateEntities(event.getLevel(), event.getPos().getX() + .5, event.getPos().getY() + .5,
                event.getPos().getZ() + .5, event.getDrops(), drops);
    }
"""
looting = ('''
    private static void looting(net.minecraftforge.event.entity.living.LootingLevelEvent event) {
        if (event.getDamageSource() != null && event.getDamageSource().getEntity() instanceof Player player)
            event.setLootingLevel(Math.min(255, event.getLootingLevel() + UpgradeLoot.looting(player)));
    }
''' if FORGE else '''
    private static void looting(net.neoforged.neoforge.event.enchanting.EnchantedEntityLootEvent event) {
        if (event.getEnchantment().is(net.minecraft.world.item.enchantment.Enchantments.LOOTING)
                && event.getDamageSource().getEntity() instanceof Player player)
            event.setEnchantmentLevel(Math.min(255, event.getEnchantmentLevel() + UpgradeLoot.looting(player)));
    }
''' if MODERN else '')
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
    "RECIPE_REGISTER": "DeferredRegister.create(" + ("net.minecraftforge.registries.ForgeRegistries.RECIPE_SERIALIZERS" if FORGE else "Registries.RECIPE_SERIALIZER") + ", Catalog.ID)",
    "BLOCK_REGISTRY": "net.minecraftforge.registries.ForgeRegistries.BLOCKS" if FORGE else "Registries.BLOCK",
    "CONSTRUCTOR": "public Platform(FMLJavaModLoadingContext context)" if FORGE else "public Platform(IEventBus bus, ModContainer container)",
    "INIT": (
        'IEventBus bus = context.getModEventBus();\n        context.registerConfig(ModConfig.Type.COMMON, CONFIG);\n        context.registerConfig(ModConfig.Type.CLIENT, CLIENT_CONFIG);'
        if FORGE else 'container.registerConfig(ModConfig.Type.' + ('SYNCED' if NEWEST else 'SERVER') + ', CONFIG);\n        container.registerConfig(ModConfig.Type.CLIENT, CLIENT_CONFIG);'
    ) + '\n        BalanceNetwork.register(bus);',
    "GAME_BUS": "net.minecraftforge.common.MinecraftForge.EVENT_BUS" if FORGE else "net.neoforged.neoforge.common.NeoForge.EVENT_BUS",
    "TAB_KEY": TAB,
    "TAB_INIT": 'LOOT.register("block_drops", () -> BlockLoot.CODEC);\n        LOOT.register(bus);' if FORGE else "",
    "CLIENT_INIT": (
        "net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> Client.register(bus));"
        if FORGE else "if (net.neoforged.fml.loading.FMLEnvironment." + ("getDist()" if MODERN else "dist") + ".isClient()) Client.register(bus);"
    ),
    "ENTITY_SPECIFIC_REGISTER": "" if NEWEST else "game.addListener(Platform::rightClickPlayerAt);",
    "ENTITY_SPECIFIC_HANDLER": "" if NEWEST else """
    private static void rightClickPlayerAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getTarget() instanceof Player wearer && SoulTools.rechargeWornCranks(event.getEntity(), wearer, event.getHand())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
""",
    "EXTRA_EVENTS": ("game.addListener(Platform::missingMappings);" if FORGE else "game.addListener(Platform::drops);") + ("\n        game.addListener(Platform::looting);" if FORGE or MODERN else ""),
    "PUSH_BLOCK": "IMMOVEABLE" if NEWEST else "BLOCK",
    "TABLE_REMOVE": """@Override public void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
                    Transmog.release(level, pos);
                    super.affectNeighborsAfterRemoval(state, level, pos, moved);
                }""" if MODERN else """@Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
                    if (!next.is(this)) Transmog.release(level, pos);
                    super.onRemove(state, level, pos, next, moved);
                }""",
    "BLOCK_KEY": "properties.setId(ResourceKey.create(Registries.BLOCK, key(id)));" if MODERN else "",
    "BLOCK_ITEM_PROPERTIES": ".useBlockDescriptionPrefix()" if MODERN else "",
    "ITEM_KEY": ".setId(ResourceKey.create(Registries.ITEM, key(id)))" if MODERN else "",
    "VANILLA_KEY": ('new ResourceLocation("minecraft", path)' if FORGE else LOCATION + ".withDefaultNamespace(path)"),
    "GET_ITEM": "getValue" if MODERN else "get",
    "KEY": "new ResourceLocation(Catalog.ID, path)" if FORGE else LOCATION + ".fromNamespaceAndPath(Catalog.ID, path)",
    "BOSS_TAG_ID": 'new ResourceLocation(namespace, "bosses")' if FORGE else LOCATION + '.fromNamespaceAndPath(namespace, "bosses")',
    "IS_CLIENT": "level.isClientSide()" if MODERN else "level.isClientSide",
    "GET_INT": "tag.getIntOr(key, 0)" if MODERN else "tag.getInt(key)",
    "GET_LONG": "tag.getLongOr(key, 0)" if MODERN else "tag.getLong(key)",
    "GET_STRING": 'tag.getStringOr(key, "")' if MODERN else "tag.getString(key)",
    "GET_COMPOUND": "tag.getCompoundOrEmpty(key)" if MODERN else "tag.getCompound(key)",
    "GET_LIST": "tag.getListOrEmpty(key)" if MODERN else "tag.getList(key, net.minecraft.nbt.Tag.TAG_STRING)",
    "LIST_STRING": 'list.getStringOr(i, "")' if MODERN else 'list.getString(i)',
    "ITEM_DATA": (
        'stack.hasTag() ? stack.getTag().getCompound("soultech") : new CompoundTag()'
        if FORGE else 'stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()'
    ),
    "SET_ITEM_DATA": 'stack.getOrCreateTag().put("soultech", data);' if FORGE else
        'stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));',
    "SET_MODEL": ("if (state.gear != null) stack.set(DataComponents.CUSTOM_MODEL_DATA, "
        "new CustomModelData(List.of(), List.of(), List.of(state.visualMotor().model, Catalog.CHAMBERS[state.visualChamber()], state.visualFrame().id(), state.motorSkin > 0 ? \"\" : state.motorVariant, state.chamberSkin > 0 ? \"\" : state.chamberVariant, state.frameSkin > 0 ? \"\" : state.frameVariant), List.of()));") if MODERN else "",
    "UPGRADE_ALIASES": "" if FORGE else 'for (String old : List.of("speed_nether_star", "fortune_lapis", "fortune_rabbit")) ITEMS.addAlias(key(old), key(UpgradeCatalog.canonical(old)));',
    "OLD_ID": "" if FORGE else "ITEMS.addAlias(key(gear.id()), key(Catalog.ASSEMBLED));",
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
    "HURT": ("if (target.hurtServer(level, damage, amount)) { UpgradeEffects.weaponHit(player, target, amount); SoulTools.weaponHit(player); }" if MODERN else "if (target.hurt(damage, amount)) { UpgradeEffects.weaponHit(player, target, amount); SoulTools.weaponHit(player); }"),
    "DAMAGE_EVENT": "LivingDamageEvent" if FORGE else "LivingDamageEvent.Pre",
    "PROTECT_EVENT": API + '.event.entity.living.' + ('LivingAttackEvent' if FORGE else 'LivingIncomingDamageEvent'),
    "TARGET_GET": 'getNewTarget' if FORGE else 'getNewAboutToBeSetTarget',
    "TARGET_SET": 'setNewTarget' if FORGE else 'setNewAboutToBeSetTarget',
    "EFFECT_DENY": 'event.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);' if FORGE else 'event.setResult(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);',
    "BREAK_EVENT": API + ('.event.level.block.BreakBlockEvent' if MODERN else '.event.level.BlockEvent.BreakEvent'),
    "DAMAGE_HANDLER": (
        "if (event.getAmount() > 0 && !event.getSource().is(SOUL_DAMAGE) && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_RESISTANCE)) event.setAmount(SoulTools.absorb(event.getEntity(), event.getAmount()));"
        if FORGE else "if (event.getNewDamage() > 0 && !event.getSource().is(SOUL_DAMAGE) && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_RESISTANCE)) event.setNewDamage(SoulTools.absorb(event.getEntity(), event.getNewDamage()));"
    ),
    "TICK_EVENT": "TickEvent.PlayerTickEvent" if FORGE else "PlayerTickEvent.Post",
    "TICK_HANDLER": "if (event.phase == TickEvent.Phase.END) SoulTools.tick(event.player);" if FORGE else "SoulTools.tick(event.getEntity());",
    "EXTRA_METHODS": looting + (neo_loot if not FORGE else """
    private static void missingMappings(net.minecraftforge.registries.MissingMappingsEvent event) {
        for (var mapping : event.getMappings(Registries.ITEM, Catalog.ID)) {
            if (Catalog.gear(mapping.getKey().getPath()) != null) mapping.remap(item(Catalog.ASSEMBLED));
            else if (UpgradeCatalog.deprecated(mapping.getKey().getPath())) mapping.remap(item(mapping.getKey().getPath()));
        }
    }
"""),
    "FIELDS": forge_loot if FORGE else "",
})

equipment(java, shared, FORGE, MODERN)
java("DrillActivity", shared)
java("SophisticatedFuel", shared | {
    "DRAIN": """var api = Class.forName("net.p3pp3rf1y.sophisticatedcore.api.IStorageFluidHandler");
        var extract = api.getMethod("extract", net.minecraft.tags.TagKey.class, int.class,
                net.neoforged.neoforge.transfer.transaction.TransactionContext.class, boolean.class);
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            int drained = (int) extract.invoke(fluid.get(), FluidTags.LAVA, 1000, tx, true);
            if (drained != 1000) return false;
            if (!player.getAbilities().instabuild) tx.commit();
            return true;
        }""" if MODERN else f"""var api = Class.forName("net.p3pp3rf1y.sophisticatedcore.api.IStorageFluidHandler");
        var action = {API}.fluids.capability.IFluidHandler.FluidAction.SIMULATE;
        var drain = api.getMethod("drain", net.minecraft.tags.TagKey.class, int.class,
                {API}.fluids.capability.IFluidHandler.FluidAction.class, boolean.class);
        var simulated = ({API}.fluids.FluidStack) drain.invoke(fluid.get(), FluidTags.LAVA, 1000, action, true);
        if (simulated.getAmount() != 1000) return false;
        if (player.getAbilities().instabuild) return true;
        var drained = ({API}.fluids.FluidStack) drain.invoke(fluid.get(), FluidTags.LAVA, 1000,
                {API}.fluids.capability.IFluidHandler.FluidAction.EXECUTE, true);
        return drained.getAmount() == 1000;""",
})
java("EnergyFuel", shared | {
    "EXTRACT": """var access = net.neoforged.neoforge.transfer.access.ItemAccess.forPlayerSlot(player, slot).oneByOne();
        var energy = access.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM);
        if (energy == null) return 0;
        int available;
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            available = energy.extract(needed * cost, tx) / cost;
        }
        if (available == 0) return 0;
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            if (energy.extract(available * cost, tx) != available * cost) return 0;
            tx.commit();
            return available;
        }""" if MODERN else ('var energy = battery.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY).orElse(null);' if FORGE else 'var energy = battery.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM);') + """
        if (energy == null) return 0;
        int uses = energy.extractEnergy(needed * cost, true) / cost;
        if (uses == 0) return 0;
        int extracted = energy.extractEnergy(uses * cost, false);
        player.getInventory().setChanged();
        return extracted / cost;""",
})
java("LavaFuel", {
    "SELECTED": "getSelectedSlot()" if MODERN else "selected",
    "IMPORTS": """import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.transaction.Transaction;""" if MODERN else f"""import {API}.fluids.FluidStack;
import {API}.fluids.FluidUtil;
import {API}.fluids.capability.IFluidHandler.FluidAction;""",
    "CRAFT_DRAIN": '''var slots = net.minecraft.core.NonNullList.withSize(1, ItemStack.EMPTY);
        slots.set(0, copy);
        var storage = new net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler(slots);
        var access = ItemAccess.forHandlerIndex(storage, 0);
        var handler = access.getCapability(Capabilities.Fluid.ITEM);
        if (handler == null) return null;
        for (int tank = 0; tank < handler.size(); tank++) {
            var resource = handler.getResource(tank);
            if (resource.isEmpty() || !resource.typeHolder().is(FluidTags.LAVA)) continue;
            try (var tx = Transaction.openRoot()) {
                if (handler.extract(resource, amount, tx) != amount) continue;
                if (drain) tx.commit();
                return drain ? storage.getResource(0).toStack((int) storage.getAmountAsLong(0)) : copy;
            }
        }
        return null;''' if MODERN else '''var handler = FluidUtil.getFluidHandler(copy).orElse(null);
        if (handler == null) return null;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack contents = handler.getFluidInTank(tank);
            if (contents.isEmpty() || !contents.getFluid().is(FluidTags.LAVA)) continue;
            FluidStack request = contents.copy();
            request.setAmount(amount);
            FluidStack removed = handler.drain(request, FluidAction.SIMULATE);
            if (removed.getAmount() != amount || !removed.getFluid().is(FluidTags.LAVA)) continue;
            if (!drain) return copy;
            removed = handler.drain(request, FluidAction.EXECUTE);
            if (removed.getAmount() == amount && removed.getFluid().is(FluidTags.LAVA)) return handler.getContainer();
            return null;
        }
        return null;''',
    "DRAIN": """        var access = ItemAccess.forPlayerSlot(player, slot).oneByOne();
        var handler = access.getCapability(Capabilities.Fluid.ITEM);
        if (handler == null) return false;
        for (int tank = 0; tank < handler.size(); tank++) {
            var resource = handler.getResource(tank);
            if (resource.isEmpty() || !resource.typeHolder().is(FluidTags.LAVA)) continue;
            try (var transaction = Transaction.openRoot()) {
                if (handler.extract(resource, BUCKET, transaction) != BUCKET) continue;
                if (!player.getAbilities().instabuild) transaction.commit();
                return true;
            }
        }
        return false;""" if MODERN else """        ItemStack copy = stack.copy();
        copy.setCount(1);
        var handler = FluidUtil.getFluidHandler(copy).orElse(null);
        if (handler == null) return false;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack contents = handler.getFluidInTank(tank);
            if (contents.isEmpty() || !contents.getFluid().is(FluidTags.LAVA)) continue;
            FluidStack request = contents.copy();
            request.setAmount(BUCKET);
            FluidStack simulated = handler.drain(request, FluidAction.SIMULATE);
            if (simulated.getAmount() != BUCKET || !simulated.getFluid().is(FluidTags.LAVA)) continue;
            if (player.getAbilities().instabuild) return true;
            FluidStack drained = handler.drain(request, FluidAction.EXECUTE);
            if (drained.getAmount() != BUCKET || !drained.getFluid().is(FluidTags.LAVA)) return false;
            ItemStack container = handler.getContainer();
            if (stack.getCount() == 1) {
                inventory.setItem(slot, container);
            } else {
                stack.shrink(1);
                if (!container.isEmpty()) SoulTools.give(player, container);
            }
            inventory.setChanged();
            return true;
        }
        return false;""",
})

crafting_recipe = shared | {
    "INPUT": "net.minecraft.world.inventory.CraftingContainer" if FORGE else "net.minecraft.world.item.crafting.CraftingInput",
    "WIDTH": "input.getWidth()" if FORGE else "input.width()",
    "HEIGHT": "input.getHeight()" if FORGE else "input.height()",
    "SIZE": "input.getContainerSize()" if FORGE else "input.size()",
    "ASSEMBLE_ARGS": '' if MODERN else ', net.minecraft.core.RegistryAccess access' if FORGE else ', net.minecraft.core.HolderLookup.Provider access',
    "DIMENSIONS": '' if MODERN else '@Override public boolean canCraftInDimensions(int width, int height) { return width == 3 && height == 3; }',
}
java("LavaUpgradeRecipe", crafting_recipe | {
    "CONSTRUCTOR": ('LavaUpgradeRecipe(net.minecraft.resources.ResourceLocation id, CraftingBookCategory category) { super(id, category); }' if FORGE else
                    'LavaUpgradeRecipe(CraftingBookCategory category) { super(category); }' if not MODERN else ''),
    "SERIALIZER": 'return new SimpleCraftingRecipeSerializer<>(LavaUpgradeRecipe::new);' if not MODERN else
        'var recipe = new LavaUpgradeRecipe(); return new RecipeSerializer<>(com.mojang.serialization.MapCodec.unit(recipe), net.minecraft.network.codec.StreamCodec.unit(recipe));',
})
java("TrashUpgradeRecipe", crafting_recipe | {
    "CONSTRUCTOR": ('TrashUpgradeRecipe(net.minecraft.resources.ResourceLocation id, CraftingBookCategory category, String tier) { super(id, category); this.tier = tier; }' if FORGE else
                    'TrashUpgradeRecipe(CraftingBookCategory category, String tier) { super(category); this.tier = tier; }' if not MODERN else 'TrashUpgradeRecipe(String tier) { this.tier = tier; }'),
    "SERIALIZER": ('return new SimpleCraftingRecipeSerializer<>((id, category) -> new TrashUpgradeRecipe(id, category, tier));' if FORGE else
        'return new SimpleCraftingRecipeSerializer<>(category -> new TrashUpgradeRecipe(category, tier));' if not MODERN else
        'var recipe = new TrashUpgradeRecipe(tier); return new RecipeSerializer<>(com.mojang.serialization.MapCodec.unit(recipe), net.minecraft.network.codec.StreamCodec.unit(recipe));'),
})

java("BossChecklistScreen", shared)
java("BalanceNetwork", shared | ({
    "IMPORTS": """import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.simple.SimpleChannel;""",
    "REGISTER": """CHANNEL.messageBuilder(Balance.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeVarInt(message.amount()))
                .decoder(buffer -> new Balance(buffer.readVarInt()))
                .consumerMainThread((message, context) -> clientBalance = message.amount())
                .add();
        CHANNEL.messageBuilder(Drill.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeVarInt(message.entity()).writeVarInt(message.duration()))
                .decoder(buffer -> new Drill(buffer.readVarInt(), buffer.readVarInt()))
                .consumerMainThread((message, context) -> ItemVisuals.drill(message.entity(), message.duration()))
                .add();
        CHANNEL.messageBuilder(Toggle.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> buffer.writeUtf(message.kind(), 32).writeBoolean(message.enabled()))
                .decoder(buffer -> new Toggle(buffer.readUtf(32), buffer.readBoolean()))
                .consumerMainThread((message, context) -> { var player = context.get().getSender(); if (player != null) UpgradeEffects.setToggle(player, message.kind(), message.enabled()); })
                .add();
        CHANNEL.messageBuilder(Addons.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeUtf(message.definitions(), 1048576))
                .decoder(buffer -> new Addons(buffer.readUtf(1048576)))
                .consumerMainThread((message, context) -> AddonRegistry.receive(message.definitions()))
                .add();
        CHANNEL.messageBuilder(Bosses.class, 5, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeUtf(message.rows(), 1048576))
                .decoder(buffer -> new Bosses(buffer.readUtf(1048576)))
                .consumerMainThread((message, context) -> Client.bosses(message.rows()))
                .add();
        CHANNEL.messageBuilder(Controls.class, 4, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeVarInt(message.bits()))
                .decoder(buffer -> new Controls(buffer.readVarInt()))
                .consumerMainThread((message, context) -> Client.controls(message.bits()))
                .add();""",
    "SEND": "CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Balance(amount));",
    "SEND_DRILL": "CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> player), new Drill(player.getId(), duration));",
    "SEND_TOGGLE": "CHANNEL.sendToServer(new Toggle(kind, enabled));",
    "SEND_ADDONS": "CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Addons(definitions));",
    "SEND_BOSSES": "CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Bosses(rows));",
    "SEND_CONTROLS": "CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Controls(bits));",
    "EXTRA": """private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(Platform.key("balance"),
            () -> "3", "3"::equals, "3"::equals);

    private record Balance(int amount) {}
    private record Drill(int entity, int duration) {}
    private record Toggle(String kind, boolean enabled) {}
    private record Addons(String definitions) {}
    private record Bosses(String rows) {}
    private record Controls(int bits) {}""",
} if FORGE else {
    "IMPORTS": """import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;""",
    "REGISTER": "bus.addListener(BalanceNetwork::payloads);",
    "SEND": "PacketDistributor.sendToPlayer(player, new Balance(amount));",
    "SEND_DRILL": "PacketDistributor.sendToPlayersTrackingEntity(player, new Drill(player.getId(), duration));",
    "SEND_TOGGLE": ("net.neoforged.neoforge.client.network.ClientPacketDistributor" if MODERN else "PacketDistributor") + ".sendToServer(new Toggle(kind, enabled));",
    "SEND_ADDONS": "PacketDistributor.sendToPlayer(player, new Addons(definitions));",
    "SEND_BOSSES": "PacketDistributor.sendToPlayer(player, new Bosses(rows));",
    "SEND_CONTROLS": "PacketDistributor.sendToPlayer(player, new Controls(bits));",
    "EXTRA": """private static void payloads(RegisterPayloadHandlersEvent event) {
        event.registrar("3")
                .playToClient(Balance.TYPE, Balance.CODEC, (message, context) -> clientBalance = message.amount())
                .playToClient(Drill.TYPE, Drill.CODEC, (message, context) -> ItemVisuals.drill(message.entity(), message.duration()))
                .playToServer(Toggle.TYPE, Toggle.CODEC, (message, context) -> UpgradeEffects.setToggle(context.player(), message.kind(), message.enabled()))
                .playToClient(Addons.TYPE, Addons.CODEC, (message, context) -> AddonRegistry.receive(message.definitions()))
                .playToClient(Bosses.TYPE, Bosses.CODEC, (message, context) -> Client.bosses(message.rows()))
                .playToClient(Controls.TYPE, Controls.CODEC, (message, context) -> Client.controls(message.bits()));
    }

    private record Balance(int amount) implements CustomPacketPayload {
        static final Type<Balance> TYPE = new Type<>(Platform.key("balance"));
        static final StreamCodec<RegistryFriendlyByteBuf, Balance> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, Balance::amount, Balance::new);

        @Override
        public Type<Balance> type() { return TYPE; }
    }

    private record Drill(int entity, int duration) implements CustomPacketPayload {
        static final Type<Drill> TYPE = new Type<>(Platform.key("drill_motion"));
        static final StreamCodec<RegistryFriendlyByteBuf, Drill> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Drill::entity, ByteBufCodecs.VAR_INT, Drill::duration, Drill::new);

        @Override
        public Type<Drill> type() { return TYPE; }
    }

    private record Toggle(String kind, boolean enabled) implements CustomPacketPayload {
        static final Type<Toggle> TYPE = new Type<>(Platform.key("upgrade_toggle"));
        static final StreamCodec<RegistryFriendlyByteBuf, Toggle> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Toggle::kind, ByteBufCodecs.BOOL, Toggle::enabled, Toggle::new);
        @Override public Type<Toggle> type() { return TYPE; }
    }

    private record Addons(String definitions) implements CustomPacketPayload {
        static final Type<Addons> TYPE = new Type<>(Platform.key("addon_definitions"));
        static final StreamCodec<RegistryFriendlyByteBuf, Addons> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(1048576), Addons::definitions, Addons::new);
        @Override public Type<Addons> type() { return TYPE; }
    }

    private record Bosses(String rows) implements CustomPacketPayload {
        static final Type<Bosses> TYPE = new Type<>(Platform.key("boss_checklist"));
        static final StreamCodec<RegistryFriendlyByteBuf, Bosses> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(1048576), Bosses::rows, Bosses::new);
        @Override public Type<Bosses> type() { return TYPE; }
    }

    private record Controls(int bits) implements CustomPacketPayload {
        static final Type<Controls> TYPE = new Type<>(Platform.key("upgrade_controls"));
        static final StreamCodec<RegistryFriendlyByteBuf, Controls> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Controls::bits, Controls::new);
        @Override public Type<Controls> type() { return TYPE; }
    }""",
}))
if MODERN:
    motion_imports = """import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.world.entity.ItemOwner;
import net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent;"""
    motion_register = """bus.addListener(ItemVisuals::properties);
        bus.addListener(AvatarVisualLayer::capture);"""
    motion_property = """
    private static void properties(RegisterRangeSelectItemModelPropertyEvent event) {
        event.register(Platform.key("motion"), Motion.CODEC);
    }

    private record Motion() implements RangeSelectItemModelProperty {
        static final MapCodec<Motion> CODEC = MapCodec.unit(new Motion());

        @Override
        public float get(ItemStack stack, ClientLevel level, ItemOwner owner, int seed) {
            return appearance(stack, owner == null ? null : owner.asLivingEntity());
        }

        @Override
        public MapCodec<Motion> type() { return CODEC; }
    }
"""
    tint_property = """
    private static void tints(RegisterColorHandlersEvent.ItemTintSources event) {
        event.register(Platform.key("component"), ComponentTint.CODEC);
    }

    private record ComponentTint(int slot) implements ItemTintSource {
        static final MapCodec<ComponentTint> CODEC = Codec.intRange(0, 9).fieldOf("slot")
                .xmap(ComponentTint::new, ComponentTint::slot);

        @Override
        public int calculate(ItemStack stack, ClientLevel level, LivingEntity owner) {
            return color(stack, slot);
        }

        @Override
        public MapCodec<ComponentTint> type() { return CODEC; }
    }
"""
    avatar_imports = """import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;"""
    avatar_fields = """private static final ContextKey<ItemVisuals.Crank> BACK_CRANK = new ContextKey<>(Platform.key("back_crank"));

    static void capture(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T player, AvatarRenderState state) {
                state.setRenderData(BACK_CRANK, ItemVisuals.crank(state.chestEquipment));
                var combat = player instanceof AbstractClientPlayer ? CombatPose.frame(player, state.SWING_PROGRESS) : null;
                CombatPose.capture(state, combat);
                if (combat != null && combat.hammer()) {
                    state.rightHandItemState.clear();
                    state.leftHandItemState.clear();
                    state.SWING_PROGRESS = 0;
                }
            }
        });
    }""".replace("SWING_PROGRESS", "swingAnimation" if NEWEST else "attackTime")
    avatar_generics = "AvatarRenderState, PlayerModel"
    avatar_parent = "AvatarRenderer<AbstractClientPlayer>"
    avatar_get_renderer = "getPlayerRenderer"
    avatar_output = "SubmitNodeCollector"
    avatar_render = """@Override
    public void submit(PoseStack poses, SubmitNodeCollector output, int light, AvatarRenderState player, float yaw, float pitch) {
        var minecraft = Minecraft.getInstance();
        if (player.isInvisible || minecraft.level == null) return;
        outfit(poses, output, light, player.headEquipment, player.chestEquipment, player.legsEquipment,
                player.feetEquipment, player.getRenderData(BACK_CRANK), CombatPose.read(player), minecraft.level.getGameTime(),
                minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }"""
    avatar_draw = """var render = new ItemStackRenderState();
        minecraft.getItemModelResolver().updateForTopItem(render, stack, ItemDisplayContext.FIXED, minecraft.level, null, 0);
        render.submit(poses, output, light, OverlayTexture.NO_OVERLAY, 0);"""
else:
    motion_imports = f"""import {FML}.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.client.renderer.item.ItemProperties;"""
    motion_register = "bus.addListener(ItemVisuals::properties);"
    tint_property = """
    private static void tints(RegisterColorHandlersEvent.Item event) {
        event.register(ItemVisuals::color, Platform.item(Catalog.ASSEMBLED));
    }
"""
    motion_property = """
    private static void properties(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemProperties.register(Platform.item(Catalog.ASSEMBLED), Platform.key("appearance"),
                    (stack, level, holder, seed) -> appearance(stack, holder));
            for (var motor : Catalog.Motor.values()) {
                if (motor != Catalog.Motor.NONE) ItemProperties.register(Platform.item(motor.id), Platform.key("appearance"),
                        (stack, level, holder, seed) -> appearance(stack, holder));
            }
        });
    }
"""
    avatar_imports = """import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;"""
    avatar_fields = ""
    avatar_generics = "AbstractClientPlayer, PlayerModel<AbstractClientPlayer>"
    avatar_parent = "PlayerRenderer"
    avatar_get_renderer = "getSkin"
    avatar_output = "MultiBufferSource"
    avatar_render = """@Override
    public void render(PoseStack poses, MultiBufferSource output, int light, AbstractClientPlayer player,
                       float swing, float amount, float partialTick, float age, float yaw, float pitch) {
        if (player.isInvisible() || player.isSpectator()) return;
        var head = player.getItemBySlot(EquipmentSlot.HEAD);
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        var legs = player.getItemBySlot(EquipmentSlot.LEGS);
        var feet = player.getItemBySlot(EquipmentSlot.FEET);
        outfit(poses, output, light, head, chest, legs, feet,
                ItemVisuals.crank(chest), CombatPose.frame(player, player.getAttackAnim(partialTick)),
                player.level().getGameTime(), partialTick);
    }"""
    avatar_draw = """minecraft.getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light,
                OverlayTexture.NO_OVERLAY, poses, output, minecraft.level, 0);"""

java("ItemVisuals", shared | {
    "MOTION_IMPORTS": motion_imports + f"\nimport {API}.client.event.RegisterColorHandlersEvent;",
    "MOTION_REGISTER": motion_register,
    "MOTION_PROPERTY": motion_property,
    "TINT_PROPERTY": tint_property,
    "IS_SWINGING": "holder.isSwinging()" if NEWEST else "holder.swinging",
    "SWING_FRACTION": "holder.getSwingAnimation(.5f)" if NEWEST else "holder.getAttackAnim(.5f)",
})
java("AvatarVisualLayer", shared | {
    "AVATAR_IMPORTS": avatar_imports,
    "AVATAR_FIELDS": avatar_fields,
    "AVATAR_GENERICS": avatar_generics,
    "AVATAR_PARENT": avatar_parent,
    "AVATAR_GET_RENDERER": avatar_get_renderer,
    "AVATAR_RENDER": avatar_render,
    "VISUAL_OUTPUT": avatar_output,
    "VISUAL_DRAW": avatar_draw,
    "HAMMER_DRAW": avatar_draw.replace("ItemDisplayContext.FIXED", "ItemDisplayContext.NONE"),
    "HAMMER_ROTATE": "poses.rotate(pose.rotation());" if NEWEST else "poses.mulPose(pose.rotation());",
    "AVATAR_ROTATE": "poses.rotateDegrees(Axis.ZP, 180 + rotation);" if NEWEST else "poses.mulPose(Axis.ZP.rotationDegrees(180 + rotation));",
})

java("CombatPose", shared | {
    "COMBAT_STATE": """
    private static final net.minecraft.util.context.ContextKey<Frame> COMBAT =
            new net.minecraft.util.context.ContextKey<>(Platform.key("combat_animation"));

    static void capture(net.minecraft.client.renderer.entity.state.AvatarRenderState state, Frame frame) {
        state.setRenderData(COMBAT, frame);
    }

    public static Frame read(net.minecraft.client.renderer.entity.state.AvatarRenderState state) {
        return state.getRenderData(COMBAT);
    }
""" if MODERN else "",
})

grip_imports = f"""import {API}.client.extensions.common.RegisterClientExtensionsEvent;""" if not FORGE else ""
if MODERN:
    grip_imports += """
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.player.PlayerModelPart;"""
    hands = """var renderer = minecraft.getEntityRenderDispatcher().getPlayerRenderer(player);
        var skin = player.getSkin().body().texturePath();
        if (right) renderer.renderRightHand(poses, output, light, skin, player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE)PLAYER);
        else renderer.renderLeftHand(poses, output, light, skin, player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE)PLAYER);"""
    hands = hands.replace("PLAYER", "" if NEWEST else ", player")
    held = """var render = new ItemStackRenderState();
        minecraft.getItemModelResolver().updateForLiving(render, stack, context, player);
        render.submit(poses, output, light, OverlayTexture.NO_OVERLAY, 0);"""
else:
    grip_imports += """
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;"""
    hands = """var renderer = (PlayerRenderer) minecraft.getEntityRenderDispatcher().getRenderer(player);
        if (right) renderer.renderRightHand(poses, output, light, player);
        else renderer.renderLeftHand(poses, output, light, player);"""
    held = """minecraft.getItemRenderer().renderStatic(player, stack, context, !right, poses, output, player.level(), light,
                OverlayTexture.NO_OVERLAY, player.getId());"""
java("ToolGrip", shared | {
    "GAME_BUS": f"{API}.{'common.MinecraftForge' if FORGE else 'common.NeoForge'}.EVENT_BUS",
    "GRIP_IMPORTS": grip_imports,
    "REGISTER_GRIP": "" if FORGE else """bus.addListener((RegisterClientExtensionsEvent event) ->
                event.registerItem(EXTENSION, Platform.item(Catalog.ASSEMBLED)));""",
    "GRIP_OUTPUT": avatar_output,
    "HAND_OUTPUT": "getSubmitNodeCollector" if MODERN else "getMultiBufferSource",
    "GRIP_ROTATE": "poses.rotateDegrees(axis, degrees);" if NEWEST else "poses.mulPose(axis.rotationDegrees(degrees));",
    "GRIP_QUAT": "poses.rotate(rotation);" if NEWEST else "poses.mulPose(rotation);",
    "ARM_RENDER": hands.replace("minecraft.getEntityRenderDispatcher().getPlayerRenderer(player)",
            "(net.minecraft.client.renderer.entity.player.AvatarRenderer<?>) minecraft.getEntityRenderDispatcher().getRenderer(player)")
            if NEWEST else hands,
    "HELD_RENDER": held,
    "PLAYER_SWING": "player.getSwingAnimation(event.getPartialTick())" if NEWEST else "player.getAttackAnim(event.getPartialTick())",
})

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
    ),
    "SMOKE": "",
    "HEALTH_EVENT": API + (".client.event.RenderGuiOverlayEvent.Pre" if FORGE else ".client.event.RenderGuiLayerEvent.Pre"),
    "HEALTH_LAYER": ("event.getOverlay().id().equals(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.PLAYER_HEALTH.id())" if FORGE else
                     "event.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.PLAYER_HEALTH)"),
    "LEFT_HEIGHT": "((net.minecraftforge.client.gui.overlay.ForgeGui) minecraft.gui).leftHeight" if FORGE else "minecraft.gui.hud.leftHeight" if NEWEST else "minecraft.gui.leftHeight",
    "HEALTH_TEXT": ("graphics.text" if MODERN else "graphics.drawString") +
        "(minecraft.font, label, x + (width - minecraft.font.width(label)) / 2, y + 1, 0xFFFFFFFF, true);",
    "KEY_REGISTER": "bus.addListener(Client::upgradeKeys);\n        var game = " + API + ('.common.MinecraftForge.EVENT_BUS' if FORGE else '.common.NeoForge.EVENT_BUS') + ";\n        game.addListener(Client::upgradeTick);\n        game.addListener(Client::airSwing);\n        game.addListener(Client::lavaFog);\n        game.addListener(Client::healthHud);",
    "OPEN_BOSS_SCREEN": ("client.gui.setScreen(new BossChecklistScreen(rows))" if NEWEST else "client.setScreen(new BossChecklistScreen(rows))"),
    "KEY_CATEGORY": 'var category = KeyMapping.Category.register(Platform.key("upgrades"));' if MODERN else 'String category = "key.categories.soultech";',
    "CLIENT_TICK": API + ('.event.TickEvent.ClientTickEvent' if FORGE else '.client.event.ClientTickEvent.Post'),
    "CLIENT_TICK_CHECK": 'if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;' if FORGE else '',
    "FOG_CANCEL": '' if MODERN else 'event.setCanceled(true);',

    "SPRITE": (
        'graphics.blit(Platform.key("textures/gui/soul_icons.png"), x + index * 9, y, fill * 9, 0, 9, 9, 256, 256);'
        if FORGE else
        'graphics.blitSprite(' + ('net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, ' if MODERN else '') +
        'Platform.key("hud/soul_" + ICONS[fill]), x + index * 9, y, 9, 9);'
    ),
    "TEXT": ("graphics.text" if MODERN else "graphics.drawString") +
        '(minecraft.font, Component.literal("× " + balance / 4.0), x + icons * 9 + 2, y, 0xFFFFFFFF, true);',
})

java("RecipeJei", shared | {
    "TYPE_IMPORT": "mezz.jei.api.recipe.types.IRecipeType" if MODERN else "mezz.jei.api.recipe.RecipeType",
    "TYPE": "IRecipeType" if MODERN else "RecipeType",
    "SUBTYPES": ("registration.registerSubtypeInterpreter(Platform.item(Catalog.ASSEMBLED), "
                 "(stack, context) -> AssemblyRecipe.variant(stack));") if MODERN else
        """registration.registerSubtypeInterpreter(Platform.item(Catalog.ASSEMBLED),
                (mezz.jei.api.ingredients.subtypes.IIngredientSubtypeInterpreter<ItemStack>)
                        (stack, context) -> AssemblyRecipe.variant(stack));""",
    "ADDON_SUBTYPES": ('''registration.registerSubtypeInterpreter(Platform.item("addon_upgrade"), (stack, context) -> SoulTools.id(stack));
        registration.registerSubtypeInterpreter(Platform.item("addon_part"), (stack, context) -> SoulTools.id(stack));''' if MODERN else
        '''registration.registerSubtypeInterpreter(Platform.item("addon_upgrade"), (mezz.jei.api.ingredients.subtypes.IIngredientSubtypeInterpreter<ItemStack>) (stack, context) -> SoulTools.id(stack));
        registration.registerSubtypeInterpreter(Platform.item("addon_part"), (mezz.jei.api.ingredients.subtypes.IIngredientSubtypeInterpreter<ItemStack>) (stack, context) -> SoulTools.id(stack));'''),
})
java("RecipeEmi", shared)
java("WorkstationJade", shared | {"ANNOTATION": "(Catalog.ID)"})
java("WorkstationWaila", shared)
java("WorkstationProbe", shared | {
    "PROBE_ID": LOCATION,
    "ID_VALUE": 'Platform.key("workstations")',
    "SEND": """InterModComms.sendTo(Catalog.ID, "theoneprobe", "getTheOneProbe",
                () -> (Function<ITheOneProbe, Void>) probe -> {
                    probe.registerProvider(new WorkstationProbe());
                    return null;
                });""",
})
plugins = OUT / "resources/waila_plugins.json"
plugins.parent.mkdir(parents=True, exist_ok=True)
plugins.write_text(json.dumps({"soultech:workstations": {
    "entrypoints": {"client": "net.gasharaujo.soultech.WorkstationWaila"}, "side": "client",
}}, indent=2) + "\n", encoding="utf-8")

java("TestPlayer", shared | {
    "TEST_GAME_BUS": "net.minecraftforge.common.MinecraftForge.EVENT_BUS" if FORGE else "net.neoforged.neoforge.common.NeoForge.EVENT_BUS",
    "HAMMER_ENCHANT": """boolean weapon = hammer.canApplyAtEnchantingTable(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS);
        boolean mining = hammer.canApplyAtEnchantingTable(net.minecraft.world.item.enchantment.Enchantments.BLOCK_EFFICIENCY);""" if FORGE else """
        var lookup = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        var sharpness = lookup.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS);
        var efficiency = lookup.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY);
        boolean weapon = hammer.supportsEnchantment(sharpness) && hammer.isPrimaryItemFor(sharpness);
        boolean mining = hammer.supportsEnchantment(efficiency) || hammer.isPrimaryItemFor(efficiency);""",
    "TEST_REGISTRY_GET": "getValue" if MODERN else "get",
    "TEST_VANILLA_ID": 'new ResourceLocation("minecraft", path)' if FORGE else LOCATION + ".withDefaultNamespace(path)",
    "ADDON_RECIPE": ('return server.getRecipeManager().byKey(Platform.key(path)).orElseThrow().getResultItem(server.registryAccess()).copy();' if FORGE else
        '''var recipe = (net.minecraft.world.item.crafting.CraftingRecipe) server.getRecipeManager().byKey(''' + ('net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, Platform.key(path))' if MODERN else 'Platform.key(path)') + ''').orElseThrow().value();
        return recipe.assemble(net.minecraft.world.item.crafting.CraftingInput.of(1, 1, java.util.List.of(ingredient))''' + ('' if MODERN else ', server.registryAccess()') + ''');'''),
    "CHEST_LOOT": 'level.getServer().getLootData().getLootTable(new ResourceLocation("testpack", "chests/luck_probe"))' if FORGE else
        'level.getServer().reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, ' + LOCATION + '.fromNamespaceAndPath("testpack", "chests/luck_probe")))',
    "CRAFT_GRID": '''var menu = new net.minecraft.world.inventory.AbstractContainerMenu(null, 0) {
            @Override public boolean stillValid(net.minecraft.world.entity.player.Player p) { return true; }
            @Override public net.minecraft.world.item.ItemStack quickMoveStack(net.minecraft.world.entity.player.Player p, int slot) { return net.minecraft.world.item.ItemStack.EMPTY; }
        };
        var input = new net.minecraft.world.inventory.TransientCraftingContainer(menu, 3, 3);
        for (int slot = 0; slot < items.size(); slot++) input.setItem(slot, items.get(slot));
        var recipe = (net.minecraft.world.item.crafting.CraftingRecipe) server.getRecipeManager().byKey(Platform.key(path)).orElseThrow();
        if (!recipe.matches(input, level)) return net.minecraft.world.item.ItemStack.EMPTY;
        if (path.equals("trash_gold") && !recipe.getRemainingItems(input).get(5).is(net.minecraft.world.item.Items.BUCKET))
            throw new AssertionError("Trash promotion remainder");
        return recipe.assemble(input, server.registryAccess());''' if FORGE else
        '''var input = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, items);
        var recipe = (net.minecraft.world.item.crafting.CraftingRecipe) server.getRecipeManager().byKey(''' + ('net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, Platform.key(path))' if MODERN else 'Platform.key(path)') + ''').orElseThrow().value();
        if (!recipe.matches(input, level)) return net.minecraft.world.item.ItemStack.EMPTY;
        if (path.equals("trash_gold") && !recipe.getRemainingItems(input).get(5).is(net.minecraft.world.item.Items.BUCKET))
            throw new AssertionError("Trash promotion remainder");
        return recipe.assemble(input''' + ('' if MODERN else ', server.registryAccess()') + ''');''',
    "TEST_SPAWN_REASON": ", net.minecraft.world.entity.EntitySpawnReason.COMMAND" if MODERN else "",
    "COUNT": "Count" if FORGE else "count",
    "DATA": "soultech" if FORGE else "minecraft:custom_data",
    "OUTER": "tag" if FORGE else "components",
    "RESTORE": ('restored.getCompound("components").orElseThrow().getCompound("minecraft:custom_data").orElseThrow()'
                if MODERN else 'restored.getCompound("tag").getCompound("soultech")'
                if FORGE else 'restored.getCompound("components").getCompound("minecraft:custom_data")'),
    "RECIPE_KEY": (
    "net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, Platform.key(path))"
    if MODERN else "Platform.key(path)"
)})
generate_data(OUT / "resources", PORT)
generate_dynamic_data(ROOT, OUT, PORT, java, shared)
asset_version = "26.1" if PORT.endswith("26.1.2") else PORT.split("-", 1)[1]
lang = Path("assets/soultech/lang")
for source in (ROOT / "assets" / asset_version / lang).glob("*.json"):
    contents = json.loads(source.read_text(encoding="utf-8"))
    additional = ROOT / "src/lang" / source.name
    if additional.exists():
        contents.update(json.loads(additional.read_text(encoding="utf-8")))
    contents.update(names(source.stem))
    out = OUT / "resources" / lang / source.name
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(contents, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
