package net.gasharaujo.soultech;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class UpgradeEffects {
    static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Map<Player, List<DelayedHit>> ECHOES = new WeakHashMap<>();
    private static final Map<Player, List<Slash>> SLASHES = new WeakHashMap<>();
    private static final Map<Player, Long> LAST_SWING = new WeakHashMap<>();
    private static final Map<Player, Float> ATTACK_AMOUNTS = new WeakHashMap<>();
    private static final ThreadLocal<Boolean> AREA_BREAK = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Boolean> UPGRADE_DAMAGE = ThreadLocal.withInitial(() -> false);

    private record Worn(ItemStack stack, GearState state) {}
    private record DelayedHit(LivingEntity target, long time, float amount, boolean chain, String damageType) {}
    private record Slash(Vec3 position, Vec3 direction, int life, float amount, boolean chain, String damageType) {}

    private static List<Worn> armor(LivingEntity entity) {
        List<Worn> worn = new ArrayList<>();
        for (EquipmentSlot slot : ARMOR) {
            ItemStack stack = entity.getItemBySlot(slot);
            Catalog.Gear gear = SoulTools.gear(stack);
            if (gear == null || !gear.armor() || Equipment.slot(gear) != slot) continue;
            GearState state = SoulTools.state(stack);
            if (state.powered()) worn.add(new Worn(stack, state));
        }
        return worn;
    }

    static boolean hasArmor(LivingEntity entity, String kind) {
        return armor(entity).stream().anyMatch(worn -> worn.state.has(kind));
    }

    static boolean soulArmor(LivingEntity entity, String kind) {
        return armor(entity).stream().anyMatch(worn -> worn.state.soul(kind));
    }

    private static int level(List<Worn> armor, String kind) {
        var levels = armor.stream().mapToInt(worn -> worn.state.level(kind));
        return GearState.stacks(kind) ? levels.sum() : levels.max().orElse(0);
    }

    private static double amount(List<Worn> armor, String kind, double perLevel) {
        var amounts = armor.stream().mapToDouble(worn -> worn.state.amount(kind, perLevel));
        return GearState.stacks(kind) ? amounts.sum() : amounts.max().orElse(0);
    }

    private static double soulValue(List<Worn> armor, String kind, double fallback) {
        return armor.stream().filter(worn -> worn.state.soul(kind)).findFirst().map(worn -> worn.state.soulValue(kind, fallback)).orElse(fallback);
    }

    private static boolean soul(List<Worn> armor, String kind) {
        return armor.stream().anyMatch(worn -> worn.state.soul(kind));
    }

    private static boolean spend(List<Worn> armor, String kind, int uses, boolean freeSoul) {
        if (freeSoul && soul(armor, kind)) return true;
        for (Worn piece : armor) {
            GearState state = SoulTools.state(piece.stack);
            if (!state.has(kind) || !state.powered()) continue;
            int cost = (int) Math.ceil(state.parameter(kind, "cost", uses));
            if (state.spend(cost)) {
                SoulTools.save(piece.stack, state);
                return true;
            }
        }
        return false;
    }

    static void tick(Player player) {
        List<Worn> armor = armor(player);
        double flat = amount(armor, "health_flat", 2);
        double health = amount(armor, "health_multiply", .05);
        double speed = amount(armor, "speed", .2);
        double reach = amount(armor, "reach", 1);
        double baseHealth = UpgradePlatform.baseHealth(player);
        double cappedHealth = Math.max(baseHealth, Platform.maxUpgradeHealth());
        flat = Math.min(flat, cappedHealth - baseHealth);
        double multiplier = soul(armor, "health_multiply") ? soulValue(armor, "health_multiply", 3) : health;
        multiplier = Math.min(multiplier, Math.max(0, cappedHealth / Math.max(1, baseHealth + flat) - 1));
        if (!Platform.client(player.level())) {
            UpgradePlatform.attribute(player, "health", flat, false);
            UpgradePlatform.absorptionAttribute(player, soul(armor, "health_flat") ? flat : 0);
            UpgradePlatform.attribute(player, "health_multiplier", multiplier, true);
            if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
        }
        UpgradePlatform.attribute(player, "step", amount(armor, "step_assist", 1), false);
        UpgradePlatform.attribute(player, "speed", speed * (soul(armor, "speed") ? soulValue(armor, "speed", 3) : 1), true);
        UpgradePlatform.attribute(player, "strength", soul(armor, "strength") ? soulValue(armor, "strength", .5) : amount(armor, "strength", .05), true);
        UpgradePlatform.attribute(player, "luck", amount(armor, "luck", 1), false);
        UpgradePlatform.attribute(player, "block_reach", reach * (soul(armor, "reach") ? soulValue(armor, "reach", 2) : 1), false);
        UpgradePlatform.attribute(player, "entity_reach", reach * (soul(armor, "reach") ? soulValue(armor, "reach", 2) : 1), false);
        UpgradePlatform.attribute(player, "weapon_damage", dualBonus(player), false);
        if (Platform.client(player.level())) return;

        AddonRegistry.dispatch(player, player.getMainHandItem(), AddonRegistry.Effect::tick);
        AddonRegistry.dispatch(player, player.getOffhandItem(), AddonRegistry.Effect::tick);
        armor.forEach(piece -> AddonRegistry.dispatch(player, piece.stack, AddonRegistry.Effect::tick));

        long time = player.level().getGameTime();
        if (time % 20 == 0) {
            if (level(armor, "night_vision") > 0) UpgradePlatform.effect(player, "night_vision", 260, 0);
            if (level(armor, "breathing") > 0) UpgradePlatform.effect(player, "water_breathing", 60, 0);
            int regen = (int) amount(armor, "regeneration", 1);
            if (regen > 0) UpgradePlatform.effect(player, "regeneration", 60, regen - 1);
            if (soul(armor, "health_flat")) player.setAbsorptionAmount(Math.max(player.getAbsorptionAmount(), (float) flat));
            if (soul(armor, "feeding")) {
                player.getFoodData().setFoodLevel(20);
                player.getFoodData().setSaturation(20);
            } else if (level(armor, "feeding") > 0 && player.getFoodData().getFoodLevel() < 20) feed(player);
            UpgradePlatform.radiation(player, armor.stream().filter(piece -> piece.state.has("radiation_shielding")).map(Worn::stack).toList());
        }
        if (level(armor, "lava_immunity") > 0) player.clearFire();
        if (level(armor, "breathing") > 0) player.setAirSupply(player.getMaxAirSupply());
        boolean soulVision = soul(armor, "night_vision");
        boolean soulDebuff = soul(armor, "debuff_remover");
        if (soulVision || level(armor, "debuff_remover") > 0) {
            var data = player.getPersistentData();
            for (var effect : List.copyOf(player.getActiveEffects())) {
                boolean harmful = UpgradePlatform.harmful(effect);
                if (soulVision && UpgradePlatform.visionDebuff(effect) || soulDebuff && harmful) {
                    UpgradePlatform.removeEffect(player, effect);
                } else if (harmful && time >= Platform.longValue(data, "soultech_debuff_ready")
                        && spend(armor, "debuff_remover", 32, false)) {
                    UpgradePlatform.removeEffect(player, effect);
                    data.putLong("soultech_debuff_ready", time + 20);
                }
            }
        }
        updateFlight(player, armor, time);
        if (time % 20 == 0) solar(player);
        tickAttacks(player, time);
    }

    private static void feed(Player player) {
        Inventory inventory = player.getInventory();
        if (eat(player, Inventory.SLOT_OFFHAND)) return;
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) if (eat(player, slot)) return;
    }

    private static boolean eat(Player player, int slot) {
        Inventory inventory = player.getInventory();
        ItemStack stack = inventory.getItem(slot);
        if (!UpgradePlatform.food(stack, player)) return false;
        inventory.setItem(slot, stack.finishUsingItem(player.level(), player));
        inventory.setChanged();
        return true;
    }

    private static void updateFlight(Player player, List<Worn> armor, long time) {
        CompoundTag data = player.getPersistentData();
        boolean phase = enabled(player, "phase", false) && level(armor, "phase") > 0;
        if (phase && time >= Platform.longValue(data, "soultech_phase_ready")) {
            if (spend(armor, "phase", 5, true)) data.putLong("soultech_phase_ready", time + 20);
            else {
                data.putInt("soultech_toggle_phase", 0);
                Platform.syncControls(player);
            }
        }
        boolean flying = soul(armor, "flight") && enabled(player, "flight_mode", true);
        var abilities = player.getAbilities();
        boolean granted = Platform.integer(data, "soultech_granted_flight") == 1;
        if (flying && !abilities.mayfly) {
            abilities.mayfly = true;
            data.putInt("soultech_granted_flight", 1);
            player.onUpdateAbilities();
        } else if (!flying && granted) {
            data.putInt("soultech_granted_flight", 0);
            if (!player.isCreative() && !player.isSpectator()) {
                abilities.mayfly = false;
                abilities.flying = false;
                player.onUpdateAbilities();
            }
        }
    }

    static boolean enabled(Player player, String kind, boolean defaultEnabled) {
        var data = player.getPersistentData();
        String key = "soultech_toggle_" + kind;
        return data.contains(key) ? Platform.integer(data, key) != 0 : defaultEnabled;
    }

    static void toggle(Player player, String kind) {
        boolean defaultEnabled = !kind.equals("phase");
        setToggle(player, kind, !enabled(player, kind, defaultEnabled));
    }

    static void setToggle(Player player, String kind, boolean next) {
        if (kind.equals("boss_checklist")) {
            if (player instanceof ServerPlayer serverPlayer) BossRewards.checklist(serverPlayer);
            return;
        }
        if (kind.equals("air_slash")) {
            if (airSlash(player)) {
                SoulTools.consume(player.getMainHandItem());
                player.resetAttackStrengthTicker();
            }
            return;
        }
        if (kind.equals("hammer_radius") || kind.equals("hammer_depth")) {
            GearState state = SoulTools.state(player.getMainHandItem());
            int radius = maxRadius(state);
            boolean area = kind.equals("hammer_radius");
            if (radius <= 0 || !area && !state.soul("hammer")) return;
            int max = area ? radius : radius * 2 + 1;
            int value = setting(player, kind, max) % max + 1;
            player.getPersistentData().putInt("soultech_" + kind, value);
            Platform.message(player, net.minecraft.network.chat.Component.translatable("key.soultech." + kind)
                    .append(" " + (area ? (2 * value + 1) + "×" + (2 * value + 1) : value)));
            return;
        }
        if (!CONTROL_KEYS.contains(kind)) return;
        if (kind.equals("phase") && next) {
            if (!spend(armor(player), "phase", 5, true)) {
                Platform.message(player, net.minecraft.network.chat.Component.translatable("message.soultech.empty_motor"));
                Platform.syncControls(player);
                return;
            }
            player.getPersistentData().putLong("soultech_phase_ready", player.level().getGameTime() + 20);
        }
        player.getPersistentData().putInt("soultech_toggle_" + kind, next ? 1 : 0);
        Platform.syncControls(player);
        Platform.message(player, net.minecraft.network.chat.Component.translatable("message.soultech.toggle",
                net.minecraft.network.chat.Component.translatable("key.soultech." + kind),
                net.minecraft.network.chat.Component.translatable(next ? "message.soultech.enabled" : "message.soultech.disabled")));
    }

    static final List<String> CONTROL_KEYS = List.of("silk_touch", "magnet", "magnet_target", "phase", "flight_drift", "flight_mode", "trash");

    static int controlBits(Player player) {
        int bits = 0;
        for (int i = 0; i < CONTROL_KEYS.size(); i++) {
            String kind = CONTROL_KEYS.get(i);
            if (enabled(player, kind, !kind.equals("phase"))) bits |= 1 << i;
        }
        return bits;
    }

    static void applyControls(Player player, int bits) {
        for (int i = 0; i < CONTROL_KEYS.size(); i++) player.getPersistentData().putInt("soultech_toggle_" + CONTROL_KEYS.get(i), (bits & 1 << i) == 0 ? 0 : 1);
    }

    private static void solar(Player player) {
        Set<ItemStack> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (seen.add(stack)) solar(player, stack);
        }
        for (EquipmentSlot slot : ARMOR) {
            ItemStack stack = player.getItemBySlot(slot);
            if (seen.add(stack)) solar(player, stack);
        }
    }

    private static void solar(Player player, ItemStack stack) {
        if (!SoulTools.assembled(stack)) return;
        GearState state = SoulTools.state(stack);
        int uses = (int) state.amount("solar", 5);
        if (uses > 0 && (state.soul("solar") || UpgradePlatform.inSun(player)) && state.restore(uses)) SoulTools.save(stack, state);
    }

    static boolean protects(LivingEntity entity, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        List<Worn> armor = armor(entity);
        if (entity instanceof Player player) {
            boolean[] protectedByAddon = {false};
            armor.forEach(piece -> AddonRegistry.dispatch(player, piece.stack, (effect, context) -> {
                if (effect.protects(context, source)) protectedByAddon[0] = true;
            }));
            if (protectedByAddon[0]) return true;
        }
        if (source.is(DamageTypeTags.IS_FIRE) && level(armor, "lava_immunity") > 0) return true;
        if (level(armor, "monk") > 0 && source.is(DamageTypeTags.IS_PROJECTILE)) {
            if (soul(armor, "monk") && entity instanceof Player player && source.getDirectEntity() != null) {
                ItemStack item = UpgradePlatform.projectileItem(source.getDirectEntity());
                if (!item.isEmpty()) {
                    SoulTools.give(player, item);
                    source.getDirectEntity().discard();
                }
            }
            return true;
        }
        if (soul(armor, "breathing") && UpgradePlatform.suffocation(source)) return true;
        if (level(armor, "breathing") > 0 && UpgradePlatform.spaceSuffocation(source)) return true;
        if (level(armor, "radiation_shielding") > 0 && UpgradePlatform.radiationDamage(source)) return true;
        double chance = Math.min(Platform.maxEvasion(), amount(armor, "evasion", .06));
        return chance > 0 && entity.getRandom().nextDouble() < chance;
    }

    static boolean deathProtection(LivingEntity entity) {
        if (!(entity instanceof Player player)) return false;
        List<Worn> armor = armor(entity);
        if (level(armor, "death_protection") == 0) return false;
        long time = player.level().getGameTime();
        var data = player.getPersistentData();
        if (time < Platform.longValue(data, "soultech_totem_ready")) return false;
        boolean soul = soul(armor, "death_protection");
        if (!spend(armor, "death_protection", Platform.deathProtectionUses(), true)) return false;
        data.putLong("soultech_totem_ready", time + (soul ? 300 : 600));
        player.setHealth(1);
        player.removeAllEffects();
        UpgradePlatform.effect(player, "regeneration", 900, 1);
        UpgradePlatform.effect(player, "absorption", 100, 1);
        UpgradePlatform.effect(player, "fire_resistance", 800, 0);
        player.level().broadcastEntityEvent(player, (byte) 35);
        return true;
    }

    static float heal(LivingEntity entity, float amount) {
        List<Worn> armor = armor(entity);
        return soul(armor, "regeneration") ? (float) (amount * soulValue(armor, "regeneration", 2)) : amount;
    }

    static double soulStepLevel(LivingEntity entity) {
        List<Worn> armor = armor(entity);
        return soul(armor, "step_assist") ? amount(armor, "step_assist", 1) : 0;
    }

    static double chestMultiplier(Player player) {
        var armor = armor(player);
        return soul(armor, "luck") ? soulValue(armor, "luck", 2) : 1;
    }

    static double dualBonus(Player player) {
        var state = SoulTools.state(player.getMainHandItem());
        if (state.gear == null || !state.gear.claws()) return 0;
        return weaponBonus(player) - SoulTools.damageBonus(state);
    }

    static double weaponBonus(Player player) {
        ItemStack main = player.getMainHandItem();
        GearState state = SoulTools.state(main);
        if (state.gear == null || state.gear.armor() || state.gear.drill() || !state.powered()) return 0;
        double bonus = SoulTools.damageBonus(state);
        GearState off = SoulTools.state(player.getOffhandItem());
        if (state.gear.claws() && off.gear != null && off.gear.claws() && off.powered()) {
            double other = off.amount("damage", 2) * (off.soul("damage") ? off.soulValue("damage", 2) : 1);
            return GearState.stacks("damage") ? (bonus + other) * (state.gear.soul() && off.gear.soul() ? 1 : .6) : Math.max(bonus, other);
        }
        return bonus;
    }

    static String damageType(GearState state) {
        return state.upgrades.stream().map(UpgradeCatalog::get).filter(upgrade -> upgrade != null && !upgrade.damageType().isEmpty())
                .map(UpgradeCatalog.Upgrade::damageType).findFirst().orElse("");
    }

    static boolean dualWeapon(GearState main, GearState off) {
        return main.gear != null && main.gear.claws() && main.powered() && off.gear != null && off.gear.claws() && off.powered();
    }

    static double weaponAmount(Player player, String kind, double perLevel) {
        GearState main = SoulTools.state(player.getMainHandItem());
        GearState off = SoulTools.state(player.getOffhandItem());
        double primary = main.amount(kind, perLevel);
        if (!dualWeapon(main, off)) return primary;
        double secondary = off.amount(kind, perLevel);
        return GearState.stacks(kind) ? (primary + secondary) * (main.gear.soul() && off.gear.soul() ? 1 : .6) : Math.max(primary, secondary);
    }

    static boolean weaponSoul(Player player, String kind) {
        GearState main = SoulTools.state(player.getMainHandItem());
        GearState off = SoulTools.state(player.getOffhandItem());
        return main.soul(kind) || dualWeapon(main, off) && off.soul(kind);
    }

    static String damageType(Player player) {
        GearState main = SoulTools.state(player.getMainHandItem());
        String primary = damageType(main);
        GearState off = SoulTools.state(player.getOffhandItem());
        return primary.isEmpty() && dualWeapon(main, off) ? damageType(off) : primary;
    }

    static boolean typedAttack(Player player, LivingEntity target, GearState state, float strength) {
        String type = damageType(player);
        if (type.isEmpty()) return false;
        float amount = attackAmount(player, strength);
        if (damage(player, target, amount, type)) {
            weaponHit(player, target, amount);
            SoulTools.weaponHit(player);
        }
        player.resetAttackStrengthTicker();
        return true;
    }

    static float attackAmount(Player player, float strength) {
        return (float) (UpgradePlatform.attackDamage(player) * (.2 + .8 * strength * strength));
    }

    static void recordAttack(Player player, float strength) { ATTACK_AMOUNTS.put(player, attackAmount(player, strength)); }

    static void weaponHit(Player player, LivingEntity target) {
        weaponHit(player, target, ATTACK_AMOUNTS.getOrDefault(player, attackAmount(player, 1)));
    }

    static void weaponHit(Player player, LivingEntity target, float amount) {
        if (UPGRADE_DAMAGE.get() || !(player.level() instanceof ServerLevel)) return;
        GearState state = SoulTools.state(player.getMainHandItem());
        if (state.gear == null || !state.powered()) return;
        AddonRegistry.dispatch(player, player.getMainHandItem(), (effect, context) -> effect.hit(context, target, amount));
        double fraction = weaponAmount(player, "echo", .2);
        if (fraction > 0) ECHOES.computeIfAbsent(player, ignored -> new ArrayList<>()).add(
                new DelayedHit(target, player.level().getGameTime() + (long) state.parameter("echo", "delay", 20), (float) (amount * fraction),
                        weaponSoul(player, "echo"), damageType(player)));
    }

    static boolean airSlash(Player player) {
        if (!(player.level() instanceof ServerLevel) || player.getAttackStrengthScale(.5f) < .99f) return false;
        ItemStack stack = player.getMainHandItem();
        GearState state = SoulTools.state(stack);
        if (state.gear == null || state.gear.armor() || state.gear.drill() || !state.powered()) return false;
        double fraction = weaponAmount(player, "air_slash", .2);
        long time = player.level().getGameTime();
        if (fraction <= 0 || LAST_SWING.getOrDefault(player, Long.MIN_VALUE) == time) return false;
        LAST_SWING.put(player, time);
        SLASHES.computeIfAbsent(player, ignored -> new ArrayList<>()).add(new Slash(player.getEyePosition(),
                player.getLookAngle().normalize(), 16, (float) (attackAmount(player, 1) * fraction),
                weaponSoul(player, "air_slash"), damageType(player)));
        return true;
    }

    static void tickAttacks(Player player, long time) {
        if (!(player.level() instanceof ServerLevel level)) return;
        List<DelayedHit> echoes = ECHOES.get(player);
        if (echoes != null) echoes.removeIf(hit -> {
            if (hit.time > time) return false;
            if (hit.target.isAlive() && hit.target.level() == level) {
                damage(player, hit.target, hit.amount, hit.damageType);
                if (hit.chain) chain(player, hit.target, hit.amount, hit.damageType);
            } else if (hit.chain && hit.target.level() == level) chain(player, hit.target, hit.amount, hit.damageType);
            return true;
        });
        List<Slash> slashes = SLASHES.get(player);
        if (slashes == null) return;
        List<Slash> next = new ArrayList<>();
        for (Slash slash : slashes) {
            Vec3 end = slash.position.add(slash.direction.scale(1.5));
            if (level.clip(new net.minecraft.world.level.ClipContext(slash.position, end,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player))
                    .getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) continue;
            UpgradePlatform.slashParticles(level, end);
            LivingEntity hit = level.getEntitiesOfClass(LivingEntity.class, new AABB(slash.position, end).inflate(.8),
                    candidate -> candidate != player && candidate.isAlive() && candidate.isAttackable()).stream()
                    .min(java.util.Comparator.comparingDouble(candidate -> candidate.position().distanceToSqr(slash.position))).orElse(null);
            if (hit != null) {
                damage(player, hit, slash.amount, slash.damageType);
                if (slash.chain) chain(player, hit, slash.amount, slash.damageType);
            } else if (slash.life > 1) next.add(new Slash(end, slash.direction, slash.life - 1, slash.amount, slash.chain, slash.damageType));
        }
        SLASHES.put(player, next);
    }

    private static int category(LivingEntity entity) {
        return entity instanceof Player ? 0 : entity instanceof NeutralMob ? 1 : entity instanceof Enemy ? 2 : 3;
    }

    private static void chain(Player player, LivingEntity first, float amount, String type) {
        if (!(player.level() instanceof ServerLevel level)) return;
        Vec3 origin = first.position();
        var targets = level.getEntitiesOfClass(LivingEntity.class, first.getBoundingBox().inflate(8), candidate ->
                candidate != player && candidate != first && candidate.isAlive() && candidate.isAttackable()
                && category(candidate) == category(first) && candidate.position().distanceToSqr(origin) <= 64);
        LivingEntity current = first;
        while (!targets.isEmpty()) {
            Vec3 from = current.position();
            LivingEntity next = targets.stream().filter(candidate -> candidate.isAlive() && candidate.position().distanceToSqr(origin) <= 64)
                    .min(java.util.Comparator.comparingDouble(candidate -> candidate.position().distanceToSqr(from))).orElse(null);
            if (next == null) break;
            targets.remove(next);
            damage(player, next, amount, type);
            current = next;
        }
    }

    private static boolean damage(Player player, LivingEntity target, float amount, String type) {
        UPGRADE_DAMAGE.set(true);
        try { return UpgradePlatform.damage(player, target, amount, type); }
        finally { UPGRADE_DAMAGE.remove(); }
    }

    private static int maxRadius(GearState state) {
        return state.level("hammer") * (state.gear != null && state.gear.soul() ? 2 : 1);
    }

    private static int setting(Player player, String key, int max) {
        int chosen = Platform.integer(player.getPersistentData(), "soultech_" + key);
        return chosen <= 0 ? max : Math.min(max, chosen);
    }

    static void areaBreak(ServerPlayer player, BlockPos center) {
        if (AREA_BREAK.get()) return;
        ItemStack tool = player.getMainHandItem();
        GearState state = SoulTools.state(tool);
        int radius = setting(player, "hammer_radius", maxRadius(state));
        if (state.gear == null || !state.gear.drill() || radius == 0 || !state.powered()) return;
        var level = (ServerLevel) player.level();
        Vec3 look = player.getLookAngle();
        double ax = Math.abs(look.x), ay = Math.abs(look.y), az = Math.abs(look.z);
        var face = ax >= ay && ax >= az ? (look.x > 0 ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST)
                : ay >= az ? (look.y > 0 ? net.minecraft.core.Direction.UP : net.minecraft.core.Direction.DOWN)
                : (look.z > 0 ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH);
        int depth = state.soul("hammer") ? setting(player, "hammer_depth", maxRadius(state) * 2 + 1) : 1;
        AREA_BREAK.set(true);
        try {
            for (int d = 0; d < depth; d++) for (int x = -radius; x <= radius; x++) for (int y = -radius; y <= radius; y++) {
                BlockPos pos = switch (face.getAxis()) {
                    case X -> center.offset(face.getStepX() * d, x, y);
                    case Y -> center.offset(x, face.getStepY() * d, y);
                    case Z -> center.offset(x, y, face.getStepZ() * d);
                };
                if (pos.equals(center) || !level.hasChunkAt(pos) || !level.mayInteract(player, pos)) continue;
                GearState remaining = SoulTools.state(tool);
                if (!remaining.powered() || remaining.motor != Catalog.Motor.SOUL && remaining.charge <= remaining.usesCost()) return;
                BlockState block = level.getBlockState(pos);
                if (block.isAir() || block.getDestroySpeed(level, pos) < 0 || !SoulTools.correctTool(tool, block)) continue;
                player.gameMode.destroyBlock(pos);
            }
        } finally { AREA_BREAK.remove(); }
    }

    private UpgradeEffects() {}
}
