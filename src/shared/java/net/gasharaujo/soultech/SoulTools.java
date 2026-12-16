package net.gasharaujo.soultech;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class SoulTools {
    private static final EquipmentSlot[] ARMOR = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    static final Map<Item, Catalog.Gear> GEAR = new HashMap<>();
    static final Map<Item, Catalog.Gear> FRAMES = new HashMap<>();
    static final String BALANCE = "soultech_quarters";
    static final String ACCOUNT = "soultech_initialized";

    static GearState state(ItemStack stack) { return GearState.read(Platform.data(stack)); }

    static void save(ItemStack stack, GearState state) {
        Platform.save(stack, state.write(), state.motor, state.chamber);
    }

    static int balance(Player player) {
        var data = player.getPersistentData();
        if (!data.contains(ACCOUNT)) {
            data.putBoolean(ACCOUNT, true);
            data.putInt(BALANCE, Platform.startingQuarters());
        }
        return Platform.integer(data, BALANCE);
    }

    static void setBalance(Player player, int value) {
        player.getPersistentData().putBoolean(ACCOUNT, true);
        player.getPersistentData().putInt(BALANCE, value);
        if (player instanceof ServerPlayer serverPlayer) Platform.syncBalance(serverPlayer, value);
    }

    static void login(Player player) {
        if (player instanceof ServerPlayer serverPlayer) Platform.syncBalance(serverPlayer, balance(player));
    }

    private static String id(ItemStack stack) { return Platform.itemId(stack); }
    private static ItemStack item(String id) { return new ItemStack(Platform.item(id)); }

    private static void message(Player player, String key, Object... args) {
        Platform.message(player, Component.translatable("message.soultech." + key, args));
    }

    private static boolean owns(Player player, GearState state) {
        if (state.owner.isEmpty() || state.owner.equals(player.getStringUUID())) return true;
        message(player, "bound");
        return false;
    }

    private static boolean spend(Player player, GearState state, int cost) {
        if (cost == 0) return true;
        int balance = balance(player);
        if (balance < cost) {
            message(player, "insufficient", cost / 4.0);
            return false;
        }
        state.owner = player.getStringUUID();
        setBalance(player, balance - cost);
        return true;
    }

    private static void refund(Player player, GearState state, Catalog.Gear gear, int cost) {
        if (cost == 0) return;
        if (state.soulCost(gear) == 0) state.owner = "";
        setBalance(player, (int) Math.min(Integer.MAX_VALUE, (long) balance(player) + cost));
    }

    private static void give(Player player, ItemStack output) {
        player.getInventory().add(output);
        if (!output.isEmpty()) {
            ItemEntity entity = new ItemEntity(player.level(), player.getX(), player.getY() + .5, player.getZ(), output);
            entity.setDefaultPickUpDelay();
            player.level().addFreshEntity(entity);
        }
    }

    static boolean blockUse(Player player, Level level, BlockPos pos, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()) return false;
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        BlockState target = level.getBlockState(pos);
        if (target.is(Blocks.NETHERITE_BLOCK) && main.is(Platform.item("diamond_soul_workbench"))
                && off.is(Items.NETHER_STAR)) {
            if (!Platform.client(level) && level.setBlockAndUpdate(pos, Platform.block("netherite_soul_workbench").defaultBlockState())) {
                main.shrink(1);
                off.shrink(1);
            }
            return true;
        }

        int bench = Platform.benchTier(target.getBlock());
        boolean extractor = target.is(Platform.block("soul_extractor"));
        if (bench < 0 && !extractor) return false;
        if (Platform.client(level)) return true;
        Catalog.Gear gear = GEAR.get(main.getItem());
        if (extractor) {
            if (gear != null && off.isEmpty()) extract(player, main, gear);
            return true;
        }
        if (bench >= 3 && convert(player, main, off)) return true;
        if (gear != null) {
            modify(player, main, off, gear);
        } else {
            Catalog.Gear frame = FRAMES.get(main.getItem());
            Catalog.Motor motor = Catalog.Motor.byId(id(off));
            if (frame != null && motor != Catalog.Motor.NONE) {
                assemble(player, main, off, frame, motor);
            } else {
                message(player, "workbench");
            }
        }
        return true;
    }

    private static boolean convert(Player player, ItemStack main, ItemStack off) {
        String source = id(main);
        String result = switch (source) {
            case "speed_nether_star" -> "speed_soul";
            case "fortune_rabbit" -> "fortune_soul";
            case "netherite_motor" -> "soul_motor";
            default -> source.startsWith("netherite_") && source.endsWith("_frame")
                    ? "soul_" + source.substring("netherite_".length()) : "";
        };
        if (result.isEmpty()) return false;
        boolean upgrade = Catalog.soulUpgrade(result);
        if (upgrade ? !off.isEmpty() : !off.is(Items.NETHER_STAR) || off.getCount() < 16) {
            return false;
        }
        main.shrink(1);
        if (!upgrade) off.shrink(16);
        give(player, item(result));
        return true;
    }

    private static void assemble(Player player, ItemStack frame, ItemStack motorItem,
                                 Catalog.Gear gear, Catalog.Motor motor) {
        GearState state = new GearState();
        state.motor = motor;
        if (!spend(player, state, state.soulCost(gear))) return;
        ItemStack result = item(gear.id());
        save(result, state);
        frame.shrink(1);
        motorItem.shrink(1);
        give(player, result);
    }

    private static void modify(Player player, ItemStack tool, ItemStack off, Catalog.Gear gear) {
        GearState state = state(tool);
        if (!owns(player, state)) return;
        String part = id(off);
        if (off.isEmpty()) {
            if (!state.upgrades.isEmpty()) {
                String removed = state.upgrades.remove(state.upgrades.size() - 1);
                refund(player, state, gear, Catalog.soulUpgrade(removed) ? Catalog.SOUL : 0);
                save(tool, state);
                give(player, item(removed));
            } else if (state.chamber != 0) {
                String chamber = Catalog.CHAMBERS[state.chamber] + "_chamber";
                state.chamber = 0;
                save(tool, state);
                give(player, item(chamber));
            } else {
                message(player, "modify");
            }
            return;
        }
        Catalog.Motor motor = Catalog.Motor.byId(part);
        if (motor != Catalog.Motor.NONE && motor != state.motor) {
            replaceMotor(player, tool, off, gear, state, motor);
            return;
        }
        int chamber = 1;
        while (chamber < Catalog.CHAMBERS.length && !part.equals(Catalog.CHAMBERS[chamber] + "_chamber")) chamber++;
        if (chamber < Catalog.CHAMBERS.length) {
            if (state.chamber == chamber || state.upgrades.size() > chamber * 2) {
                message(player, "slots");
                return;
            }
            int old = state.chamber;
            state.chamber = chamber;
            off.shrink(1);
            save(tool, state);
            if (old != 0) give(player, item(Catalog.CHAMBERS[old] + "_chamber"));
            return;
        }
        if (Catalog.UPGRADES.contains(part)) {
            install(player, tool, off, gear, state, part);
        } else {
            message(player, "modify");
        }
    }

    private static void replaceMotor(Player player, ItemStack tool, ItemStack off, Catalog.Gear gear,
                                     GearState state, Catalog.Motor replacement) {
        if (replacement == Catalog.Motor.SOUL && state.upgrades.stream().anyMatch(Catalog::soulUpgrade)) {
            message(player, "soul_parts");
            return;
        }
        if (replacement != Catalog.Motor.SOUL && state.upgrades.contains("multiply_iron")) {
            message(player, "full_soul");
            return;
        }
        if (replacement == Catalog.Motor.SOUL && !spend(player, state, gear.soulCost())) return;
        Catalog.Motor previous = state.motor;
        state.motor = replacement;
        state.charge = 0;
        state.pending = 0;
        state.crankReady = 0;
        if (previous == Catalog.Motor.SOUL) refund(player, state, gear, gear.soulCost());
        off.shrink(1);
        save(tool, state);
        if (previous != Catalog.Motor.NONE) give(player, item(previous.id));
    }

    private static void install(Player player, ItemStack tool, ItemStack off, Catalog.Gear gear, GearState state, String id) {
        if (state.upgrades.size() >= state.chamber * 2 || id.equals("fortune_lapis") && state.count(id) >= 4) {
            message(player, "slots");
            return;
        }
        if (id.equals("multiply_iron") && !state.fullSoul(gear)) {
            message(player, "full_soul");
            return;
        }
        if (Catalog.soulUpgrade(id)) {
            if (gear.soul() || state.motor == Catalog.Motor.SOUL || state.upgrades.contains(id)) {
                message(player, "soul_parts");
                return;
            }
            if (!spend(player, state, Catalog.SOUL)) return;
        }
        state.upgrades.add(id);
        off.shrink(1);
        save(tool, state);
    }

    private static void extract(Player player, ItemStack tool, Catalog.Gear gear) {
        GearState state = state(tool);
        if (!owns(player, state)) return;
        int returned = state.soulCost(gear);
        if (returned == 0) {
            message(player, "empty_extractor");
            return;
        }
        tool.shrink(1);
        setBalance(player, (int) Math.min(Integer.MAX_VALUE, (long) balance(player) + returned));
        give(player, item(gear.frame()));
        if (state.motor != Catalog.Motor.NONE) give(player, item(state.motor.id));
        if (state.chamber != 0) give(player, item(Catalog.CHAMBERS[state.chamber] + "_chamber"));
        for (String upgrade : state.upgrades) give(player, item(upgrade));
    }

    static boolean recharge(Player player, Level level, InteractionHand hand) {
        if (!player.isShiftKeyDown()) return false;
        ItemStack tool = player.getItemInHand(hand);
        GearState state = state(tool);
        if (!GEAR.containsKey(tool.getItem()) || state.motor == Catalog.Motor.NONE || state.motor == Catalog.Motor.SOUL) {
            return false;
        }
        if (Platform.client(level)) return true;
        if (!owns(player, state)) return true;
        long tick = level.getGameTime();
        if (state.process(tick)) save(tool, state);
        if (state.motor.crank()) {
            if (state.recharge(tick)) save(tool, state);
            return true;
        }
        if (state.motor.coal()) {
            ItemStack fuel = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            if (!fuel.is(Items.COAL) && !fuel.is(Items.CHARCOAL)) {
                fuel = ItemStack.EMPTY;
                for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                    ItemStack candidate = player.getInventory().getItem(slot);
                    if (candidate.is(Items.COAL) || candidate.is(Items.CHARCOAL)) {
                        fuel = candidate;
                        break;
                    }
                }
            }
            if (fuel.isEmpty()) {
                message(player, "coal");
            } else if (state.recharge(tick)) {
                if (!player.getAbilities().instabuild) fuel.shrink(1);
                save(tool, state);
            }
            return true;
        }
        if (state.motor.lava()) {
            Vec3 start = player.getEyePosition();
            Vec3 end = start.add(player.getLookAngle().scale(Platform.reach(player)));
            BlockHitResult hit = level.clip(new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player));
            BlockPos pos = hit.getBlockPos();
            if (hit.getType() == HitResult.Type.BLOCK && level.getBlockState(pos).is(Blocks.LAVA)
                    && level.getFluidState(pos).isSource() && level.mayInteract(player, pos)) {
                if (state.recharge(tick) && (player.getAbilities().instabuild || level.removeBlock(pos, false))) {
                    save(tool, state);
                }
            } else {
                message(player, "lava");
            }
        }
        return true;
    }

    static void tick(Player player) {
        Level level = player.level();
        if (!Platform.client(level)) {
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                if (GEAR.containsKey(stack.getItem())) {
                    GearState state = state(stack);
                    if (state.process(level.getGameTime())) save(stack, state);
                }
            }
            for (EquipmentSlot slot : ARMOR) {
                ItemStack stack = player.getItemBySlot(slot);
                if (GEAR.containsKey(stack.getItem())) {
                    GearState state = state(stack);
                    if (state.process(level.getGameTime())) save(stack, state);
                }
            }
            ItemStack off = player.getOffhandItem();
            if (GEAR.containsKey(off.getItem())) {
                GearState state = state(off);
                if (state.process(level.getGameTime())) save(off, state);
            }
        }
        Platform.updateAttackSpeed(player, attackSpeed(player));
    }

    static boolean mineable(BlockState block) {
        return block.is(BlockTags.MINEABLE_WITH_PICKAXE) || block.is(BlockTags.MINEABLE_WITH_AXE)
                || block.is(BlockTags.MINEABLE_WITH_SHOVEL) || block.is(BlockTags.MINEABLE_WITH_HOE);
    }

    static float miningSpeed(ItemStack stack, BlockState block) {
        Catalog.Gear gear = GEAR.get(stack.getItem());
        if (gear == null || !gear.drill() || !mineable(block)) return 1;
        GearState state = state(stack);
        if (!state.powered()) return 1;
        return (float) (Catalog.MINING_SPEED[gear.tier()] * (1 + state.speedBonus(true) * (gear.soul() ? 2 : 1)));
    }

    static boolean correctTool(ItemStack stack, BlockState block) {
        Catalog.Gear gear = GEAR.get(stack.getItem());
        return gear != null && gear.drill() && state(stack).powered() && Platform.correctTier(gear.tier(), block);
    }

    static float capBreakSpeed(Player player, BlockState block, BlockPos pos, float speed) {
        ItemStack stack = player.getMainHandItem();
        Catalog.Gear gear = GEAR.get(stack.getItem());
        if (gear == null || !gear.drill()) return speed;
        if (!state(stack).powered()) return 0;
        if (pos == null || state(stack).count("speed_stone") == 0) return speed;
        float hardness = block.getDestroySpeed(player.level(), pos);
        return hardness > 0 ? Math.min(speed, hardness * (correctTool(stack, block) ? 29 : 99)) : speed;
    }

    static boolean consume(ItemStack stack) {
        GearState state = state(stack);
        if (!state.use()) return false;
        save(stack, state);
        return true;
    }

    static void modifyLoot(ItemStack tool, List<ItemStack> drops, net.minecraft.util.RandomSource random) {
        Catalog.Gear gear = GEAR.get(tool.getItem());
        if (gear == null || gear.armor()) return;
        GearState state = state(tool);
        if (state.motor == Catalog.Motor.NONE) return;
        int multiplier = 1 << (int) state.count("multiply_iron");
        int rolls = 1 + (int) state.count("fortune_rabbit") + (int) state.count("fortune_soul");
        if (state.count("fortune_soul") > 0) rolls += state.charge / 128;
        long improvedFortune = state.count("fortune_rabbit") + state.count("fortune_soul");
        double chance = .20 * (state.count("fortune_lapis") + improvedFortune) * (gear.soul() ? 2 : 1);
        if (chance == 0 && multiplier == 1) return;
        List<ItemStack> extras = new ArrayList<>();
        for (ItemStack drop : drops) {
            int bonus = 0;
            for (int roll = 0; roll < rolls; roll++) if (random.nextDouble() < chance) bonus++;
            int count = drop.getCount() * (multiplier * (1 + bonus) - 1);
            while (count > 0) {
                int added = Math.min(count, drop.getMaxStackSize());
                ItemStack extra = drop.copy();
                extra.setCount(added);
                extras.add(extra);
                count -= added;
            }
        }
        drops.addAll(extras);
    }

    static Double attackSpeed(Player player) {
        ItemStack main = player.getMainHandItem();
        Catalog.Gear gear = GEAR.get(main.getItem());
        if (gear == null || gear.armor() || gear.drill()) return null;
        GearState state = state(main);
        if (!state.powered()) return 4.0;
        ItemStack off = player.getOffhandItem();
        Catalog.Gear second = GEAR.get(off.getItem());
        GearState other = state(off);
        boolean dual = gear.claws() && second != null && second.claws() && other.powered();
        if (state.count("speed_soul") > 0 || gear.claws() && gear.soul()
                || dual && (second.soul() || other.count("speed_soul") > 0)) return 1024.0;
        double base = gear.claws() ? (dual ? 3.2 : 2.4) : Catalog.AXE_SPEED[gear.tier()] * .7;
        double bonus = state.speedBonus(false);
        if (dual) bonus = (bonus + other.speedBonus(false)) * (gear.soul() && second.soul() ? 1 : .6);
        return base * (1 + bonus);
    }

    static double damage(Catalog.Gear gear) {
        if (gear.claws()) return Catalog.SWORD_DAMAGE[gear.tier()];
        if (!gear.armor() && !gear.drill()) return Catalog.AXE_DAMAGE[gear.tier()] * 1.5;
        return 1;
    }

    static boolean attack(Player player, net.minecraft.world.entity.Entity target) {
        ItemStack main = player.getMainHandItem();
        Catalog.Gear gear = GEAR.get(main.getItem());
        if (gear == null || gear.armor() || gear.drill()) return false;
        GearState state = state(main);
        if (!state.powered()) {
            if (!Platform.client(player.level())) message(player, "empty_motor");
            return true;
        }
        if (Platform.client(player.level())) return false;
        Platform.updateAttackSpeed(player, attackSpeed(player));
        if (gear.soul() && !gear.claws() && target instanceof LivingEntity living && target.isAttackable()) {
            float strength = player.getAttackStrengthScale(.5f);
            float amount = (float) (damage(gear) * (.2 + .8 * strength * strength));
            Platform.trueDamage(player, living, amount);
            player.resetAttackStrengthTicker();
            return true;
        }
        return false;
    }

    static void weaponHit(Player player) {
        ItemStack main = player.getMainHandItem();
        Catalog.Gear gear = GEAR.get(main.getItem());
        if (gear == null || gear.armor() || gear.drill()) return;
        consume(main);
        ItemStack off = player.getOffhandItem();
        Catalog.Gear other = GEAR.get(off.getItem());
        if (gear.claws() && other != null && other.claws()) consume(off);
    }

    static void addMobLoot(LivingEntity victim, Player attacker, java.util.Collection<ItemEntity> drops) {
        ItemStack tool = attacker.getMainHandItem();
        Catalog.Gear gear = GEAR.get(tool.getItem());
        if (gear == null || gear.drill() || gear.armor() || !state(tool).powered() || drops.isEmpty()) return;
        List<ItemStack> stacks = new ArrayList<>();
        for (ItemEntity drop : drops) stacks.add(drop.getItem());
        int original = stacks.size();
        modifyLoot(tool, stacks, victim.getRandom());
        for (int i = original; i < stacks.size(); i++) {
            var drop = new ItemEntity(victim.level(), victim.getX(), victim.getY(), victim.getZ(), stacks.get(i));
            drop.setDefaultPickUpDelay();
            drops.add(drop);
        }
    }

    static float absorb(LivingEntity entity, float amount) {
        int soul = 0;
        for (EquipmentSlot slot : ARMOR) {
            ItemStack stack = entity.getItemBySlot(slot);
            Catalog.Gear gear = GEAR.get(stack.getItem());
            if (gear != null && gear.armor() && consume(stack) && gear.soul()) soul++;
        }
        return amount * (1 - soul * .125f);
    }

    static List<Component> tooltip(ItemStack stack) {
        if (!GEAR.containsKey(stack.getItem())) return List.of();
        GearState state = state(stack);
        List<Component> lines = new ArrayList<>();
        if (state.motor == Catalog.Motor.NONE) {
            lines.add(Component.translatable("message.soultech.no_motor"));
        } else {
            lines.add(Component.translatable("tooltip.soultech.motor", item(state.motor.id).getHoverName()));
            lines.add(state.motor == Catalog.Motor.SOUL ? Component.translatable("tooltip.soultech.infinite")
                    : Component.translatable("tooltip.soultech.energy", state.charge / 2.0, state.motor.capacity, state.pending / 2.0));
        }
        lines.add(Component.translatable("tooltip.soultech.slots", state.upgrades.size(), state.chamber * 2));
        for (String upgrade : state.upgrades) lines.add(item(upgrade).getHoverName());
        return lines;
    }

    private SoulTools() {}
}
