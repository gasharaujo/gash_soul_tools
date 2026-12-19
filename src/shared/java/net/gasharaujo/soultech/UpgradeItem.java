package net.gasharaujo.soultech;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class UpgradeItem extends Item {
    UpgradeItem(Properties properties) { super(properties); }

    @Override public Component getName(ItemStack stack) {
        String id = SoulTools.id(stack);
        return id.contains(":") ? Component.literal(AddonRegistry.upgradeName(id)) : super.getName(stack);
    }

    static final String SAMPLES = "trash_samples";

    private static boolean configure(ItemStack upgrade, ItemStack sample, Player player,
                                     java.util.function.Supplier<ItemStack> take, java.util.function.Predicate<ItemStack> put) {
        var definition = UpgradeCatalog.get(SoulTools.id(upgrade));
        if (definition == null || !definition.kind().equals("trash") || upgrade.getCount() != 1) return false;
        if (SoulTools.isUpgrade(sample)) return false;
        var data = Platform.data(upgrade);
        List<String> filters = new ArrayList<>(Arrays.asList(Platform.string(data, SoulTools.TRASH_FILTER).split(",")));
        filters.removeIf(String::isEmpty);
        var samples = Platform.compound(data, SAMPLES);
        if (sample.isEmpty()) {
            if (filters.isEmpty()) return false;
            if (Platform.client(player.level())) return true;
            String id = filters.get(filters.size() - 1);
            if (samples.contains(id)) {
                ItemStack saved = UpgradePlatform.decodeStack(player, Platform.compound(samples, id));
                if (saved.isEmpty() || !put.test(saved)) return true;
                samples.remove(id);
            }
            filters.remove(filters.size() - 1);
        } else {
            String id = BuiltInRegistries.ITEM.getKey(sample.getItem()).toString();
            if (filters.contains(id) || filters.size() >= definition.level() * definition.value("per_level", 8)) return true;
            if (Platform.client(player.level())) return true;
            ItemStack captured = take.get();
            if (captured.isEmpty()) return true;
            samples.put(id, UpgradePlatform.encodeStack(player, captured));
            filters.add(id);
        }
        data.putString(SoulTools.TRASH_FILTER, String.join(",", filters));
        data.put(SAMPLES, samples);
        Platform.writeData(upgrade, data);
        return true;
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack upgrade, ItemStack carried, Slot slot, ClickAction action,
                                            Player player, SlotAccess cursor) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player)) return false;
        if (!configure(upgrade, carried, player, () -> carried.split(1), cursor::set)) return false;
        slot.setChanged();
        return true;
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack upgrade, Slot slot, ClickAction action, Player player) {
        if (action != ClickAction.SECONDARY || SoulTools.assembled(slot.getItem()) || !slot.allowModification(player)) return false;
        return configure(upgrade, slot.getItem(), player, () -> slot.safeTake(1, 1, player),
                stack -> slot.mayPlace(stack) && slot.safeInsert(stack).isEmpty());
    }

    static List<Component> tooltip(ItemStack stack) {
        var definition = UpgradeCatalog.get(SoulTools.id(stack));
        if (definition == null) return List.of();
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("tooltip.soultech.upgrade." + definition.kind()));
        if (definition.levelled()) lines.add(Component.translatable("tooltip.soultech.upgrade_level", definition.level()));
        if (!definition.damageType().isEmpty()) lines.add(Component.translatable("tooltip.soultech.damage_type", definition.damageType()));
        if (definition.soul()) lines.add(Component.translatable("tooltip.soultech.upgrade_soul." + definition.kind()));
        definition.values().forEach((key, value) -> lines.add(Component.literal(key + " = " + value)));
        if (definition.kind().equals("trash")) {
            lines.add(Component.translatable("tooltip.soultech.trash_filter"));
            for (String id : Platform.string(Platform.data(stack), SoulTools.TRASH_FILTER).split(",")) {
                if (!id.isEmpty()) lines.add(Component.literal(id));
            }
        }
        return lines;
    }
}
