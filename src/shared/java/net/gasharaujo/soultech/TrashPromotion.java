package net.gasharaujo.soultech;

import java.util.List;
import net.minecraft.world.item.ItemStack;

record TrashPromotion(String tier) {
    static List<TrashPromotion> recipes() { return List.of(new TrashPromotion("gold"), new TrashPromotion("diamond"), new TrashPromotion("netherite")); }
    ItemStack previous() { return SoulTools.item(TrashUpgradeRecipe.previous(tier)); }
    ItemStack metal() { return TrashUpgradeRecipe.metal(tier); }
    ItemStack output() { return SoulTools.item("trash_" + tier); }
}
