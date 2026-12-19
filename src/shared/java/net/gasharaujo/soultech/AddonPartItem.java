package net.gasharaujo.soultech;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class AddonPartItem extends Item {
    AddonPartItem(Properties properties) { super(properties); }

    @Override public Component getName(ItemStack stack) {
        var part = AddonRegistry.part(SoulTools.id(stack));
        return part == null ? super.getName(stack) : Component.literal(part.name());
    }
}
