package net.gasharaujo.soultech;

import java.util.ArrayList;
import java.util.List;

public final class Catalog {
    public static final String ID = "soultech";
    public static final int SOUL = 4;
    public static final String ASSEMBLED = "assembled_equipment";
    public static final String[] MATERIALS = {"wooden", "stone", "iron", "golden", "diamond", "netherite", "soul"};
    public static final String[] TYPES = {"drill", "hammer", "claws", "helmet", "chestplate", "leggings", "boots"};
    public static final String[] CHAMBERS = {"", "stone", "iron", "diamond", "netherite", "soul"};
    public static final String[] BENCHES = {"wooden", "stone", "iron", "diamond", "netherite"};
    public static final List<String> UPGRADES = UpgradeCatalog.ids();
    public static final double[] MINING_SPEED = {2, 4, 6, 12, 8, 9, 9};
    public static final double[] AXE_DAMAGE = {7, 9, 9, 7, 9, 10, 10};
    public static final double[] AXE_SPEED = {.8, .8, .9, 1, 1, 1, 1};
    public static final double[] SWORD_DAMAGE = {4, 5, 6, 4, 7, 8, 8};

    public record Gear(String type, int tier) {
        public String id() { return MATERIALS[tier] + "_" + type; }
        public String frame() { return id() + "_frame"; }
        public String material() { return MATERIALS[tier]; }
        public boolean soul() { return tier == 6; }
        public boolean armor() { return List.of(TYPES).indexOf(type) >= 3; }
        public boolean drill() { return type.equals("drill"); }
        public boolean claws() { return type.equals("claws"); }
        public int soulCost() { return armor() ? 1 : SOUL; }
    }

    public enum Motor {
        NONE("", "", 0, 0, 0),
        WOOD("wooden_crank", "wooden_crank", 2, 64, 0),
        STONE("stone_crank", "stone_crank", 4, 128, 0),
        IRON("iron_motor", "iron", 256, 256, 20),
        GOLD("golden_motor", "golden", 64, 32, 1),
        DIAMOND("diamond_motor", "diamond", 512, 2048, 20),
        NETHERITE("netherite_motor", "netherite", 512, 8192, 5),
        SOUL("soul_motor", "soul", 0, 0, 0);

        public final String id;
        public final String model;
        public final int recharge;
        public final int capacity;
        public final int interval;

        Motor(String id, String model, int recharge, int capacity, int interval) {
            this.id = id;
            this.model = model;
            this.recharge = recharge;
            this.capacity = capacity;
            this.interval = interval;
        }

        public boolean crank() { return this == WOOD || this == STONE; }
        public boolean coal() { return this == IRON || this == GOLD; }
        public boolean lava() { return this == DIAMOND || this == NETHERITE; }
        public static Motor byId(String id) {
            for (Motor motor : values()) if (motor.id.equals(id)) return motor;
            return NONE;
        }
    }

    private static final List<Gear> GEAR = buildGear();

    public static List<Gear> gear() { return GEAR; }
    public static Gear gear(String id) {
        for (Gear gear : GEAR) if (gear.id().equals(id)) return gear;
        return null;
    }

    private static List<Gear> buildGear() {
        List<Gear> gear = new ArrayList<>();
        for (int tier = 0; tier < MATERIALS.length; tier++) {
            for (String type : TYPES) {
                if (tier >= 2 || type.equals("drill")) gear.add(new Gear(type, tier));
            }
        }
        return List.copyOf(gear);
    }

    public static boolean soulUpgrade(String id) {
        return UpgradeCatalog.soul(id);
    }

    public static int chamberSlots(int chamber) {
        return chamber == CHAMBERS.length - 1 ? Integer.MAX_VALUE : chamber * 2;
    }

    private Catalog() {}
}
