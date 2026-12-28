package net.gasharaujo.soultech;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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

public final class SoulTools {
    private static final EquipmentSlot[] ARMOR = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    public static final Map<Item, Catalog.Gear> FRAMES = new HashMap<>();
    public static final String BALANCE = "soultech_quarters";
    public static final String ACCOUNT = "soultech_initialized";
    private static final String RESERVED_OWNER = "reserved_soul_owner";
    private static final String RESERVED_QUARTERS = "reserved_soul_quarters";
    private static final String RESERVED_CONVERSION = "reserved_soul_conversion";
    private static final String RESERVED_STARS = "reserved_stars";
    private static final String RESERVED_ORIGIN = "reserved_origin";
    static final String TRASH_FILTER = "trash_filter";
    private static final int STARS_PER_CONVERSION = 16;
    private static final int STARS_PER_UPGRADE = 4;

    public static boolean assembled(ItemStack stack) { return stack.is(Platform.item(Catalog.ASSEMBLED)); }

    public static Catalog.Gear gear(ItemStack stack) { return assembled(stack) ? state(stack).gear : null; }

    public static ItemStack make(Catalog.Gear gear, Catalog.Motor motor) {
        GearState state = new GearState();
        state.gear = gear;
        state.motor = motor;
        ItemStack stack = item(Catalog.ASSEMBLED);
        save(stack, state);
        return stack;
    }

    public static GearState state(ItemStack stack) { return GearState.read(Platform.data(stack)); }

    public static void save(ItemStack stack, GearState state) {
        Platform.save(stack, state);
    }

    public static int balance(Player player) {
        var data = player.getPersistentData();
        if (!data.contains(ACCOUNT)) {
            data.putBoolean(ACCOUNT, true);
            data.putInt(BALANCE, Platform.startingQuarters());
        }
        return Platform.integer(data, BALANCE);
    }

    public static void setBalance(Player player, int value) {
        player.getPersistentData().putBoolean(ACCOUNT, true);
        player.getPersistentData().putInt(BALANCE, value);
        if (player instanceof ServerPlayer serverPlayer) Platform.syncBalance(serverPlayer, value);
    }

