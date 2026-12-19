package net.gasharaujo.soultech;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

record SoulConversionRecipe(String source, String result, int stars, int quarters) {
    static List<SoulConversionRecipe> recipes() {
        List<SoulConversionRecipe> recipes = new ArrayList<>();
        for (String upgrade : Catalog.UPGRADES) {
            String result = UpgradeCatalog.soulResult(upgrade);
            if (!result.isEmpty()) recipes.add(new SoulConversionRecipe(upgrade, result, 4, 1));
        }
        for (String upgrade : AddonRegistry.upgradeIds()) {
            String result = UpgradeCatalog.soulResult(upgrade);
            if (!result.isEmpty()) recipes.add(new SoulConversionRecipe(upgrade, result, 4, 1));
        }
        recipes.add(new SoulConversionRecipe("netherite_chamber", "soul_chamber", 16, 4));
        return List.copyOf(recipes);
    }

    ItemStack input() { return SoulTools.item(source); }
    ItemStack starStack() { return new ItemStack(Items.NETHER_STAR, stars); }
    ItemStack output() { return SoulTools.item(result); }
    String id() { return "soul_conversion/" + source.replace(':', '/'); }
}
