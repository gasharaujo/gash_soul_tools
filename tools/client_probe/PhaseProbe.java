package net.gasharaujo.soultech.probe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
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
public final class PhaseProbe {
    private int stage;
    private int verifiedTicks;
    private volatile Throwable error;
    private volatile boolean verified;
    // Walk into stone, wait for client push-out and server corrections, then walk out.
    private double x, y, z;
    private volatile boolean accepted;
    private boolean toggled;

    public PhaseProbe() {
        NeoForge.EVENT_BUS.addListener(this::tick);
    }

    private void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        if (stage == 3) return;
        try {
            if (stage == 0 && client.gui.screen() instanceof TitleScreen title) {
                check(client.options.getSoundSourceVolume(SoundSource.MASTER) == 0, "master volume");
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
                        var tools = Class.forName("net.gasharaujo.soultech.SoulTools");
                        var catalog = Class.forName("net.gasharaujo.soultech.Catalog");
                        var gear = catalog.getDeclaredMethod("gear", String.class);
                        gear.setAccessible(true);
                        var model = gear.invoke(null, "soul_helmet");
                        var motor = Class.forName("net.gasharaujo.soultech.Catalog$Motor");
                        var soul = java.util.Arrays.stream(motor.getEnumConstants())
                                .filter(value -> ((Enum<?>) value).name().equals("SOUL")).findFirst().orElseThrow();
                        var build = tools.getDeclaredMethod("make", model.getClass(), motor);
                        build.setAccessible(true);
                        var stack = (ItemStack) build.invoke(null, model, soul);
                        var state = tools.getMethod("state", ItemStack.class).invoke(null, stack);
                        state.getClass().getField("chamber").setInt(state, 5);
                        @SuppressWarnings("unchecked")
                        var upgrades = (java.util.List<String>) state.getClass().getField("upgrades").get(state);
                        upgrades.add("phase_soul");
                        tools.getMethod("save", ItemStack.class, state.getClass()).invoke(null, stack, state);
                        player.setItemSlot(EquipmentSlot.HEAD, stack);
                        var pos = player.blockPosition().above(4);
                        var level = player.level();
                        for (int i = -1; i <= 4; i++) {
                            for (int j = -4; j <= 5; j++) {
                                var block = j < 0 || i == 1 ? net.minecraft.world.level.block.Blocks.STONE : net.minecraft.world.level.block.Blocks.AIR;
                                level.setBlockAndUpdate(pos.offset(i, j, 0), block.defaultBlockState());
                            }
                        }
                        x = pos.getX() + .5;
                        y = pos.getY();
                        z = pos.getZ() + .5;
                        player.connection.teleport(x, y, z, 0, 0);
                        verified = true;
                    } catch (Throwable failure) {
                        error = failure;
                    }
                });
            }
            if (error != null) throw new AssertionError(error);
            if (stage != 2 || !verified) return;
            var local = client.player;
            if (++verifiedTicks > 600) throw new AssertionError("phase timeout");
            if (!toggled && verifiedTicks > 30 && Math.abs(local.getY() - y) < .01) {
                var toggle = Class.forName("net.gasharaujo.soultech.BalanceNetwork").getDeclaredMethod("toggle", String.class, boolean.class);
                toggle.setAccessible(true);
                toggle.invoke(null, "phase", true);
                toggled = true;
                verifiedTicks = 0;
            }
            if (!toggled || verifiedTicks < 20) return;
            var tools = Class.forName("net.gasharaujo.soultech.SoulTools");
            check((boolean) tools.getMethod("isPhasing", net.minecraft.world.entity.player.Player.class).invoke(null, local), "client phase enabled");
            check(!local.getAbilities().flying && !local.getAbilities().mayfly, "no flight");
            if (verifiedTicks < 30 || (verifiedTicks >= 145 && verifiedTicks < 155)) {
                local.move(net.minecraft.world.entity.MoverType.SELF, new net.minecraft.world.phys.Vec3(.1, 0, 0));
            }
            if (verifiedTicks >= 30 && verifiedTicks < 145) {
                check(Math.abs(local.getX() - x - 1) < .04 && Math.abs(local.getZ() - z) < .04, "pushed out " + local.position());
                check(!local.isInWall(), "client suffocation at " + local.position());
                check(local.getHealth() >= 20, "lost health at " + local.position() + " health=" + local.getHealth());
            }
            if (verifiedTicks == 65) {
                var render = client.gameRenderer.gameRenderState().levelRenderState;
                check(local.level().getBlockState(local.blockPosition().above()).isSolidRender(), "stone at eye height");
                check(render.playerRenderState.blockOverlay == null, "no opaque block overlay");
                check(!render.cameraRenderState.smartCull, "terrain visible inside stone");
                System.out.println("PHASE_VISIBILITY_PASSED");
            }
            if (verifiedTicks == 80) client.options.keyJump.setDown(true);
            if (verifiedTicks == 110) System.out.println("PHASE_DOWN_Y=" + local.getY());
            if (verifiedTicks == 90) client.options.keyJump.setDown(false);
            if (verifiedTicks == 100) client.options.keyShift.setDown(true);
            if (verifiedTicks == 120) client.options.keyShift.setDown(false);
            if (verifiedTicks == 135) client.options.keyJump.setDown(true);
            if (verifiedTicks == 145) client.options.keyJump.setDown(false);
            if (verifiedTicks == 75 || verifiedTicks == 96 || verifiedTicks == 128 || verifiedTicks == 165) {
                boolean exit = verifiedTicks == 165;
                int tick = verifiedTicks;
                double clientY = local.getY();
                var uuid = local.getUUID();
                server.execute(() -> {
                    try {
                        var player = server.getPlayerList().getPlayer(uuid);
                        check(Math.abs(player.getX() - x - (exit ? 2 : 1)) < .05, "server corrected movement " + player.position());
                        check(!player.isInWall() && player.getHealth() >= 20, "server suffocation");
                        if (tick == 96) {
                            check(clientY > y + 1 && player.getY() > y + 1, "jump climbs through stone " + clientY + " / " + player.getY());
                            System.out.println("PHASE_ASCENT_PASSED");
                        } else if (tick == 128) {
                            check(clientY < y - 1 && player.getY() < y - 1, "sneak descends through stone " + clientY + " / " + player.getY());
                            System.out.println("PHASE_DESCENT_PASSED");
                        } else {
                            System.out.println("PHASE_" + (exit ? "EXIT" : "INSIDE") + "_PASSED");
                        }
                        if (exit) accepted = true;
                    } catch (Throwable failure) {
                        error = failure;
                    }
                });
            }
            if (accepted) {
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


    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
