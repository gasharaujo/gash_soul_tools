package net.gasharaujo.soultech;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;

public final class GearState {
    static final int WIND_TICKS = 20;
    public Catalog.Gear gear;
    public Catalog.Motor motor = Catalog.Motor.NONE;
    public final List<String> upgrades = new ArrayList<>();
    public int chamber;
    int frameSkin, motorSkin, chamberSkin;

    Catalog.Gear visualFrame() {
        return gear == null || frameSkin <= 0 || frameSkin > gear.tier() ? gear : new Catalog.Gear(gear.type(), frameSkin - 1);
    }

    Catalog.Motor visualMotor() {
        return motorSkin <= 0 || motorSkin >= motor.ordinal() ? motor : Catalog.Motor.values()[motorSkin];
    }

    int visualChamber() { return chamberSkin <= 0 || chamberSkin >= chamber ? chamber : chamberSkin; }

    public int charge;
    public int pending;
    public long progress;
    public long crankReady;
    public String owner = "";
    public String magnetTarget = "";
    public String frameVariant = "";
    public String motorVariant = "";
    public String chamberVariant = "";
    public boolean convertedFrame;
    public int convertedMotorCost;
    public boolean convertedChamber;
    public final Set<String> convertedUpgrades = new LinkedHashSet<>();
    int frameCredit;
    int motorCredit;
    int chamberCredit;
    final Set<String> paidUpgrades = new LinkedHashSet<>();
    final Map<String, Integer> upgradeCredits = new LinkedHashMap<>();
    final Map<String, Integer> upgradeStars = new LinkedHashMap<>();
    final Map<String, String> upgradeOrigins = new LinkedHashMap<>();
    final Map<Integer, String> trashFilters = new LinkedHashMap<>();
    final Map<Integer, CompoundTag> trashSamples = new LinkedHashMap<>();

