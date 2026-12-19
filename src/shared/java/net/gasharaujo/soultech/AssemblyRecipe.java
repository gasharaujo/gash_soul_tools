package net.gasharaujo.soultech;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;

record AssemblyRecipe(Catalog.Gear gear, Catalog.Motor motor) {
    static List<AssemblyRecipe> recipes() {
        var recipes = new ArrayList<AssemblyRecipe>();
        for (var gear : Catalog.gear()) {
            for (var motor : Catalog.Motor.values()) {
                if (motor != Catalog.Motor.NONE) recipes.add(new AssemblyRecipe(gear, motor));
            }
        }
        return recipes;
    }

    static List<ItemStack> examples() {
        return Catalog.gear().stream().map(gear -> SoulTools.make(gear,
                gear.soul() ? Catalog.Motor.SOUL : Catalog.Motor.STONE)).toList();
    }

    static String variant(ItemStack stack) {
        var gear = SoulTools.gear(stack);
        return gear == null ? "" : gear.id();
    }

    String id() { return "assembly/" + gear.id() + "/" + motor.id; }
    ItemStack frame() { return new ItemStack(Platform.item(gear.frame())); }
    ItemStack engine() { return new ItemStack(Platform.item(motor.id)); }
    ItemStack output() { return SoulTools.make(gear, motor); }
}
