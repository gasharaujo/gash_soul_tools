package net.gasharaujo.soultech;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class UpgradeLoot {
    private static final ThreadLocal<Boolean> RECOMPUTING = ThreadLocal.withInitial(() -> false);
    private static final Map<Player, Map<BlockPos, ProtectedDrop>> PROTECTED = new WeakHashMap<>();
    private record ProtectedDrop(ServerLevel level, BlockPos pos, BlockState block, long time,
                                 ItemStack tool, List<ItemStack> drops, boolean fortuneApplied) {}

    private static final Map<Player, LootingCharge> LOOTING = new WeakHashMap<>();
    private record LootingCharge(long time, int bonus) {}

    static final Map<String, String> HEADS = Map.of("skeleton", "skeleton_skull", "wither_skeleton", "wither_skeleton_skull",
            "zombie", "zombie_head", "creeper", "creeper_head", "piglin", "piglin_head", "ender_dragon", "dragon_head", "player", "player_head");
    static final Map<String, String> SPECIAL = Map.ofEntries(Map.entry("ghast", "ghast_tear"), Map.entry("blaze", "blaze_rod"),
            Map.entry("breeze", "breeze_rod"), Map.entry("enderman", "ender_pearl"), Map.entry("slime", "slime_ball"),
            Map.entry("magma_cube", "magma_cream"), Map.entry("shulker", "shulker_shell"), Map.entry("guardian", "prismarine_shard"),
            Map.entry("elder_guardian", "prismarine_crystals"), Map.entry("phantom", "phantom_membrane"));

    static boolean recomputing() { return RECOMPUTING.get(); }

    public static void chest(Player player, List<ItemStack> drops) {
        double multiplier = UpgradeEffects.chestMultiplier(player);
        if (multiplier <= 1) return;
        List<ItemStack> extras = new ArrayList<>();
        for (ItemStack stack : drops) append(extras, stack, (long) (stack.getCount() * (multiplier - 1)));
        drops.addAll(extras);
    }

    static int fortuneLevel(GearState state) {
        if (state.soul("multiply") || (state.soul("fortune") && state.motor == Catalog.Motor.SOUL)) return 255;
        int level = (int) state.amount("fortune", 1) * (state.gear != null && state.gear.soul() ? 2 : 1);
        if (state.soul("fortune")) {
            int drained = (int) (state.charge / 2.0 * state.parameter("fortune", "cost_fraction", .5));
            level += (int) (drained / Math.max(1, state.parameter("fortune", "uses_per_level", 50)));
        }
        return Math.min(255, level);
    }

    private static int fortune(ItemStack tool, GearState state) {
        int level = fortuneLevel(state);
        if (state.soul("multiply")) return level;
        if (state.soul("fortune") && state.motor != Catalog.Motor.SOUL) {
            int drained = (int) (state.charge / 2.0 * state.parameter("fortune", "cost_fraction", .5));
            if (drained > 0 && state.spend(drained)) {
                SoulTools.save(tool, state);
            }
        }
        return Math.min(255, level);
    }

    static void resetLooting(Player player) { LOOTING.remove(player); }

    public static int looting(Player player) {
        ItemStack tool = player.getMainHandItem();
        GearState state = SoulTools.state(tool);
        if (Platform.client(player.level()) || state.gear == null || state.gear.drill() || state.gear.armor() || !state.powered()) return 0;
        long time = player.level().getGameTime();
        LootingCharge previous = LOOTING.get(player);
        if (previous != null && previous.time == time) return previous.bonus;
        double bonus = fortune(tool, state);
        ItemStack offhand = player.getOffhandItem();
        GearState off = SoulTools.state(offhand);
        if (UpgradeEffects.dualWeapon(state, off)) {
            double other = fortune(offhand, off);
            if (state.soul("multiply") || off.soul("multiply")) bonus = 255;
            else bonus = GearState.stacks("fortune") ? (bonus + other) * (state.gear.soul() && off.gear.soul() ? 1 : .6) : Math.max(bonus, other);
        }
        int combined = Math.min(255, (int) bonus);
        LOOTING.put(player, new LootingCharge(time, combined));
        return combined;
    }

    static boolean preventDroplessBreak(Player player, BlockPos pos) {
        var previews = PROTECTED.computeIfAbsent(player, ignored -> new HashMap<>());
        previews.entrySet().removeIf(entry -> entry.getValue().time != player.level().getGameTime());
        previews.remove(pos);
        ItemStack tool = player.getMainHandItem();
        GearState state = SoulTools.state(tool);
        if (player.isCreative() || state.gear == null || !state.gear.drill() || !state.has("dropless_protection")
                || !(player.level() instanceof ServerLevel level)) return false;
        BlockState block = level.getBlockState(pos);
        if (!block.canHarvestBlock(level, pos, player)) return true;
        BlockEntity blockEntity = level.getBlockEntity(pos);
        boolean silk = state.has("silk_touch") && UpgradeEffects.enabled(player, "silk_touch", true);
        List<ItemStack> drops = rollDrops(level, pos, block, blockEntity, player, tool, false, 0);
        boolean smelterOnly = smelterOnly(level, state, drops);
        boolean fortuneApplied = !silk && !smelterOnly;
        int fortune = fortuneApplied ? fortuneLevel(state) : 0;
        drops = blockRolls(level, pos, block, blockEntity, player, tool, state, drops, silk, fortune, smelterOnly);
        if (drops.stream().allMatch(ItemStack::isEmpty)) return true;
        previews.put(pos.immutable(), new ProtectedDrop(level, pos.immutable(), block, level.getGameTime(), tool, drops, fortuneApplied));
        return false;
    }

    private static List<ItemStack> rollDrops(ServerLevel level, BlockPos pos, BlockState block, BlockEntity blockEntity,
                                             Player player, ItemStack tool, boolean silk, int fortune) {
        RECOMPUTING.set(true);
        try {
            var enchanted = LootPlatform.enchantedTool(level, tool, block, silk, fortune);
            return new ArrayList<>(net.minecraft.world.level.block.Block.getDrops(block, level, pos, blockEntity, player, enchanted));
        } finally { RECOMPUTING.remove(); }
    }

    static List<ItemStack> block(ServerLevel level, BlockPos pos, BlockState block, BlockEntity blockEntity,
                                 Player player, ItemStack tool, List<ItemStack> original) {
        return block(level, pos, block, blockEntity, player, tool, tool, original);
    }

    static List<ItemStack> block(ServerLevel level, BlockPos pos, BlockState block, BlockEntity blockEntity,
                                 Player player, ItemStack tool, ItemStack beforeUse, List<ItemStack> original) {
        if (RECOMPUTING.get()) return original;
        GearState state = SoulTools.state(tool);
        GearState before = SoulTools.state(beforeUse);
        boolean usedPowered = state.gear != null && state.gear.equals(before.gear) && state.motor == before.motor && before.powered();
        if (state.gear != null && state.gear.drill() && (state.powered() || usedPowered)) {
            boolean silk = state.has("silk_touch") && UpgradeEffects.enabled(player, "silk_touch", true);
            var previews = PROTECTED.get(player);
            ProtectedDrop protectedDrop = previews == null ? null : previews.remove(pos);
            boolean preview = protectedDrop != null && protectedDrop.level == level && protectedDrop.pos.equals(pos)
                    && protectedDrop.block.equals(block) && protectedDrop.time == level.getGameTime() && protectedDrop.tool == tool;
            if (preview) {
                // Dropless Protection already sampled the entire break. Charge it just once.
                if (protectedDrop.fortuneApplied) fortune(tool, state);
                original = protectedDrop.drops;
            } else {
                boolean smelterOnly = smelterOnly(level, state, original);
                int fortune = silk || smelterOnly ? 0 : fortune(tool, state);
                original = blockRolls(level, pos, block, blockEntity, player, tool, state, original, silk, fortune, smelterOnly);
            }
            toolLoot(level, player, tool, original, true);
        }
        List<ItemStack> finalDrops = original;
        AddonRegistry.dispatch(player, tool, (effect, context) -> effect.loot(context, finalDrops));
        filters(player, tool, original, usedPowered);
        return original;
    }

    private static boolean smelterOnly(ServerLevel level, GearState state, List<ItemStack> drops) {
        return state.has("smelter") && !state.soul("smelter")
                && drops.stream().anyMatch(drop -> !LootPlatform.smelt(level, drop).isEmpty());
    }

    private static List<ItemStack> blockRolls(ServerLevel level, BlockPos pos, BlockState block, BlockEntity blockEntity,
                                              Player player, ItemStack tool, GearState state, List<ItemStack> first,
                                              boolean silk, int fortune, boolean smelterOnly) {
        boolean forceSilk = silk && state.soul("silk_touch") && block.getDestroySpeed(level, pos) >= 0
                && block.getBlock().asItem() != Items.AIR;
        int extra = smelterOnly ? 0 : (int) state.amount("multiply", 1);
        List<ItemStack> combined = new ArrayList<>();
        for (int roll = 0; roll <= extra; roll++) {
            if (forceSilk) combined.add(new ItemStack(block.getBlock()));
            else if (roll == 0 && !silk && fortune == 0 && !LootPlatform.cluster(block)) combined.addAll(first);
            else combined.addAll(rollDrops(level, pos, block, blockEntity, player, tool, silk, fortune));
            boon(state, block, level, pos, combined);
        }
        return combined;
    }

    private static void boon(GearState state, BlockState block, ServerLevel level, BlockPos pos, List<ItemStack> drops) {
        double chance = state.amount("boon_of_stone", .02) * (state.gear.soul() ? 2 : 1);
        if (chance == 0 || !state.soul("boon_of_stone") && level.getRandom().nextDouble() >= chance) return;
        var ores = BoonWeights.ores(level, pos, block);
        if (ores.isEmpty()) return;
        double roll = level.getRandom().nextDouble() * ores.stream().mapToDouble(BoonWeights.Ore::weight).sum();
        for (var ore : ores) {
            roll -= ore.weight();
            if (roll >= 0) continue;
            drops.add(new ItemStack(ore.item()));
            return;
        }
    }

    private static void toolLoot(ServerLevel level, Player player, ItemStack tool, List<ItemStack> drops, boolean block) {
        GearState state = SoulTools.state(tool);
        ItemStack smeltingTool = tool;
        GearState smeltingState = state;
        GearState off = SoulTools.state(player.getOffhandItem());
        if (!block && UpgradeEffects.dualWeapon(state, off) && off.has("smelter") && (!state.has("smelter") || off.soul("smelter"))) {
            smeltingTool = player.getOffhandItem();
            smeltingState = off;
        }
        if (smeltingState.has("smelter")) {
            boolean upgraded = false;
            List<ItemStack> smelted = new ArrayList<>();
            for (ItemStack stack : drops) {
                ItemStack result = LootPlatform.smelt(level, stack);
                if (result.isEmpty()) smelted.add(stack);
                else {
                    if (!upgraded && !smeltingState.spend((int) Math.ceil(smeltingState.parameter("smelter", "cost", 1)))) { smelted.add(stack); continue; }
                    upgraded = true;
                    append(smelted, result, (long) result.getCount() * stack.getCount());
                }
            }
            if (upgraded) {
                SoulTools.save(smeltingTool, smeltingState);
                drops.clear();
                drops.addAll(smelted);
            }
        }
    }

    // The death loot consumer is still capturing drops here, including kills redirected by Essence Books.
    public static void rerollMob(net.minecraft.world.level.storage.loot.LootTable table,
                                 net.minecraft.world.level.storage.loot.LootParams params,
                                 LivingEntity victim, Player player, java.util.function.Consumer<ItemStack> output) {
        if (victim instanceof Player || victim.captureDrops() == null || !poweredWeapon(SoulTools.state(player.getMainHandItem()))) return;
        int extra = extraRolls(player);
        for (int i = 0; i < extra; i++) table.getRandomItems(params).forEach(output);
    }

    private static boolean poweredWeapon(GearState state) {
        return state.gear != null && !state.gear.armor() && !state.gear.drill() && state.powered();
    }

    private static int extraRolls(Player player) {
        double amount = UpgradeEffects.weaponAmount(player, "multiply", 1);
        int count = (int) amount;
        return amount > count && player.getRandom().nextDouble() < amount - count ? count + 1 : count;
    }

    static void mob(LivingEntity victim, Player player, ItemStack tool, Collection<ItemEntity> entities) {
        if (!(victim.level() instanceof ServerLevel level)) return;
        List<ItemStack> drops = new ArrayList<>();
        for (ItemEntity entity : entities) drops.add(entity.getItem());
        GearState state = SoulTools.state(tool);
        if (poweredWeapon(state)) {
            double beheading = UpgradeEffects.weaponAmount(player, "beheading", .2);
            String type = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).getPath();
            boolean soul = UpgradeEffects.weaponSoul(player, "beheading");
            boolean witherStar = victim instanceof net.minecraft.world.entity.boss.wither.WitherBoss
                    && drops.stream().anyMatch(stack -> stack.is(Items.NETHER_STAR));
            int extra = extraRolls(player);
            for (int roll = 0; roll <= extra; roll++) {
                if (beheading > 0 && victim.getRandom().nextDouble() < beheading) {
                    ItemStack head = beheadingHead(victim);
                    if (!head.isEmpty() && (roll > 0 || drops.stream().noneMatch(drop -> drop.is(head.getItem())))) drops.add(head);
                }
                if (soul && SPECIAL.containsKey(type)) drops.add(new ItemStack(Platform.vanillaItem(SPECIAL.get(type))));
                // Vanilla spawns this guaranteed drop outside the Wither's empty loot table.
                if (roll > 0 && witherStar) drops.add(new ItemStack(Items.NETHER_STAR));
            }
            toolLoot(level, player, tool, drops, false);
        }
        AddonRegistry.dispatch(player, tool, (effect, context) -> effect.loot(context, drops));
        filters(player, tool, drops, false);
        updateEntities(level, victim.getX(), victim.getY(), victim.getZ(), entities, drops);
    }

    static ItemStack beheadingHead(LivingEntity victim) {
        var entityId = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType());
        String mob = entityId.getPath();
        String vanilla = HEADS.get(mob);
        if (vanilla != null && entityId.getNamespace().equals("minecraft")) return LootPlatform.head(victim, vanilla);
        // Heads has variant-specific skulls (sheep color, cats, axolotls, and others).
        try {
            Class<?> types = Class.forName("com.mrbysco.heads.registry.HeadTypes");
            Object match = types.getMethod("getMatchingHead", LivingEntity.class).invoke(null, victim);
            if (match != null && types.getMethod("getHeadItem").invoke(match) instanceof net.minecraft.world.item.Item item) {
                return new ItemStack(item);
            }
        } catch (ReflectiveOperationException | LinkageError ignored) { }
        return BuiltInRegistries.ITEM.entrySet().stream().filter(entry -> {
            var id = BuiltInRegistries.ITEM.getKey(entry.getValue());
            return id.getPath().equals(mob + "_head") || id.getPath().equals(mob + "_skull")
                    || id.getPath().equals("head/" + mob) || id.getPath().equals("skull/" + mob)
                    || id.getPath().equals("head_" + mob) || id.getPath().equals("skull_" + mob)
                    || id.getPath().equals("heads/" + mob) || id.getPath().equals("skulls/" + mob);
        }).sorted(java.util.Comparator.comparing(entry -> !BuiltInRegistries.ITEM.getKey(entry.getValue()).getNamespace().equals(entityId.getNamespace())))
                .findFirst().map(entry -> new ItemStack(entry.getValue())).orElse(ItemStack.EMPTY);
    }

    static void updateEntities(ServerLevel level, double x, double y, double z, Collection<ItemEntity> entities, List<ItemStack> drops) {
        Set<ItemStack> retained = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        retained.addAll(drops);
        entities.removeIf(entity -> !retained.contains(entity.getItem()) || entity.getItem().isEmpty());
        Set<ItemStack> existing = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        entities.forEach(entity -> existing.add(entity.getItem()));
        for (ItemStack drop : drops) if (!drop.isEmpty() && !existing.contains(drop)) {
            var entity = new ItemEntity(level, x, y, z, drop);
            entity.setDefaultPickUpDelay();
            entities.add(entity);
        }
    }

    private static void append(List<ItemStack> drops, ItemStack template, long count) {
        while (count > 0) {
            ItemStack copy = template.copy();
            int added = (int) Math.min(count, template.getMaxStackSize());
            copy.setCount(added);
            count -= added;
            drops.add(copy);
        }
    }

    private static List<ItemStack> relevant(Player player, ItemStack tool, boolean usedPowered) {
        List<ItemStack> parts = new ArrayList<>();
        if (SoulTools.assembled(tool) && (SoulTools.state(tool).powered() || usedPowered)) parts.add(tool);
        ItemStack offhand = player.getOffhandItem();
        if (offhand != tool && SoulTools.assembled(offhand) && SoulTools.state(offhand).powered()) parts.add(offhand);
        for (var slot : UpgradeEffects.ARMOR) {
            ItemStack stack = player.getItemBySlot(slot);
            if (SoulTools.assembled(stack) && SoulTools.state(stack).powered()) parts.add(stack);
        }
        return parts;
    }

    private static void filters(Player player, ItemStack tool, List<ItemStack> drops, boolean usedPowered) {
        if (!UpgradeEffects.enabled(player, "trash", true)) return;
        List<ItemStack> parts = relevant(player, tool, usedPowered);
        for (ItemStack part : parts) {
            GearState state = SoulTools.state(part);
            if (!state.has("trash")) continue;
            Set<String> blacklist = new java.util.HashSet<>();
            state.trashFilters.values().forEach(value -> blacklist.addAll(List.of(value.split(","))));
            if (blacklist.isEmpty()) continue;
            int removed = 0;
            for (var iterator = drops.iterator(); iterator.hasNext();) {
                ItemStack drop = iterator.next();
                if (blacklist.contains(BuiltInRegistries.ITEM.getKey(drop.getItem()).toString())) {
                    removed += drop.getCount();
                    iterator.remove();
                }
            }
            if (removed > 0 && state.soul("trash") && state.restore((int) (removed * state.soulValue("trash", 4)))) SoulTools.save(part, state);
        }
        if (!UpgradeEffects.enabled(player, "magnet", true)) return;
        GearState magnet = null;
        boolean remote = UpgradeEffects.enabled(player, "magnet_target", true);
        for (ItemStack part : parts) {
            GearState state = SoulTools.state(part);
            if (!state.has("magnet")) continue;
            if (magnet == null) magnet = state;
            if (remote && state.soul("magnet") && !state.magnetTarget.isEmpty()) { magnet = state; break; }
        }
        if (magnet != null) {
            for (ItemStack drop : drops) {
                if (remote && magnet.soul("magnet")) LootPlatform.sendToTarget(player, magnet, drop);
                if (!drop.isEmpty()) player.getInventory().add(drop);
            }
            drops.removeIf(ItemStack::isEmpty);
        }
    }

    static boolean bindMagnet(Player player, ItemStack tool, BlockPos pos) {
        GearState state = SoulTools.state(tool);
        if (state.gear == null || !state.soul("magnet") || !state.powered() || !SoulTools.owns(player, state)
                || !LootPlatform.hasContainer(player.level(), pos)) return false;
        state.magnetTarget = LootPlatform.dimension(player.level()) + ";" + pos.getX() + ";" + pos.getY() + ";" + pos.getZ();
        SoulTools.save(tool, state);
        Platform.message(player, net.minecraft.network.chat.Component.translatable("message.soultech.magnet_target", pos.toShortString()));
        return true;
    }

    private UpgradeLoot() {}
}