    public static GearState read(CompoundTag tag) {
        GearState state = new GearState();
        state.gear = Catalog.gear(Platform.string(tag, "frame"));
        state.motor = Catalog.Motor.byId(Platform.string(tag, "motor"));
        state.chamber = Math.max(0, Math.min(Platform.integer(tag, "chamber"), Catalog.CHAMBERS.length - 1));
        state.frameSkin = Platform.integer(tag, "frame_skin");
        state.motorSkin = Platform.integer(tag, "motor_skin");
        state.chamberSkin = Platform.integer(tag, "chamber_skin");
        state.charge = Math.max(0, Platform.integer(tag, "charge"));
        state.pending = Math.max(0, Platform.integer(tag, "pending"));
        state.progress = Platform.longValue(tag, "progress");
        state.crankReady = Platform.longValue(tag, "crank_ready");
        state.owner = Platform.string(tag, "owner");
        state.magnetTarget = Platform.string(tag, "magnet_target");
        state.frameVariant = Platform.string(tag, "frame_variant");
        state.motorVariant = Platform.string(tag, "motor_variant");
        state.chamberVariant = Platform.string(tag, "chamber_variant");
        ids(tag, "upgrade_list", "upgrades").stream().filter(id -> !id.isEmpty()).map(UpgradeCatalog::canonical).forEach(state.upgrades::add);
        var filters = Platform.compound(tag, "trash_filters");
        var samples = Platform.compound(tag, "trash_samples");
        for (int i = 0; i < state.upgrades.size(); i++) {
            String filter = Platform.string(filters, Integer.toString(i));
            if (!filter.isEmpty()) state.trashFilters.put(i, filter);
            var items = Platform.compound(samples, Integer.toString(i));
            if (!items.isEmpty()) state.trashSamples.put(i, items.copy());
        }
        if (!state.owner.isEmpty()) {
            state.convertedFrame = state.gear != null && state.gear.soul() && Platform.integer(tag, "converted_frame") == 1;
            int motorCost = Platform.integer(tag, "converted_motor_cost");
            if (state.motor == Catalog.Motor.SOUL && (motorCost == 1 || motorCost == Catalog.SOUL)) {
                state.convertedMotorCost = motorCost;
            }
            ids(tag, "converted_upgrade_list", "converted_upgrades").stream()
                    .filter(state.upgrades::contains).forEach(state.convertedUpgrades::add);
            if (Platform.integer(tag, "credit_version") == 1) {
                state.frameCredit = state.gear != null && state.gear.soul()
                        ? Math.min(state.gear.soulCost(), Math.max(0, Platform.integer(tag, "frame_credit"))) : 0;
                int credit = Platform.integer(tag, "motor_credit");
                state.motorCredit = state.motor == Catalog.Motor.SOUL && (credit == 1 || credit == Catalog.SOUL) ? credit : 0;
                state.chamberCredit = state.chamber == Catalog.CHAMBERS.length - 1
                        ? Math.min(Catalog.SOUL, Math.max(0, Platform.integer(tag, "chamber_credit"))) : 0;
                state.convertedChamber = state.chamberCredit > 0 && Platform.integer(tag, "converted_chamber") == 1;
                ids(tag, "paid_upgrade_list", "paid_upgrades").stream()
                        .filter(state.upgrades::contains).forEach(state.paidUpgrades::add);
            } else if (state.gear != null) {
                // Old assemblies could have been charged during installation.
                state.frameCredit = state.gear.soul() ? state.gear.soulCost() : 0;
                state.motorCredit = state.motor == Catalog.Motor.SOUL
                        ? (state.convertedMotorCost > 0 ? state.convertedMotorCost : state.gear.soulCost()) : 0;
                state.upgrades.stream().filter(Catalog::soulUpgrade).forEach(state.paidUpgrades::add);
            }
            var credits = Platform.compound(tag, "upgrade_credits");
            var stars = Platform.compound(tag, "upgrade_stars");
            var origins = Platform.compound(tag, "upgrade_origins");
            for (String id : state.paidUpgrades) {
                int credit = Platform.integer(credits, id);
                state.upgradeCredits.put(id, credit == 1 ? 1 : Catalog.SOUL);
                state.upgradeStars.put(id, Math.max(0, Math.min(4, Platform.integer(stars, id))));
                String origin = Platform.string(origins, id);
                if (!origin.isEmpty()) state.upgradeOrigins.put(id, origin);
            }
        }
        return state;
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        if (gear != null) tag.putString("frame", gear.id());
        tag.putString("motor", motor.id);
        tag.putInt("chamber", chamber);
        if (frameSkin > 0) tag.putInt("frame_skin", frameSkin);
        if (motorSkin > 0) tag.putInt("motor_skin", motorSkin);
        if (chamberSkin > 0) tag.putInt("chamber_skin", chamberSkin);
        tag.putInt("charge", charge);
        tag.putInt("pending", pending);
        tag.putLong("progress", progress);
        tag.putLong("crank_ready", crankReady);
        tag.putString("owner", owner);
        if (!magnetTarget.isEmpty()) tag.putString("magnet_target", magnetTarget);
        if (!frameVariant.isEmpty()) tag.putString("frame_variant", frameVariant);
        if (!motorVariant.isEmpty()) tag.putString("motor_variant", motorVariant);
        if (!chamberVariant.isEmpty()) tag.putString("chamber_variant", chamberVariant);
        putIds(tag, "upgrade_list", "upgrades", upgrades);
        tag.putInt("credit_version", 1);
        if (frameCredit > 0) tag.putInt("frame_credit", frameCredit);
        if (motorCredit > 0) tag.putInt("motor_credit", motorCredit);
        if (chamberCredit > 0) tag.putInt("chamber_credit", chamberCredit);
        if (convertedChamber) tag.putInt("converted_chamber", 1);
        if (!paidUpgrades.isEmpty()) putIds(tag, "paid_upgrade_list", "paid_upgrades", paidUpgrades);
        if (convertedFrame) tag.putInt("converted_frame", 1);
        if (convertedMotorCost > 0) tag.putInt("converted_motor_cost", convertedMotorCost);
        if (!convertedUpgrades.isEmpty()) putIds(tag, "converted_upgrade_list", "converted_upgrades", convertedUpgrades);
        var credits = new CompoundTag();
        upgradeCredits.forEach(credits::putInt);
        tag.put("upgrade_credits", credits);
        var stars = new CompoundTag();
        upgradeStars.forEach(stars::putInt);
        tag.put("upgrade_stars", stars);
        var origins = new CompoundTag();
        upgradeOrigins.forEach(origins::putString);
        tag.put("upgrade_origins", origins);
        var filters = new CompoundTag();
        trashFilters.forEach((index, filter) -> filters.putString(Integer.toString(index), filter));
        tag.put("trash_filters", filters);
        var samples = new CompoundTag();
        trashSamples.forEach((index, items) -> samples.put(Integer.toString(index), items.copy()));
        tag.put("trash_samples", samples);
        return tag;
    }

    private static List<String> ids(CompoundTag tag, String listKey, String legacyKey) {
        return tag.contains(listKey) ? Platform.stringList(tag, listKey) : Arrays.asList(Platform.string(tag, legacyKey).split(","));
    }

    private static void putIds(CompoundTag tag, String listKey, String legacyKey, java.util.Collection<String> ids) {
        var list = new ListTag();
        for (String id : ids) list.add(StringTag.valueOf(id));
        tag.put(listKey, list);
        // Older item readers can still recover ordinary-sized equipment. The list avoids NBT's 64 KiB string limit.
        String legacy = String.join(",", ids);
        if (legacy.length() < 20000) tag.putString(legacyKey, legacy);
    }

    public int usesCost() {
        return 2;
    }

    public boolean powered() { return motor == Catalog.Motor.SOUL || motor != Catalog.Motor.NONE && charge >= usesCost(); }

