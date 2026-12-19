package net.gasharaujo.soultech;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Public API for addons. The JSON registry shares the same definitions as Java registration. */
public final class AddonRegistry {
    public record Context(Player player, ItemStack equipment, GearState state, int level, boolean soul) {
        public void save() { SoulTools.save(equipment, state); }
    }
    public interface Effect {
        default void tick(Context context) {}
        default void hit(Context context, LivingEntity target, float damage) {}
        default void loot(Context context, List<ItemStack> drops) {}
        default boolean protects(Context context, DamageSource source) { return false; }
    }

    public record Part(String id, String kind, String name, String base, int capacity, int recharge, int interval,
                       int slots, double miningSpeed, double damage, double attackSpeed, Map<String, Double> stats) {
        Part(String id, String kind, String name, String base, int capacity, int recharge, int interval,
             int slots, double miningSpeed, double damage, double attackSpeed) {
            this(id, kind, name, base, capacity, recharge, interval, slots, miningSpeed, damage, attackSpeed, Map.of());
        }
    }
    public record Tier(int level, boolean soul, Map<String, Double> values) {
        Tier(int level, boolean soul) { this(level, soul, Map.of()); }
    }
    private record UpgradeEntry(UpgradeCatalog.Upgrade upgrade, String name, String soulResult) {}
    private record Definitions(Map<String, UpgradeEntry> upgrades, Map<String, Part> parts, Map<String, Tier> tiers) {}
    private static final Map<String, JsonObject> JAVA = new LinkedHashMap<>();
    private static final Map<String, Effect> EFFECTS = new LinkedHashMap<>();
    private static volatile Definitions definitions = new Definitions(Map.of(), Map.of(), Map.of());
    private static volatile JsonObject datapack = new JsonObject();

    public static synchronized void registerEffect(String id, Effect effect) {
        if (!id.contains(":")) throw new IllegalArgumentException("Addon effects require a namespace");
        EFFECTS.put(id, effect);
    }

    public static synchronized void registerDefinition(String id, JsonObject definition) {
        verifyId(id);
        JAVA.put(id, definition.deepCopy());
        install(datapack);
    }

    public static ItemStack upgradeStack(String id) {
        if (!definitions.upgrades.containsKey(id)) throw new IllegalArgumentException("Unknown upgrade " + id);
        return SoulTools.item(id);
    }

    public static ItemStack partStack(String id) {
        if (!definitions.parts.containsKey(id)) throw new IllegalArgumentException("Unknown part " + id);
        return SoulTools.item(id);
    }

    static UpgradeCatalog.Upgrade upgrade(String id) {
        UpgradeEntry entry = definitions.upgrades.get(id);
        return entry == null ? null : entry.upgrade;
    }

    static String upgradeName(String id) {
        var entry = definitions.upgrades.get(id);
        return entry == null ? id : entry.name;
    }

    static String soulResult(String id) {
        var entry = definitions.upgrades.get(id);
        return entry == null ? "" : entry.soulResult;
    }

    static Part part(String id) { return definitions.parts.get(id); }
    static List<String> upgradeIds() { return List.copyOf(definitions.upgrades.keySet()); }
    static List<String> partIds() { return List.copyOf(definitions.parts.keySet()); }
    static Effect effect(String id) { return EFFECTS.get(id); }

    static void dispatch(Player player, ItemStack equipment, java.util.function.BiConsumer<Effect, Context> action) {
        if (!SoulTools.assembled(equipment)) return;
        GearState state = SoulTools.state(equipment);
        if (!state.powered()) return;
        var kinds = new java.util.LinkedHashSet<String>();
        for (String id : state.upgrades) {
            var definition = UpgradeCatalog.get(id);
            if (definition != null && EFFECTS.containsKey(definition.kind())) kinds.add(definition.kind());
        }
        for (String kind : kinds) action.accept(EFFECTS.get(kind), new Context(player, equipment, state, state.level(kind), state.soul(kind)));
    }

    static String snapshot() { return datapack.toString(); }

    static synchronized void receive(String json) {
        install(JsonParser.parseString(json).getAsJsonObject());
    }