    public static void login(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            Platform.syncBalance(serverPlayer, balance(player));
            Platform.syncAddons(serverPlayer);
            Platform.syncControls(serverPlayer);
        }
    }

    public static String id(ItemStack stack) {
        String id = Platform.itemId(stack);
        if (id.equals("addon_upgrade") || id.equals("addon_part")) return Platform.string(Platform.data(stack), "addon_id");
        return id;
    }

    static ItemStack item(String id) {
        if (!id.contains(":")) return new ItemStack(Platform.item(UpgradeCatalog.canonical(id)));
        var stack = new ItemStack(Platform.item(AddonRegistry.part(id) != null ? "addon_part" : "addon_upgrade"));
        var data = new CompoundTag();
        data.putString("addon_id", id);
        Platform.writeData(stack, data);
        return stack;
    }

    private static AddonRegistry.Part addonPart(ItemStack stack, String kind) {
        var part = AddonRegistry.part(id(stack));
        return part != null && part.kind().equals(kind) ? part : null;
    }

    private static Catalog.Gear frame(ItemStack stack) {
        var part = addonPart(stack, "frame");
        return part == null ? FRAMES.get(stack.getItem()) : Catalog.gear(part.base());
    }

    private static Catalog.Motor motor(ItemStack stack) {
        var part = addonPart(stack, "motor");
        return Catalog.Motor.byId(part == null ? id(stack) : part.base());
    }

    private static String variant(ItemStack stack, String kind) {
        var part = addonPart(stack, kind);
        return part == null ? "" : part.id();
    }

    private static void message(Player player, String key, Object... args) {
        Platform.message(player, Component.translatable("message.soultech." + key, args));
    }

    static boolean owns(Player player, GearState state) {
        if (state.owner.isEmpty() || state.owner.equals(player.getStringUUID())) return true;
        message(player, "bound");
        return false;
    }

    private static int conversionCost(String partId) {
        if (partId.equals(Catalog.Motor.SOUL.id) || Catalog.soulUpgrade(partId)) return 1;
        if (partId.equals("soul_chamber")) return Catalog.SOUL;
        if (!partId.endsWith("_frame")) return 0;
        Catalog.Gear gear = Catalog.gear(partId.substring(0, partId.length() - "_frame".length()));
        return gear != null && gear.soul() ? gear.soulCost() : 0;
    }

    private static String precursor(String partId) {
        return switch (partId) {
            default -> Catalog.soulUpgrade(partId) ? UpgradeCatalog.precursor(partId)
                    : partId.startsWith("soul_") ? "netherite_" + partId.substring("soul_".length()) : partId;
        };
    }

    public static int reservedSoul(ItemStack part) {
        String id = id(part);
        var data = Platform.data(part);
        if (Platform.string(data, RESERVED_OWNER).isEmpty()) return 0;
        int recordedCredit = Platform.integer(data, RESERVED_QUARTERS) == Catalog.SOUL ? Catalog.SOUL : 1;
        if (id.contains(":") && Platform.integer(data, RESERVED_QUARTERS) > 0) return recordedCredit;
        if (id.equals(Catalog.Motor.SOUL.id) || Catalog.soulUpgrade(id)) return recordedCredit;
        return conversionCost(id);
    }

    public static int reservedStars(ItemStack part) {
        if (!converted(part)) return 0;
        var data = Platform.data(part);
        if (data.contains(RESERVED_STARS)) return Math.max(0, Platform.integer(data, RESERVED_STARS));
        return Catalog.soulUpgrade(id(part)) ? 0 : STARS_PER_CONVERSION;
    }

    private static boolean converted(ItemStack part) {
        return reservedSoul(part) > 0 && Platform.integer(Platform.data(part), RESERVED_CONVERSION) != -1;
    }

    private static ItemStack paidPart(String partId, String owner, int quarters, boolean converted) {
        return paidPart(partId, owner, quarters, converted, converted && !Catalog.soulUpgrade(partId)
                ? STARS_PER_CONVERSION : 0, "", "");
    }

    private static ItemStack paidPart(String partId, String owner, int quarters, boolean converted,
                                      int stars, String origin, String filter) {
        ItemStack stack = item(partId);
        var data = Platform.data(stack);
        if (quarters > 0) {
            data.putString(RESERVED_OWNER, owner);
            data.putInt(RESERVED_QUARTERS, quarters);
            data.putInt(RESERVED_CONVERSION, converted ? 1 : -1);
            if (converted) data.putInt(RESERVED_STARS, stars);
            if (!origin.isEmpty()) data.putString(RESERVED_ORIGIN, origin);
        }
        if (!filter.isEmpty()) data.putString(TRASH_FILTER, filter);
        if (!data.isEmpty()) Platform.writeData(stack, data);
        return stack;
    }

    private static int reservation(Player player, ItemStack part) {
        int reserved = reservedSoul(part);
        if (reserved == 0 || Platform.string(Platform.data(part), RESERVED_OWNER).equals(player.getStringUUID())) {
            return reserved;
        }
        message(player, "bound");
        return -1;
    }

    private static void updateOwner(Player player, GearState state) {
        state.owner = state.invested() == 0 ? "" : player.getStringUUID();
    }

    private static boolean changeBalance(Player player, int cost) {
        if (cost == 0) return true;
        int balance = balance(player);
        if (balance < cost) {
            message(player, "insufficient", cost / 4.0);
            return false;
        }
        int next = (int) Math.min(Integer.MAX_VALUE, (long) balance - cost);
        setBalance(player, next);
        message(player, cost > 0 ? "soul_spent" : "soul_refunded", Math.abs(cost) / 4.0, next / 4.0);
        return true;
    }

    static void give(Player player, ItemStack output) {
        player.getInventory().add(output);
        if (!output.isEmpty()) {
            ItemEntity entity = new ItemEntity(player.level(), player.getX(), player.getY() + .5, player.getZ(), output);
            entity.setDefaultPickUpDelay();
            player.level().addFreshEntity(entity);
        }
    }

    public static boolean blockUse(Player player, Level level, BlockPos pos, InteractionHand hand) {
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
        if (bench < 0 && !extractor) {
            ItemStack magnet = main;
            if (!assembled(magnet) || !state(magnet).soul("magnet")) {
                magnet = ItemStack.EMPTY;
                for (EquipmentSlot slot : ARMOR) {
                    ItemStack worn = player.getItemBySlot(slot);
                    if (assembled(worn) && state(worn).soul("magnet")) { magnet = worn; break; }
                }
            }
            if (magnet.isEmpty()) return false;
            return Platform.client(level) ? LootPlatform.hasContainer(level, pos) : UpgradeLoot.bindMagnet(player, magnet, pos);
        }
        if (Platform.client(level)) return true;
        Catalog.Gear gear = gear(main);
        if (extractor) {
            if (off.isEmpty()) {
                if (gear != null) extract(player, main, gear);
                else extractReservation(player, main);
            }
            return true;
        }
        if (bench >= 3) {
            if (main.is(Items.NETHER_STAR) && off.is(Platform.item("netherite_motor"))
                    && convert(player, off, main)) return true;
            if (convert(player, main, off)) return true;
        }
        int tier = switch (bench) { case 0 -> 0; case 1 -> 1; case 2 -> 2; case 3 -> 4; default -> 6; };
        if ((partTier(off) > tier && !(bench >= 3 && motor(off) == Catalog.Motor.SOUL))
                || gear == null && partTier(main) > tier) {
            message(player, "part_tier");
            return true;
        }
        if (gear != null) {
            modify(player, main, off, gear);
        } else {
            Catalog.Gear frame = frame(main);
            Catalog.Motor motor = motor(off);
            if (frame != null && motor != Catalog.Motor.NONE) {
                assemble(player, main, off, frame, motor);
            } else {
                message(player, "workbench");
            }
        }
        return true;
    }

    private static int partTier(ItemStack stack) {
        Catalog.Gear frame = frame(stack);
        if (frame != null) return frame.tier();
        Catalog.Motor motor = motor(stack);
        if (motor != Catalog.Motor.NONE) return motor.ordinal() - 1;
        var addon = addonPart(stack, "chamber");
        String id = addon == null ? id(stack) : addon.base();
        if (id.endsWith("_chamber")) return switch (id) {
            case "stone_chamber" -> 1; case "iron_chamber" -> 2; case "diamond_chamber" -> 4;
            case "netherite_chamber" -> 5; case "soul_chamber" -> 6; default -> 0;
        };
        var upgrade = UpgradeCatalog.get(id);
        return upgrade == null ? 0 : upgrade.soul() ? 0 : upgrade.tier();
    }

    private static boolean convert(Player player, ItemStack sourceStack, ItemStack stars) {
        String source = id(sourceStack);
        String result = switch (source) {
            case "netherite_motor" -> "soul_motor";
            case "netherite_chamber" -> "soul_chamber";
            default -> source.startsWith("netherite_") && source.endsWith("_frame")
                    ? "soul_" + source.substring("netherite_".length()) : UpgradeCatalog.soulResult(source);
        };
        if (result.isEmpty()) return false;
        int starCost = Catalog.soulUpgrade(result) ? STARS_PER_UPGRADE : STARS_PER_CONVERSION;
        if (!stars.is(Items.NETHER_STAR) || stars.getCount() < starCost) return false;
        int cost = conversionCost(result);
        if (!changeBalance(player, cost)) return true;
        String filter = Platform.string(Platform.data(sourceStack), TRASH_FILTER);
        var samples = Platform.compound(Platform.data(sourceStack), UpgradeItem.SAMPLES).copy();
        sourceStack.shrink(1);
        if (starCost > 0) stars.shrink(starCost);
        give(player, withSamples(paidPart(result, player.getStringUUID(), cost, true, starCost, source, filter), samples));
        return true;
    }

    private static void assemble(Player player, ItemStack frame, ItemStack motorItem,
                                 Catalog.Gear gear, Catalog.Motor motor) {
        int prepaidFrame = reservation(player, frame);
        int prepaidMotor = reservation(player, motorItem);
        if (prepaidFrame < 0 || prepaidMotor < 0) return;

        GearState state = new GearState();
        state.gear = gear;
        state.motor = motor;
        state.frameVariant = variant(frame, "frame");
        state.motorVariant = variant(motorItem, "motor");
        state.frameCredit = prepaidFrame;
        state.motorCredit = prepaidMotor;
        state.convertedFrame = converted(frame);
        state.convertedMotorCost = converted(motorItem) ? prepaidMotor : 0;
        updateOwner(player, state);
        ItemStack result = item(Catalog.ASSEMBLED);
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
                ItemStack removed = lastUpgrade(state);
                removeUpgrade(player, tool, state);
                give(player, removed);
            } else if (state.chamber != 0) {
                ItemStack chamber = paidPart(state.chamberId(), state.owner,
                        state.chamberCredit, state.convertedChamber);
                state.chamber = 0;
                state.chamberVariant = "";
                state.chamberCredit = 0;
                state.convertedChamber = false;
                updateOwner(player, state);
                save(tool, state);
                give(player, chamber);
            } else {
                message(player, "modify");
            }
            return;
        }
        Catalog.Gear frame = frame(off);
        if (frame != null && (!frame.equals(gear) || !variant(off, "frame").equals(state.frameVariant))) {
            replaceFrame(player, tool, off, state, frame);
            return;
        }
        Catalog.Motor motor = motor(off);
        int motorCredit = motor == Catalog.Motor.SOUL ? reservedSoul(off) : 0;
        if (motor != Catalog.Motor.NONE && (motor != state.motor
                || motorCredit != state.motorCredit || !variant(off, "motor").equals(state.motorVariant))) {
            replaceMotor(player, tool, off, state, motor);
            return;
        }
        var addonChamber = addonPart(off, "chamber");
        String chamberPart = addonChamber == null ? part : addonChamber.base();
        int chamber = 1;
        while (chamber < Catalog.CHAMBERS.length && !chamberPart.equals(Catalog.CHAMBERS[chamber] + "_chamber")) chamber++;
        if (chamber < Catalog.CHAMBERS.length) {
            String chamberVariant = variant(off, "chamber");
            int slots = addonChamber == null ? Catalog.chamberSlots(chamber) : addonChamber.slots();
            if (state.chamber == chamber && state.chamberVariant.equals(chamberVariant) || state.upgrades.size() > slots) {
                message(player, "slots");
                return;
            }
            int credit = reservation(player, off);
            if (credit < 0) return;
            int old = state.chamber;
            ItemStack returned = old == 0 ? ItemStack.EMPTY : paidPart(state.chamberId(),
                    state.owner, state.chamberCredit, state.convertedChamber);
            state.chamber = chamber;
            state.chamberVariant = chamberVariant;
            state.chamberCredit = credit;
            state.convertedChamber = converted(off);
            updateOwner(player, state);
            off.shrink(1);
            save(tool, state);
            if (!returned.isEmpty()) give(player, returned);
            ejectSoulUpgrades(player, tool, state);
            return;
        }
        if (UpgradeCatalog.get(part) != null) {
            if (canInstallUpgrade(player, state, off) && installUpgrade(player, tool, state, off)) off.shrink(1);
        } else {
            message(player, "modify");
        }
    }

    private static boolean canUseParts(Player player, GearState state, Catalog.Gear frame) {
        if (state.upgrades.stream().map(UpgradeCatalog::get).anyMatch(upgrade -> upgrade != null && !upgrade.fits(frame))) {
            message(player, "incompatible_upgrade");
            return false;
        }
        return true;
    }

    private static void replaceFrame(Player player, ItemStack tool, ItemStack off, GearState state, Catalog.Gear replacement) {
        Catalog.Gear previous = state.gear;
        if (!canUseParts(player, state, replacement)) return;
        if (!previous.type().equals(replacement.type()) && !Equipment.canKeepEnchantments(tool, replacement)) {
            message(player, "incompatible_frame");
            return;
        }
        int prepaid = reservation(player, off);
        if (prepaid < 0) return;
        ItemStack returned = paidPart(state.frameId(), player.getStringUUID(), state.frameCredit, state.convertedFrame);
        state.gear = replacement;
        state.frameVariant = variant(off, "frame");
        state.frameCredit = prepaid;
        state.convertedFrame = converted(off);
        updateOwner(player, state);
        off.shrink(1);
        save(tool, state);
        give(player, returned);
        ejectSoulUpgrades(player, tool, state);
    }

    private static void replaceMotor(Player player, ItemStack tool, ItemStack off,
                                     GearState state, Catalog.Motor replacement) {
        int prepaid = reservation(player, off);
        if (prepaid < 0) return;
        Catalog.Motor previous = state.motor;
        ItemStack returned = previous == Catalog.Motor.NONE ? ItemStack.EMPTY
                : paidPart(state.motorId(), player.getStringUUID(), state.motorCredit, state.convertedMotorCost > 0);
        state.motor = replacement;
        state.motorVariant = variant(off, "motor");
        state.motorCredit = prepaid;
        state.convertedMotorCost = converted(off) ? prepaid : 0;
        updateOwner(player, state);
        state.charge = 0;
        state.pending = 0;
        state.crankReady = 0;
        off.shrink(1);
        save(tool, state);
        if (!returned.isEmpty()) give(player, returned);
    }

    public static boolean isUpgrade(ItemStack stack) { return UpgradeCatalog.get(id(stack)) != null; }

    public static boolean canInstallUpgrade(Player player, GearState state, ItemStack stack) {
        String upgrade = id(stack);
        var definition = UpgradeCatalog.get(upgrade);
        Catalog.Gear gear = state.gear;
        if (definition == null || UpgradeCatalog.deprecated(upgrade) || gear == null || !owns(player, state)) return false;
        if (!definition.fits(gear)) {
            message(player, "incompatible_upgrade");
            return false;
        }
        if (state.upgrades.size() >= state.slots()
                || (!definition.levelled() || !GearState.stacks(definition.kind())) && state.has(definition.kind())) {
            message(player, "slots");
            return false;
        }
        if (Platform.upgradeLimitReached(state, definition)) {
            message(player, "upgrade_limit");
            return false;
        }
        if (Catalog.soulUpgrade(upgrade)) {
            if (forbidsSoulUpgrades(state) || state.upgrades.contains(upgrade)) {
                message(player, "soul_parts");
                return false;
            }
            if (reservation(player, stack) < 0) return false;
        }
        return true;
    }

    public static boolean installUpgrade(Player player, ItemStack tool, GearState state, ItemStack stack) {
        String upgrade = id(stack);
        if (Catalog.soulUpgrade(upgrade)) {
            int prepaid = reservedSoul(stack);
            if (prepaid > 0) {
                state.paidUpgrades.add(upgrade);
                state.upgradeCredits.put(upgrade, prepaid);
                state.upgradeStars.put(upgrade, reservedStars(stack));
                String origin = Platform.string(Platform.data(stack), RESERVED_ORIGIN);
                if (!origin.isEmpty()) state.upgradeOrigins.put(upgrade, origin);
            }
            if (converted(stack)) state.convertedUpgrades.add(upgrade);
            updateOwner(player, state);
        }
        String filter = Platform.string(Platform.data(stack), TRASH_FILTER);
        if (!filter.isEmpty()) state.trashFilters.put(state.upgrades.size(), filter);
        var samples = Platform.compound(Platform.data(stack), UpgradeItem.SAMPLES);
        if (!samples.isEmpty()) state.trashSamples.put(state.upgrades.size(), samples.copy());
        state.upgrades.add(upgrade);
        save(tool, state);
        return true;
    }

    private static boolean forbidsSoulUpgrades(GearState state) {
        return state.gear != null && !state.gear.armor() && state.chamber == Catalog.CHAMBERS.length - 1;
    }

    private static void ejectSoulUpgrades(Player player, ItemStack tool, GearState state) {
        if (!forbidsSoulUpgrades(state)) return;
        for (int i = state.upgrades.size() - 1; i >= 0; i--) {
            if (!Catalog.soulUpgrade(state.upgrades.get(i))) continue;
            ItemStack removed = upgradeAt(state, i);
            removeUpgradeAt(tool, state, i);
            give(player, removed);
        }
    }

    public static ItemStack lastUpgrade(GearState state) {
        if (state.upgrades.isEmpty()) return ItemStack.EMPTY;
        return upgradeAt(state, state.upgrades.size() - 1);
    }

    private static ItemStack upgradeAt(GearState state, int index) {
        String last = state.upgrades.get(index);
        return withSamples(paidPart(last, state.owner, state.paidUpgrades.contains(last) ? state.upgradeCredits.getOrDefault(last, Catalog.SOUL) : 0,
                state.convertedUpgrades.contains(last), state.upgradeStars.getOrDefault(last, 0),
                state.upgradeOrigins.getOrDefault(last, ""), state.trashFilters.getOrDefault(index, "")),
                state.trashSamples.getOrDefault(index, new CompoundTag()));
    }

    public static boolean canRemoveUpgrade(Player player, GearState state) {
        return !state.upgrades.isEmpty() && owns(player, state);
    }

    public static void removeUpgrade(Player player, ItemStack tool, GearState state) {
        removeUpgradeAt(tool, state, state.upgrades.size() - 1);
    }

    private static void removeUpgradeAt(ItemStack tool, GearState state, int index) {
        String upgrade = state.upgrades.get(index);
        if (Catalog.soulUpgrade(upgrade) || state.paidUpgrades.contains(upgrade)) {
            state.convertedUpgrades.remove(upgrade);
            state.paidUpgrades.remove(upgrade);
            state.upgradeCredits.remove(upgrade);
            state.upgradeStars.remove(upgrade);
            state.upgradeOrigins.remove(upgrade);
        }
        if (state.invested() == 0) state.owner = "";
        for (int i = index; i < state.upgrades.size(); i++) {
            String filter = state.trashFilters.remove(i + 1);
            var samples = state.trashSamples.remove(i + 1);
            state.trashFilters.remove(i);
            state.trashSamples.remove(i);
            if (filter != null) state.trashFilters.put(i, filter);
            if (samples != null) state.trashSamples.put(i, samples);
        }
        state.upgrades.remove(index);
        save(tool, state);
    }

    private static void extract(Player player, ItemStack tool, Catalog.Gear gear) {
        GearState state = state(tool);
        if (!owns(player, state)) return;
        int returned = state.invested();
        if (returned == 0) {
            message(player, "empty_extractor");
            return;
        }
        tool.shrink(1);
        changeBalance(player, -returned);
        returnPart(player, state.frameId(), state.convertedFrame);
        if (state.motor != Catalog.Motor.NONE) returnPart(player, state.motorId(), state.convertedMotorCost > 0);
        if (state.chamber != 0) returnPart(player, state.chamberId(), state.convertedChamber);
        for (int i = 0; i < state.upgrades.size(); i++) {
            String upgrade = state.upgrades.get(i);
            boolean converted = state.convertedUpgrades.contains(upgrade);
            returnPart(player, upgrade, converted, state.upgradeStars.getOrDefault(upgrade, 0),
                    state.upgradeOrigins.getOrDefault(upgrade, ""), state.trashFilters.getOrDefault(i, ""),
                    state.trashSamples.getOrDefault(i, new CompoundTag()));
        }
    }

    private static void extractReservation(Player player, ItemStack part) {
        int prepaid = reservation(player, part);
        if (prepaid <= 0) return;
        String partId = id(part);
        boolean wasConverted = converted(part);
        int stars = reservedStars(part);
        String origin = Platform.string(Platform.data(part), RESERVED_ORIGIN);
        String filter = Platform.string(Platform.data(part), TRASH_FILTER);
        var samples = Platform.compound(Platform.data(part), UpgradeItem.SAMPLES).copy();
        part.shrink(1);
        changeBalance(player, -prepaid);
        returnPart(player, partId, wasConverted, stars, origin, filter, samples);
    }

    private static void returnPart(Player player, String partId, boolean converted) {
        returnPart(player, partId, converted, converted && !Catalog.soulUpgrade(partId) ? STARS_PER_CONVERSION : 0, "", "", new CompoundTag());
    }

    private static void returnPart(Player player, String partId, boolean converted, int stars, String origin, String filter, CompoundTag samples) {
        String id = converted ? (origin.isEmpty() ? precursor(partId) : origin) : partId;
        give(player, withSamples(paidPart(id, "", 0, false, 0, "", filter), samples));
        if (converted && stars > 0) give(player, new ItemStack(Items.NETHER_STAR, stars));
    }

    private static ItemStack withSamples(ItemStack stack, CompoundTag samples) {
        if (!samples.isEmpty()) {
            var data = Platform.data(stack);
            data.put(UpgradeItem.SAMPLES, samples.copy());
            Platform.writeData(stack, data);
        }
        return stack;
    }

    static ItemStack promoteTrash(ItemStack previous, String tier) {
        ItemStack next = item("trash_" + tier);
        var source = Platform.data(previous);
        var data = Platform.data(next);
        String filter = Platform.string(source, TRASH_FILTER);
        if (!filter.isEmpty()) data.putString(TRASH_FILTER, filter);
        var samples = Platform.compound(source, UpgradeItem.SAMPLES);
        if (!samples.isEmpty()) data.put(UpgradeItem.SAMPLES, samples.copy());
        if (!data.isEmpty()) Platform.writeData(next, data);
        return next;
    }

    public static boolean rechargeWornCranks(Player actor, Player wearer, InteractionHand hand) {
        if (actor == wearer || hand != InteractionHand.MAIN_HAND || !actor.isShiftKeyDown()
                || actor.isSpectator() || wearer.isSpectator()) return false;
        Level level = wearer.level();
        long tick = level.getGameTime();
        boolean hasCrank = false;
        for (EquipmentSlot slot : ARMOR) {
            ItemStack stack = wearer.getItemBySlot(slot);
            if (!assembled(stack)) continue;
            GearState state = state(stack);
            if (state.gear == null || !state.gear.armor() || Equipment.slot(state.gear) != slot || !state.motor.crank()) continue;
            hasCrank = true;
            if (!Platform.client(level) && state.recharge(tick)) save(stack, state);
        }
        return hasCrank;
    }

    public static boolean recharge(Player player, Level level, InteractionHand hand) {
        if (!player.isShiftKeyDown()) return false;
        ItemStack tool = player.getItemInHand(hand);
        GearState state = state(tool);
        if (!assembled(tool) || state.motor == Catalog.Motor.NONE || state.motor == Catalog.Motor.SOUL) {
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
        boolean recharged = false;
        if (state.motor.coal()) {
            while (state.hasFuelRoom()) {
                ItemStack fuel = coalFuel(player, hand);
                if (fuel.isEmpty()) break;
                if (!state.recharge(tick)) break;
                if (!player.getAbilities().instabuild) fuel.shrink(1);
                recharged = true;
            }
            if (!recharged && state.hasFuelRoom()) message(player, "coal");
        } else if (state.motor.lava()) {
            Vec3 start = player.getEyePosition();
            Vec3 end = start.add(player.getLookAngle().scale(Platform.reach(player)));
            BlockHitResult hit = level.clip(new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player));
            BlockPos pos = hit.getBlockPos();
            boolean source = hit.getType() == HitResult.Type.BLOCK && level.getBlockState(pos).is(Blocks.LAVA)
                    && level.getFluidState(pos).isSource() && level.mayInteract(player, pos);
            while (state.hasFuelRoom()) {
                boolean fueled = source && (player.getAbilities().instabuild || level.removeBlock(pos, false));
                if (!player.getAbilities().instabuild) source = false;
                if (!fueled && !LavaFuel.consume(player, hand)) break;
                if (!state.recharge(tick)) break;
                recharged = true;
            }
            if (!recharged && state.hasFuelRoom()) message(player, "lava");
        }
        if (recharged) save(tool, state);
        return true;
    }

    private static ItemStack coalFuel(Player player, InteractionHand hand) {
        ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (other.is(Items.COAL) || other.is(Items.CHARCOAL)) return other;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack candidate = player.getInventory().getItem(slot);
            if (candidate.is(Items.COAL) || candidate.is(Items.CHARCOAL)) return candidate;
        }
        return ItemStack.EMPTY;
    }

    public static void tick(Player player) {
        Level level = player.level();
        if (!Platform.client(level)) {
            var processed = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<ItemStack, Boolean>());
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                if (assembled(stack) && processed.add(stack)) {
                    GearState state = state(stack);
                    ejectSoulUpgrades(player, stack, state);
                    if (state.process(level.getGameTime()) | EnergyFuel.recharge(player, stack, state)) save(stack, state);
                }
            }
            for (EquipmentSlot slot : ARMOR) {
                ItemStack stack = player.getItemBySlot(slot);
                if (assembled(stack) && processed.add(stack)) {
                    GearState state = state(stack);
                    ejectSoulUpgrades(player, stack, state);
                    if (state.process(level.getGameTime()) | EnergyFuel.recharge(player, stack, state)) save(stack, state);
                }
            }
            ItemStack off = player.getOffhandItem();
            if (assembled(off) && processed.add(off)) {
                GearState state = state(off);
                ejectSoulUpgrades(player, off, state);
                if (state.process(level.getGameTime()) | EnergyFuel.recharge(player, off, state)) save(off, state);
            }
            boolean elytra = !UpgradeEffects.enabled(player, "flight_mode", true);
            for (EquipmentSlot slot : ARMOR) {
                ItemStack worn = player.getItemBySlot(slot);
                if (!assembled(worn)) continue;
                var state = state(worn);
                if (state.soul("flight")) Equipment.soulGlider(worn, elytra && state.powered());
            }
        }
        Platform.updateAttackSpeed(player, attackSpeed(player));
        UpgradeEffects.tick(player);
    }

    public static boolean mineable(BlockState block) {
        return block.is(BlockTags.MINEABLE_WITH_PICKAXE) || block.is(BlockTags.MINEABLE_WITH_AXE)
                || block.is(BlockTags.MINEABLE_WITH_SHOVEL) || block.is(BlockTags.MINEABLE_WITH_HOE);
    }

    public static float miningSpeed(ItemStack stack, BlockState block) {
        Catalog.Gear gear = gear(stack);
        if (gear == null || !gear.drill() || !mineable(block)) return 1;
        GearState state = state(stack);
        if (!state.powered()) return 1;
        if (state.soul("speed")) return 1_000_000;
        var frame = AddonRegistry.part(state.frameVariant);
        double base = frame == null ? Catalog.MINING_SPEED[gear.tier()] : frame.miningSpeed();
        return (float) (base + state.amount("speed", 3) * (gear.soul() ? 2 : 1));
    }

    public static boolean correctTool(ItemStack stack, BlockState block) {
        Catalog.Gear gear = gear(stack);
        return gear != null && gear.drill() && state(stack).powered() && Platform.correctTier(gear.tier(), block);
    }

    public static float capBreakSpeed(Player player, BlockState block, BlockPos pos, float speed) {
        ItemStack stack = player.getMainHandItem();
        Catalog.Gear gear = gear(stack);
        if (gear == null || !gear.drill()) return speed;
        GearState state = state(stack);
        if (!state.powered()) return 0;
        if (state.soul("speed")) speed = Math.max(speed, 1_000_000);
        if (pos == null || !(state.has("speed_cap") || state.has("dropless_protection"))) return speed;
        float hardness = block.getDestroySpeed(player.level(), pos);
        return hardness > 0 ? Math.min(speed, hardness * (correctTool(stack, block) ? 29 : 99)) : speed;
    }

    public static boolean consume(ItemStack stack) {
        GearState state = state(stack);
        if (!state.use()) return false;
        save(stack, state);
        return true;
    }

    public static void modifyLoot(ItemStack tool, List<ItemStack> drops, net.minecraft.util.RandomSource random) {
        Catalog.Gear gear = gear(tool);
        if (gear == null || gear.armor()) return;
        GearState state = state(tool);
        if (state.motor == Catalog.Motor.NONE) return;
        int multiplier = state.soul("multiply") ? 1 : 1 + (int) state.amount("multiply", 1);
        if (multiplier == 1) return;
        List<ItemStack> extras = new ArrayList<>();
        for (ItemStack drop : drops) {
            long count = (long) drop.getCount() * (multiplier - 1);
            while (count > 0) {
                int added = (int) Math.min(count, drop.getMaxStackSize());
                ItemStack extra = drop.copy();
                extra.setCount(added);
                extras.add(extra);
                count -= added;
            }
        }
        drops.addAll(extras);
    }

    public static Double attackSpeed(Player player) {
        ItemStack main = player.getMainHandItem();
        Catalog.Gear gear = gear(main);
        if (gear == null || gear.armor() || gear.drill()) return null;
        GearState state = state(main);
        if (!state.powered()) return 4.0;
        ItemStack off = player.getOffhandItem();
        Catalog.Gear second = gear(off);
        GearState other = state(off);
        boolean dual = gear.claws() && second != null && second.claws() && other.powered();
        return weaponSpeed(state, dual ? other : null);
    }

    static double weaponSpeed(GearState state, GearState other) {
        if (!state.powered()) return 4;
        var gear = state.gear;
        boolean dual = other != null;
        Catalog.Gear second = dual ? other.gear : null;
        if (state.soul("speed") || gear.claws() && gear.soul()
                || dual && (second.soul() || other.soul("speed"))) return 1024.0;
        var frame = AddonRegistry.part(state.frameVariant);
        double base = frame != null ? frame.attackSpeed() : gear.claws() ? (dual ? 3.2 : 2.4) : Catalog.AXE_SPEED[gear.tier()] * .7;
        double levels = state.amount("speed", 1);
        if (dual) levels = (levels + other.amount("speed", 1)) * (gear.soul() && second.soul() ? 1 : .6);
        return Math.min(1024, base * Math.pow(2, levels));
    }

    public static boolean isPhasing(Player player) {
        return UpgradeEffects.enabled(player, "phase", false) && UpgradeEffects.hasArmor(player, "phase");
    }

    public static boolean phaseDown(Player player) {
        // Some client mods clear the sneak input when the player cannot stand up inside a block.
        return player.isShiftKeyDown() || (Platform.client(player.level()) && Client.phaseDown(player));
    }

    public static boolean instantAttacks(Player player) {
        GearState main = state(player.getMainHandItem());
        if (main.gear == null || main.gear.armor() || main.gear.drill() || !main.powered()) return false;
        if (main.soul("speed") || main.gear.claws() && main.gear.soul()) return true;
        GearState off = state(player.getOffhandItem());
        return main.gear.claws() && off.gear != null && off.gear.claws() && off.powered()
                && (off.soul("speed") || off.gear.soul());
    }

    public static float soulStepHeight(LivingEntity entity, float original) { return UpgradePlatform.stepHeight(entity, original); }

    public static boolean gildedArmor(LivingEntity entity) { return UpgradeEffects.hasArmor(entity, "gilded"); }

    public static ItemStack gliderStack(LivingEntity entity, ItemStack chest) {
        if (UpgradePlatform.canGlide(chest, entity)) return chest;
        for (EquipmentSlot slot : ARMOR) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (assembled(stack) && UpgradePlatform.canGlide(stack, entity)) return stack;
        }
        return chest;
    }

    public static double damage(Catalog.Gear gear) {
        if (gear.claws()) return Catalog.SWORD_DAMAGE[gear.tier()];
        if (!gear.armor() && !gear.drill()) return Catalog.AXE_DAMAGE[gear.tier()] * 1.5;
        return 1;
    }

    public static double damage(GearState state) {
        var frame = AddonRegistry.part(state.frameVariant);
        return (frame == null ? damage(state.gear) : frame.damage()) + damageBonus(state);
    }

    static double damageBonus(GearState state) {
        return state.powered() ? state.amount("damage", 2) * (state.soul("damage") ? state.soulValue("damage", 2) : 1) : 0;
    }

    public static boolean attack(Player player, net.minecraft.world.entity.Entity target) {
        ItemStack main = player.getMainHandItem();
        Catalog.Gear gear = gear(main);
        if (gear == null || gear.armor() || gear.drill()) return false;
        GearState state = state(main);
        if (!state.powered()) {
            if (!Platform.client(player.level())) message(player, "empty_motor");
            return true;
        }
        if (Platform.client(player.level())) return false;
        Platform.updateAttackSpeed(player, attackSpeed(player));
        UpgradePlatform.attribute(player, "weapon_damage", UpgradeEffects.dualBonus(player), false);
        float strength = player.getAttackStrengthScale(.5f);
        UpgradeEffects.recordAttack(player, strength);
        UpgradeEffects.airSlash(player);
        if (target instanceof LivingEntity living && target.isAttackable() && UpgradeEffects.typedAttack(player, living, state, strength)) return true;
        if (gear.soul() && !gear.claws() && target instanceof LivingEntity living && target.isAttackable()) {
            float amount = UpgradeEffects.attackAmount(player, strength);
            Platform.trueDamage(player, living, amount);
            player.resetAttackStrengthTicker();
            return true;
        }
        return false;
    }

    public static boolean bookWeapon(ItemStack stack) {
        GearState state = state(stack);
        return state.gear != null && !state.gear.armor() && !state.gear.drill() && state.powered();
    }

    public static void beginBookKill(Player player) {
        UpgradeLoot.resetLooting(player);
    }

    public static net.minecraft.world.damagesource.DamageSource bookDamageSource(Player player,
            net.minecraft.world.damagesource.DamageSource original) {
        if (!bookWeapon(player.getMainHandItem()) || !(player.level() instanceof ServerLevel level)) return original;
        String type = UpgradeEffects.damageType(player);
        return type.isEmpty() ? original : UpgradePlatform.damageSource(level, player, type);
    }

    public static long bookCooldown(Player player, long ticks) {
        if (!bookWeapon(player.getMainHandItem())) return ticks;
        if (instantAttacks(player)) return 1;
        return Math.max(1, (long) Math.ceil(ticks / Math.pow(2, UpgradeEffects.weaponAmount(player, "speed", 1))));
    }

    public static void weaponHit(Player player) {
        ItemStack main = player.getMainHandItem();
        Catalog.Gear gear = gear(main);
        if (gear == null || gear.armor() || gear.drill()) return;
        consume(main);
        ItemStack off = player.getOffhandItem();
        Catalog.Gear other = gear(off);
        if (gear.claws() && other != null && other.claws()) consume(off);
    }

    public static void addMobLoot(LivingEntity victim, Player attacker, java.util.Collection<ItemEntity> drops) {
        ItemStack tool = attacker.getMainHandItem();
        UpgradeLoot.mob(victim, attacker, tool, drops);
    }

    public static float absorb(LivingEntity entity, float amount) {
        int soul = 0;
        for (EquipmentSlot slot : ARMOR) {
            ItemStack stack = entity.getItemBySlot(slot);
            Catalog.Gear gear = gear(stack);
            if (gear != null && gear.armor() && consume(stack) && gear.soul()) soul++;
        }
        return amount * (1 - soul * .125f);
    }

    public static List<Component> tooltip(ItemStack stack) {
        if (!assembled(stack)) return List.of();
        GearState state = state(stack);
        List<Component> lines = new ArrayList<>();
        if (state.motor == Catalog.Motor.NONE) {
            lines.add(Component.translatable("message.soultech.no_motor"));
        } else {
            lines.add(Component.translatable("tooltip.soultech.motor", item(state.motorId()).getHoverName()));
            lines.add(state.motor == Catalog.Motor.SOUL ? Component.translatable("tooltip.soultech.infinite")
                    : Component.translatable("tooltip.soultech.energy", state.charge / 2.0, state.capacity(), state.pending / 2.0));
        }
        lines.add(state.slots() == Integer.MAX_VALUE
                ? Component.translatable("tooltip.soultech.slots_unlimited", state.upgrades.size())
                : Component.translatable("tooltip.soultech.slots", state.upgrades.size(), state.slots()));
        if (state.chamber > 0) lines.add(Component.translatable("tooltip.soultech.bundle"));
        var counts = new java.util.LinkedHashMap<String, Integer>();
        if (state.gear != null && !state.gear.armor()) {
            int fortune = UpgradeLoot.fortuneLevel(state);
            if (fortune > 0) lines.add(Component.translatable(state.gear.drill() ? "enchantment.minecraft.fortune" : "enchantment.minecraft.looting")
                    .append(Component.literal(" " + fortune)));
        }
        for (String upgrade : state.upgrades) counts.merge(upgrade, 1, Integer::sum);
        counts.forEach((upgrade, count) -> {
            Component name = UpgradeCatalog.get(upgrade) == null ? Component.literal(upgrade) : item(upgrade).getHoverName();
            lines.add(count == 1 ? name : Component.translatable("tooltip.soultech.upgrade_count", name, count));
        });
        return lines;
    }

    private SoulTools() {}
}
