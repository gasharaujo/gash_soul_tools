package net.gasharaujo.soultech;

import java.util.ArrayList;
import java.util.List;

final class Catalog {
    static final String ID = "soultech";
    static final int SOUL = 4;
    static final String[] MATERIALS = {"wooden", "stone", "iron", "golden", "diamond", "netherite", "soul"};
    static final String[] TYPES = {"drill", "hammer", "claws", "helmet", "chestplate", "leggings", "boots"};
    static final String[] CHAMBERS = {"", "stone", "iron", "diamond", "netherite"};
    static final String[] BENCHES = {"wooden", "stone", "iron", "diamond", "netherite"};
    static final List<String> UPGRADES = List.of("speed_stone", "speed_iron", "speed_gold", "speed_netherite",
            "speed_nether_star", "speed_soul", "fortune_lapis", "fortune_rabbit", "fortune_soul", "multiply_iron");
    static final double[] MINING_SPEED = {2, 4, 6, 12, 8, 9, 9};
    static final double[] AXE_DAMAGE = {7, 9, 9, 7, 9, 10, 10};
    static final double[] AXE_SPEED = {.8, .8, .9, 1, 1, 1, 1};
    static final double[] SWORD_DAMAGE = {4, 5, 6, 4, 7, 8, 8};

    record Gear(String type, int tier) {
        String id() { return MATERIALS[tier] + "_" + type; }
        String frame() { return id() + "_frame"; }
        boolean soul() { return tier == 6; }
        boolean armor() { return List.of(TYPES).indexOf(type) >= 3; }
        boolean drill() { return type.equals("drill"); }
        boolean claws() { return type.equals("claws"); }
        int soulCost() { return armor() ? 1 : SOUL; }
    }

    enum Motor {
        NONE("", "", 0, 0, 0),
        WOOD("wooden_crank", "wooden_crank", 2, 64, 0),
        STONE("stone_crank", "stone_crank", 4, 128, 0),
        IRON("iron_motor", "iron", 256, 256, 20),
        GOLD("golden_motor", "golden", 64, 32, 1),
        DIAMOND("diamond_motor", "diamond", 512, 2048, 20),
        NETHERITE("netherite_motor", "netherite", 512, 8192, 5),
        SOUL("soul_motor", "soul", 0, 0, 0);

        final String id;
        final String model;
        final int recharge;
        final int capacity;
        final int interval;

        Motor(String id, String model, int recharge, int capacity, int interval) {
            this.id = id;
            this.model = model;
            this.recharge = recharge;
            this.capacity = capacity;
            this.interval = interval;
        }

        boolean crank() { return this == WOOD || this == STONE; }
        boolean coal() { return this == IRON || this == GOLD; }
        boolean lava() { return this == DIAMOND || this == NETHERITE; }
        static Motor byId(String id) {
            for (Motor motor : values()) if (motor.id.equals(id)) return motor;
            return NONE;
        }
    }

    static List<Gear> gear() {
        List<Gear> gear = new ArrayList<>();
        for (int tier = 0; tier < MATERIALS.length; tier++) {
            for (String type : TYPES) {
                if (tier >= 2 || type.equals("drill")) gear.add(new Gear(type, tier));
            }
        }
        return gear;
    }

    static boolean soulUpgrade(String id) {
        return id.equals("speed_soul") || id.equals("fortune_soul");
    }

    private Catalog() {}
}