    static synchronized void install(JsonObject data) {
        Map<String, JsonObject> all = new LinkedHashMap<>(JAVA);
        for (var entry : data.entrySet()) all.put(entry.getKey(), entry.getValue().getAsJsonObject());
        Map<String, Tier> tiers = new LinkedHashMap<>();
        Map<String, UpgradeEntry> upgrades = new LinkedHashMap<>();
        Map<String, Part> parts = new LinkedHashMap<>();
        for (var entry : all.entrySet()) {
            String id = entry.getKey();
            JsonObject json = entry.getValue();
            try {
                verifyId(id);
                if (string(json, "kind", "").equals("upgrade_tier")) tiers.put(id,
                        new Tier(integer(json, "level", 1, 1, 1000), bool(json, "soul", false), values(json)));
            } catch (RuntimeException e) { report(id, e); }
        }
        for (var entry : all.entrySet()) {
            String id = entry.getKey();
            JsonObject json = entry.getValue();
            try {
                verifyId(id);
                String kind = string(json, "kind", "");
                String name = string(json, "name", id);
                switch (kind) {
                    case "upgrade_tier" -> { }
                    case "upgrade" -> {
                        String effect = string(json, "effect", "");
                        if (effect.isEmpty()) throw new IllegalArgumentException("effect is required");
                        Tier tier = tiers.getOrDefault(string(json, "tier", ""), new Tier(1, false));
                        Map<String, Double> parameters = new LinkedHashMap<>(tier.values());
                        parameters.putAll(values(json));
                        var upgrade = new UpgradeCatalog.Upgrade(id, effect, string(json, "category", "all"),
                                integer(json, "level", tier.level(), 1, 1000), bool(json, "soul", tier.soul()),
                                bool(json, "levelled", true), string(json, "damage_type", ""), Map.copyOf(parameters));
                        upgrades.put(id, new UpgradeEntry(upgrade, name, string(json, "soul_result", "")));
                    }
                    case "frame_tier" -> {
                        String material = string(json, "base", "diamond");
                        for (String type : Catalog.TYPES) {
                            Catalog.Gear gear = Catalog.gear(material + "_" + type);
                            if (gear == null) continue;
                            String part = id + "/" + type + "_frame";
                            parts.put(part, new Part(part, "frame", name + " " + type, gear.id(), 0, 0, 0, 0,
                                    number(json, "mining_speed", Catalog.MINING_SPEED[gear.tier()]),
                                    number(json, "damage", SoulTools.damage(gear)), number(json, "attack_speed", gear.claws() ? 2.4 : Catalog.AXE_SPEED[gear.tier()] * .7),
                                    armorStats(json, type)));
                        }
                    }
                    case "motor_tier" -> {
                        Catalog.Motor motor = Catalog.Motor.byId(string(json, "base", "diamond_motor"));
                        if (motor == Catalog.Motor.NONE) throw new IllegalArgumentException("unknown base motor");
                        parts.put(id, new Part(id, "motor", name, motor.id, integer(json, "capacity", motor.capacity, 0, 1_000_000),
                                integer(json, "recharge", motor.recharge, 0, 1_000_000), integer(json, "interval", motor.interval, 0, 100_000), 0, 0, 0, 0));
                    }
                    case "chamber_tier" -> {
                        String base = string(json, "base", "diamond_chamber");
                        if (!List.of("stone_chamber", "iron_chamber", "diamond_chamber", "netherite_chamber", "soul_chamber").contains(base))
                            throw new IllegalArgumentException("unknown base chamber");
                        int slots = integer(json, "slots", 6, -1, 1_000_000);
                        parts.put(id, new Part(id, "chamber", name, base, 0, 0, 0, slots == -1 ? Integer.MAX_VALUE : slots, 0, 0, 0));
                    }
                    default -> throw new IllegalArgumentException("unknown kind " + kind);
                }
            } catch (RuntimeException e) { report(id, e); }
        }
        definitions = new Definitions(Map.copyOf(upgrades), Map.copyOf(parts), Map.copyOf(tiers));
        datapack = data.deepCopy();
    }

    private static void verifyId(String id) {
        if (!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) throw new IllegalArgumentException("invalid addon id " + id);
    }

    private static String string(JsonObject json, String key, String fallback) { return json.has(key) ? json.get(key).getAsString() : fallback; }
    private static boolean bool(JsonObject json, String key, boolean fallback) { return json.has(key) ? json.get(key).getAsBoolean() : fallback; }
    private static int integer(JsonObject json, String key, int fallback, int min, int max) {
        int value = json.has(key) ? json.get(key).getAsInt() : fallback;
        if (value < min || value > max) throw new IllegalArgumentException(key + " outside supported range");
        return value;
    }
    private static double number(JsonObject json, String key, double fallback) {
        double value = json.has(key) ? json.get(key).getAsDouble() : fallback;
        if (!Double.isFinite(value) || value < 0) throw new IllegalArgumentException("invalid " + key);
        return value;
    }
    private static Map<String, Double> values(JsonObject json) {
        if (!json.has("values")) return Map.of();
        Map<String, Double> values = new LinkedHashMap<>();
        var entries = json.getAsJsonObject("values");
        for (var entry : entries.entrySet()) {
            double value = entry.getValue().getAsDouble();
            if (!Double.isFinite(value) || value < 0) throw new IllegalArgumentException("invalid value " + entry.getKey());
            values.put(entry.getKey(), value);
        }
        return Map.copyOf(values);
    }
    private static Map<String, Double> armorStats(JsonObject json, String type) {
        Map<String, Double> stats = new LinkedHashMap<>();
        for (String key : List.of("armor_defense", "armor_toughness", "knockback_resistance")) {
            if (!json.has(key)) continue;
            var value = json.get(key);
            if (value.isJsonObject()) {
                if (!value.getAsJsonObject().has(type)) continue;
                value = value.getAsJsonObject().get(type);
            }
            double amount = value.getAsDouble();
            if (!Double.isFinite(amount) || amount < 0) throw new IllegalArgumentException("invalid armor stat " + key);
            stats.put(key, amount);
        }
        return Map.copyOf(stats);
    }
    private static void report(String id, RuntimeException failure) {
        org.slf4j.LoggerFactory.getLogger("soultech/addons").warn("Ignoring invalid addon definition {}: {}", id, failure.getMessage());
    }

    private AddonRegistry() {}
}
