package net.gasharaujo.soultech.probe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = "soultools_probe", dist = Dist.CLIENT)
public final class LostLabsProbe {
    private int stage;
    private volatile Throwable error;
    private volatile boolean verified;

    public LostLabsProbe() {
        NeoForge.EVENT_BUS.addListener(this::tick);
    }

    private void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        try {
            if (stage == 0 && client.gui.screen() instanceof TitleScreen title) {
                check(client.options.getSoundSourceVolume(SoundSource.MASTER) == 0, "master volume");
                check(client.getResourceManager().getResource(id("textures/gui/sprites/hud/soul_full.png")).isPresent(), "soul HUD sprite");
                stage = 1;
                System.out.println("SOULTECH_CLIENT_RESOURCES_PASSED");
                client.createWorldOpenFlows().createFreshLevel("Soul Tools Probe",
                        new LevelSettings("Soul Tools Probe", GameType.SURVIVAL, LevelSettings.DifficultySettings.DEFAULT,
                                true, WorldDataConfiguration.DEFAULT), new WorldOptions(51, false, false),
                        WorldPresets::createTestWorldDimensions, title);
            }
            var server = client.getSingleplayerServer();
            if (stage == 1 && client.player != null && server != null) {
                var uuid = client.player.getUUID();
                stage = 2;
                server.execute(() -> {
                    try {
                        var player = server.getPlayerList().getPlayer(uuid);
                        check(player.getPersistentData().getIntOr("soultech_quarters", -1) == 4, "initialized player's soul balance");
                        var helmet = BuiltInRegistries.ITEM.getValue(id("soul_helmet"));
                        var stack = new ItemStack(helmet);
                        var component = stack.get(DataComponents.EQUIPPABLE);
                        check(component != null && component.assetId().orElseThrow().identifier().equals(id("soul")), "worn armor model");
                        player.setItemSlot(EquipmentSlot.HEAD, stack);
                        verified = true;
                    } catch (Throwable failure) {
                        error = failure;
                    }
                });
            }
            if (error != null) throw new AssertionError(error);
            if (stage == 2 && verified && client.player.getItemBySlot(EquipmentSlot.HEAD)
                    .is(BuiltInRegistries.ITEM.getValue(id("soul_helmet")))) {
                stage = 3;
                System.out.println("SOULTECH_CLIENT_WORLD_PASSED");
                client.stop();
            }
        } catch (Throwable failure) {
            stage = 3;
            System.err.println("SOULTECH_CLIENT_FAILED");
            failure.printStackTrace();
            client.stop();
        }
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath("soultech", path); }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
