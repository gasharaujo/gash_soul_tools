package net.gasharaujo.soultech;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

record BoonRecipe(String source, Item result, String tier) {
    static List<BoonRecipe> recipes() {
        List<BoonRecipe> recipes = new ArrayList<>();
        for (String ore : List.of("coal_ore", "iron_ore", "copper_ore", "gold_ore", "redstone_ore", "lapis_ore", "diamond_ore", "emerald_ore")) {
            add(recipes, "stone", Platform.vanillaItem(ore));
            add(recipes, "deepslate", Platform.vanillaItem("deepslate_" + ore));
        }
        for (String ore : List.of("nether_quartz_ore", "nether_gold_ore", "ancient_debris")) add(recipes, "netherrack", Platform.vanillaItem(ore));
        add(recipes, "sand", Platform.vanillaItem("prismarine"));
        add(recipes, "red_sand", Platform.vanillaItem("prismarine"));
        var ores = TagKey.create(Registries.ITEM, Platform.key("ores"));
        for (Item item : BuiltInRegistries.ITEM) {
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (id.getNamespace().equals("minecraft") || !new ItemStack(item).is(ores)) continue;
            String path = id.getPath();
            add(recipes, path.contains("deepslate") ? "deepslate" : path.contains("nether") ? "netherrack" : "stone", item);
        }
        return List.copyOf(recipes);
    }

    private static void add(List<BoonRecipe> recipes, String source, Item result) {
        for (String tier : List.of("iron", "gold", "diamond", "netherite", "soul")) recipes.add(new BoonRecipe(source, result, tier));
    }

    ItemStack block() { return new ItemStack(Platform.vanillaItem(source)); }
    ItemStack output() { return new ItemStack(result); }
    ItemStack upgrade() { return SoulTools.item("boon_of_stone_" + tier); }
    String id() { return "boon/" + source + "/" + BuiltInRegistries.ITEM.getKey(result).toString().replace(':', '/') + "/" + tier; }
}
