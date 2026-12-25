package net.gasharaujo.soultech;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

final class BossRewards {
    private static final String DEFEATED = "soultech_defeated_bosses";
    private static final TagKey<EntityType<?>> COMMON_BOSSES = Platform.bossTag("c");
    private static final TagKey<EntityType<?>> FORGE_BOSSES = Platform.bossTag("forge");
    private static final TagKey<EntityType<?>> EXTRA_BOSSES = Platform.bossTag(Catalog.ID);

    static void onDeath(LivingEntity boss, DamageSource source) {
        if (Platform.client(boss.level())) return;
        var responsible = source.getEntity() instanceof ServerPlayer player ? player : boss.getKillCredit();
        if (!(responsible instanceof ServerPlayer player)) return;
        var type = boss.getType();
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (id == null || !isBoss(type, id.getNamespace(), id.toString())) return;
        award(player, id.toString(), type.getDescription());
    }

    private static boolean isBoss(EntityType<?> type, String namespace, String id) {
        if (id.equals("minecraft:ender_dragon") || id.equals("minecraft:wither")
                || id.equals("minecraft:warden") || id.equals("minecraft:elder_guardian")) return true;
        var holder = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type);
        return holder.is(COMMON_BOSSES) || holder.is(FORGE_BOSSES) || holder.is(EXTRA_BOSSES)
                || (!namespace.equals("minecraft") && holder.is(Platform.bossTag(namespace)));
    }

    static void award(ServerPlayer player, String bossId, Component name) {
        CompoundTag data = player.getPersistentData();
        CompoundTag defeated = Platform.compound(data, DEFEATED);
        if (defeated.contains(bossId)) return;
        boolean vanilla = bossId.startsWith("minecraft:");
        int reward = vanilla ? Catalog.SOUL : 1;
        int balance = (int) Math.min(Integer.MAX_VALUE, (long) SoulTools.balance(player) + reward);
        defeated.putBoolean(bossId, true);
        data.put(DEFEATED, defeated);
        SoulTools.setBalance(player, balance);
        Platform.message(player, Component.translatable(vanilla
                ? "message.soultech.boss_reward" : "message.soultech.mod_boss_reward", name));
    }

    static void checklist(ServerPlayer player) {
        var defeated = Platform.compound(player.getPersistentData(), DEFEATED);
        var bosses = BuiltInRegistries.ENTITY_TYPE.stream().filter(type -> {
            var id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            return isBoss(type, id.getNamespace(), id.toString());
        }).sorted(java.util.Comparator.comparing(type -> BuiltInRegistries.ENTITY_TYPE.getKey(type).toString())).toList();
        var rows = new StringBuilder();
        for (var boss : bosses) {
            var id = BuiltInRegistries.ENTITY_TYPE.getKey(boss);
            rows.append(defeated.contains(id.toString()) ? '1' : '0').append(id).append('\n');
        }
        BalanceNetwork.bosses(player, rows.toString());
    }

    static void copyHistory(CompoundTag original, CompoundTag copy) {
        if (original.contains(DEFEATED)) copy.put(DEFEATED, Platform.compound(original, DEFEATED).copy());
    }

    private BossRewards() {}
}
