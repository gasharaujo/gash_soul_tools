package net.gasharaujo.soultech;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

final class WorkstationInfo {
    static List<Component> lines(BlockState state) {
        return lines(state.getBlock());
    }

    static List<Component> lines(Block block) {
        if (block == Platform.block("soul_extractor")) {
            return List.of(text("read.extractor"), text("read.extractor_refund"));
        }
        int tier = Platform.benchTier(block);
        if (tier < 0) return List.of();
        var assembly = text("read.bench");
        var parts = text("read.swap");
        return tier < 3 ? List.of(assembly, parts) : List.of(assembly, parts, text("read.soul"));
    }

    private static Component text(String key) {
        return Component.translatable("tooltip.soultech." + key).withStyle(ChatFormatting.GRAY);
    }

    private WorkstationInfo() {}
}