    public boolean use() {
        if (!powered()) return false;
        if (motor != Catalog.Motor.SOUL) charge -= usesCost();
        return true;
    }

    public boolean spend(int uses) {
        if (motor == Catalog.Motor.SOUL) return true;
        if (uses < 0 || charge < (long) uses * 2) return false;
        charge -= uses * 2;
        return true;
    }

    public boolean restore(int uses) {
        if (motor == Catalog.Motor.SOUL || motor == Catalog.Motor.NONE || uses <= 0) return false;
        int added = (int) Math.max(0, Math.min((long) uses * 2, capacity() * 2L - charge - pending));
        charge += added;
        return added > 0;
    }

    public boolean process(long tick) {
        int interval = interval();
        if (pending == 0 || interval == 0) return false;
        long cycles = Math.max(0, tick - progress) / interval;
        int filled = (int) Math.min(pending / 2, cycles) * 2;
        if (filled == 0) return false;
        charge += filled;
        pending -= filled;
        progress += (long) (filled / 2) * interval;
        return true;
    }

    public boolean hasFuelRoom() { return rechargeAmount() > 0 && (long) capacity() * 2 - charge - pending >= 2; }

    public boolean recharge(long tick) {
        int capacity = capacity() * 2;
        int added = Math.min(rechargeAmount() * 2, (capacity - charge - pending) / 2 * 2);
        if (added <= 0 || motor.crank() && tick < crankReady) return false;
        if (motor.crank() || interval() == 0) {
            charge += added;
            crankReady = tick + WIND_TICKS;
        } else {
            if (pending == 0) progress = tick;
            pending += added;
        }
        return true;
    }

    public int invested() {
        int credits = paidUpgrades.stream().mapToInt(id -> upgradeCredits.getOrDefault(id, Catalog.SOUL)).sum();
        return frameCredit + motorCredit + chamberCredit + credits;
    }

    public int capacity() {
        var part = AddonRegistry.part(motorVariant);
        return part == null ? motor.capacity : part.capacity();
    }

    public int rechargeAmount() {
        var part = AddonRegistry.part(motorVariant);
        return part == null ? motor.recharge : part.recharge();
    }

    public int interval() {
        var part = AddonRegistry.part(motorVariant);
        return part == null ? motor.interval : part.interval();
    }

    public int slots() {
        var part = AddonRegistry.part(chamberVariant);
        return part == null ? Catalog.chamberSlots(chamber) : part.slots();
    }

    public String frameId() { return frameVariant.isEmpty() ? gear.frame() : frameVariant; }
    public String motorId() { return motorVariant.isEmpty() ? motor.id : motorVariant; }
    public String chamberId() { return chamberVariant.isEmpty() ? Catalog.CHAMBERS[chamber] + "_chamber" : chamberVariant; }

    public boolean fullSoul(Catalog.Gear gear) { return gear.soul() && motor == Catalog.Motor.SOUL; }

    public double speedBonus(boolean drill) {
        return drill ? 3.0 * level("speed") : Math.pow(2, Math.min(20, level("speed"))) - 1;
    }

    public int level(String kind) {
        int level = 0;
        for (String id : upgrades) {
            var upgrade = UpgradeCatalog.get(id);
            if (upgrade != null && upgrade.kind().equals(kind)) {
                level = stacks(kind) ? level + upgrade.level() : Math.max(level, upgrade.level());
            }
        }
        return level;
    }

    public double amount(String kind, double perLevel) {
        double result = 0;
        for (String id : upgrades) {
            var upgrade = UpgradeCatalog.get(id);
            if (upgrade != null && upgrade.kind().equals(kind)) {
                double value = kind.equals("evasion") && upgrade.soul() ? upgrade.value("soul", .6) : upgrade.level() * upgrade.value("per_level", perLevel);
                result = stacks(kind) ? result + value : Math.max(result, value);
            }
        }
        return result;
    }

    static boolean stacks(String kind) { return Platform.stackUpgrades(); }

    public double parameter(String kind, String key, double fallback) {
        for (String id : upgrades) {
            var upgrade = UpgradeCatalog.get(id);
            if (upgrade != null && upgrade.kind().equals(kind) && upgrade.values().containsKey(key)) return upgrade.value(key, fallback);
        }
        return fallback;
    }

    public double soulValue(String kind, double fallback) {
        for (String id : upgrades) {
            var upgrade = UpgradeCatalog.get(id);
            if (upgrade != null && upgrade.kind().equals(kind) && upgrade.soul()) return upgrade.value("soul", fallback);
        }
        return fallback;
    }

    public boolean soul(String kind) {
        return upgrades.stream().map(UpgradeCatalog::get).anyMatch(upgrade -> upgrade != null
                && upgrade.kind().equals(kind) && upgrade.soul());
    }

    public boolean has(String kind) { return level(kind) > 0; }

    public long count(String upgrade) { return upgrades.stream().filter(upgrade::equals).count(); }
}
