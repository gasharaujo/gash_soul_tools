package net.gasharaujo.soultech;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.nbt.CompoundTag;

final class GearState {
    Catalog.Motor motor = Catalog.Motor.NONE;
    final List<String> upgrades = new ArrayList<>();
    int chamber;
    int charge;
    int pending;
    long progress;
    long crankReady;
    String owner = "";

    static GearState read(CompoundTag tag) {
        GearState state = new GearState();
        state.motor = Catalog.Motor.byId(Platform.string(tag, "motor"));
        state.chamber = Math.max(0, Math.min(Platform.integer(tag, "chamber"), Catalog.CHAMBERS.length - 1));
        state.charge = Math.max(0, Platform.integer(tag, "charge"));
        state.pending = Math.max(0, Platform.integer(tag, "pending"));
        state.progress = Platform.longValue(tag, "progress");
        state.crankReady = Platform.longValue(tag, "crank_ready");
        state.owner = Platform.string(tag, "owner");
        Arrays.stream(Platform.string(tag, "upgrades").split(","))
                .filter(Catalog.UPGRADES::contains).limit(state.chamber * 2L).forEach(state.upgrades::add);
        return state;
    }

    CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putString("motor", motor.id);
        tag.putInt("chamber", chamber);
        tag.putInt("charge", charge);
        tag.putInt("pending", pending);
        tag.putLong("progress", progress);
        tag.putLong("crank_ready", crankReady);
        tag.putString("owner", owner);
        tag.putString("upgrades", String.join(",", upgrades));
        return tag;
    }

    int usesCost() {
        int cost = 2;
        for (String upgrade : upgrades) if (upgrade.equals("speed_gold")) cost *= 4;
        return upgrades.contains("fortune_soul") ? cost / 2 : cost;
    }

    boolean powered() { return motor == Catalog.Motor.SOUL || motor != Catalog.Motor.NONE && charge >= usesCost(); }

    boolean use() {
        if (!powered()) return false;
        if (motor != Catalog.Motor.SOUL) charge -= usesCost();
        return true;
    }

    boolean process(long tick) {
        if (pending == 0 || motor.interval == 0) return false;
        long cycles = Math.max(0, tick - progress) / motor.interval;
        int filled = (int) Math.min(pending / 2, cycles) * 2;
        if (filled == 0) return false;
        charge += filled;
        pending -= filled;
        progress += (long) (filled / 2) * motor.interval;
        return true;
    }

    boolean recharge(long tick) {
        int capacity = motor.capacity * 2;
        int added = Math.min(motor.recharge * 2, (capacity - charge - pending) / 2 * 2);
        if (added <= 0 || motor.crank() && tick < crankReady) return false;
        if (motor.crank()) {
            charge += added;
            crankReady = tick + 20;
        } else {
            if (pending == 0) progress = tick;
            pending += added;
        }
        return true;
    }

    int soulCost(Catalog.Gear gear) {
        int cost = (gear.soul() ? 1 : 0) + (motor == Catalog.Motor.SOUL ? 1 : 0);
        return cost * gear.soulCost() + (int) upgrades.stream().filter(Catalog::soulUpgrade).count() * Catalog.SOUL;
    }

    boolean fullSoul(Catalog.Gear gear) { return gear.soul() && motor == Catalog.Motor.SOUL; }

    double speedBonus(boolean drill) {
        double speed = 0;
        for (String upgrade : upgrades) {
            speed += switch (upgrade) {
                case "speed_iron" -> .15;
                case "speed_gold" -> 1;
                case "speed_netherite" -> .5;
                case "speed_nether_star" -> 4;
                case "speed_soul" -> drill ? 50 : 0;
                default -> 0;
            };
        }
        return speed;
    }

    long count(String upgrade) { return upgrades.stream().filter(upgrade::equals).count(); }
}
