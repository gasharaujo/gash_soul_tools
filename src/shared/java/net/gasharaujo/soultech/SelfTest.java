package net.gasharaujo.soultech;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

final class SelfTest {
    static void run(MinecraftServer server) {
        try {
            check(SoulTools.GEAR.size() == 37, "registered equipment");
            check(SoulTools.FRAMES.size() == 37, "registered frames");
            for (String recipe : List.of("rope", "iron_drill_frame", "iron_claws_frame", "iron_motor", "golden_motor",
                    "stone_chamber", "memory_accessor", "diamond_soul_workbench", "soul_extractor", "multiply_iron")) {
                check(TestPlayer.recipeExists(server, recipe), "loaded recipe " + recipe);
            }
            var level = server.overworld();
            ServerPlayer player = TestPlayer.get(level);
            BlockPos pos = new BlockPos(0, level.getSeaLevel() + 10, 0);
            level.setBlockAndUpdate(pos, Platform.block("diamond_soul_workbench").defaultBlockState());
            check(SoulTools.balance(player) == 4, "initial soul");
            use(player, pos, "soul_drill_frame", "soul_motor");
            check(SoulTools.balance(player) == 4, "reject unaffordable assembly");
            ItemStack drill = use(player, pos, "iron_drill_frame", "wooden_crank");
            check(SoulTools.state(drill).motor == Catalog.Motor.WOOD, "crank assembly");
            player.setItemInHand(InteractionHand.MAIN_HAND, drill);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            check(SoulTools.recharge(player, level, InteractionHand.MAIN_HAND), "crank recognized");
            check(SoulTools.state(drill).charge == 4, "wooden crank adds two uses");
            SoulTools.recharge(player, level, InteractionHand.MAIN_HAND);
            check(SoulTools.state(drill).charge == 4, "crank cooldown");
            check(SoulTools.correctTool(drill, Blocks.IRON_ORE.defaultBlockState()), "iron-quality drill");
            check(SoulTools.consume(drill) && SoulTools.state(drill).charge == 2, "use consumed");
            player.setItemInHand(InteractionHand.OFF_HAND, stack("stone_chamber"));
            SoulTools.blockUse(player, level, pos, InteractionHand.MAIN_HAND);
            check(SoulTools.state(drill).chamber == 1, "stone chamber");
            player.setItemInHand(InteractionHand.OFF_HAND, stack("speed_soul"));
            SoulTools.blockUse(player, level, pos, InteractionHand.MAIN_HAND);
            check(SoulTools.balance(player) == 0, "installed soul upgrade spends one");
            check(SoulTools.miningSpeed(drill, Blocks.STONE.defaultBlockState()) == 306, "soul drilling speed");
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            SoulTools.blockUse(player, level, pos, InteractionHand.MAIN_HAND);
            check(SoulTools.balance(player) == 4 && SoulTools.state(drill).upgrades.isEmpty(), "upgrade removed and refunded");
            ItemStack armor = use(player, pos, "soul_helmet_frame", "soul_motor");
            check(SoulTools.balance(player) == 2, "armor parts cost quarters");
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, armor);
            check(SoulTools.absorb(player, 8) == 7, "Soul armor reduces incoming damage by one eighth");
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, ItemStack.EMPTY);
            level.setBlockAndUpdate(pos, Platform.block("soul_extractor").defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, armor);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            SoulTools.blockUse(player, level, pos, InteractionHand.MAIN_HAND);
            check(armor.isEmpty() && SoulTools.balance(player) == 4, "extractor refunds once");

            for (Catalog.Motor motor : Catalog.Motor.values()) {
                if (motor.interval == 0) continue;
                var state = new GearState();
                state.motor = motor;
                check(state.recharge(100), "motor accepts fuel " + motor);
                check(!state.process(100 + motor.interval - 1), "processing cadence " + motor);
                check(state.process(100 + motor.interval) && state.charge == 2, "motor processing " + motor);
                state.process(100L + motor.interval * motor.recharge);
                check(state.charge == 2 * Math.min(motor.capacity, motor.recharge), "motor recharge capacity " + motor);
            }

            var full = new GearState();
            full.motor = Catalog.Motor.SOUL;
            full.chamber = 1;
            full.upgrades.add("multiply_iron");
            ItemStack fullDrill = stack("soul_drill");
            SoulTools.save(fullDrill, full);
            var drops = new ArrayList<>(List.of(new ItemStack(Items.DIAMOND, 64)));
            SoulTools.modifyLoot(fullDrill, drops, RandomSource.create(42));
            check(drops.size() == 2 && drops.get(1).getCount() == 64, "multiply respects stack capacity");
            System.out.println("SOULTECH_SELFTEST_PASSED");
        } catch (Throwable failure) {
            System.err.println("SOULTECH_SELFTEST_FAILED");
            failure.printStackTrace();
        } finally {
            server.halt(false);
        }
    }

    private static ItemStack use(ServerPlayer player, BlockPos pos, String main, String off) {
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack(main));
        player.setItemInHand(InteractionHand.OFF_HAND, stack(off));
        check(SoulTools.blockUse(player, player.level(), pos, InteractionHand.MAIN_HAND), "workbench interaction");
        String gear = main.substring(0, main.length() - "_frame".length());
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack found = player.getInventory().getItem(i);
            if (found.is(Platform.item(gear))) return found.copy();
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack stack(String id) { return new ItemStack(Platform.item(id)); }

    private static void check(boolean reached, String step) {
        if (!reached) throw new IllegalStateException(step);
    }

    private SelfTest() {}
}
