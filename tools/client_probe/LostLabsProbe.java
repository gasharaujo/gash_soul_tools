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
    private int verifiedTicks;
    private volatile Throwable error;
    private volatile boolean verified;
    private boolean checklistRequested;
    private boolean checklistVerified;
    private boolean sophisticated;
    private int hudTicks;
    private int hudModes;
    private boolean hudVerified;

    public LostLabsProbe() {
        NeoForge.EVENT_BUS.addListener(this::tick);
    }

    private void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        if (stage == 3) return;
        try {
            if (stage == 0 && client.gui.screen() instanceof TitleScreen title) {
                check(client.options.getSoundSourceVolume(SoundSource.MASTER) == 0, "master volume");
                check(client.getResourceManager().getResource(id("textures/gui/sprites/hud/soul_full.png")).isPresent(), "soul HUD sprite");
                if (net.neoforged.fml.ModList.get().isLoaded("guideme")) verifyGuide();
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
                        check(stack.is(BuiltInRegistries.ITEM.getValue(id("assembled_equipment"))), "singleton item");
                        check(stack.isEnchantable(), "equipment enchantable");
                        var component = stack.get(DataComponents.EQUIPPABLE);
                        check(component != null && component.assetId().orElseThrow().identifier().equals(id("soul")), "worn armor model");
                        var state = tools.getMethod("state", ItemStack.class).invoke(null, stack);
                        state.getClass().getField("chamber").setInt(state, 5);
                        @SuppressWarnings("unchecked")
                        var upgrades = (java.util.List<String>) state.getClass().getField("upgrades").get(state);
                        upgrades.addAll(java.util.List.of("health_flat_netherite", "health_flat_netherite", "health_flat_netherite"));
                        tools.getMethod("save", ItemStack.class, state.getClass()).invoke(null, stack, state);
                        player.setItemSlot(EquipmentSlot.HEAD, stack);
                        if (net.neoforged.fml.ModList.get().isLoaded("geore")) verifyGeore(player, tools, gear, motor, soul);
                        if (net.neoforged.fml.ModList.get().isLoaded("bettercombat")) verifyBetterCombat(tools, gear, motor, soul);
                        if (net.neoforged.fml.ModList.get().isLoaded("heads")) verifyHeads(player, tools, gear, motor, soul);
                        if (net.neoforged.fml.ModList.get().isLoaded("bibliomania")) verifyBibliomania(player, tools, gear, motor);
                        if (net.neoforged.fml.ModList.get().isLoaded("sophisticatedbackpacks")) {
                            verifySophisticated(player, tools, gear, motor);
                            sophisticated = true;
                        }
                        verified = true;
                    } catch (Throwable failure) {
                        error = failure;
                    }
                });
            }
            if (error != null) throw new AssertionError(error);
            if (stage == 2 && verified && client.player.getMaxHealth() > 40 && !hudVerified) {
                verifyHealthHud(client);
                return;
            }
            if (stage == 2 && verified && hudVerified && client.player.getItemBySlot(EquipmentSlot.HEAD)
                    .is(BuiltInRegistries.ITEM.getValue(id("assembled_equipment"))) && ++verifiedTicks >= 120) {
                if (sophisticated && !checklistRequested) {
                    var main = client.player.getMainHandItem();
                    var tools = Class.forName("net.gasharaujo.soultech.SoulTools");
                    var state = tools.getMethod("state", ItemStack.class).invoke(null, main);
                    check(state.getClass().getField("charge").getInt(state) > 0, "FE battery to motor uses");
                    System.out.println("SOULTECH_FE_PASSED");
                }
                if (!checklistRequested) {
                    var network = Class.forName("net.gasharaujo.soultech.BalanceNetwork");
                    var toggle = network.getDeclaredMethod("toggle", String.class, boolean.class);
                    toggle.setAccessible(true);
                    toggle.invoke(null, "boss_checklist", true);
                    checklistRequested = true;
                }
                if (client.gui.screen() != null && client.gui.screen().getClass().getName().endsWith("BossChecklistScreen")) {
                    if (!checklistVerified) {
                        checklistVerified = true;
                        verifiedTicks = 120;
                        System.out.println("SOULTECH_BOSS_CHECKLIST_PASSED");
                    } else if (verifiedTicks > 135) {
                        net.minecraft.client.Screenshot.grab(client.gameDirectory, "boss-checklist.png", client.gameRenderer.mainRenderTarget(), 1,
                                message -> System.out.println("SOULTECH_SCREENSHOT " + message.getString()));
                        stage = 3;
                        System.out.println("SOULTECH_CLIENT_WORLD_PASSED");
                        client.stop();
                    }
                }
                if (verifiedTicks > 300) throw new AssertionError("Boss checklist did not open");
            }
        } catch (Throwable failure) {
            stage = 3;
            System.err.println("SOULTECH_CLIENT_FAILED");
            failure.printStackTrace();
            client.stop();
        }
    }

    private void verifyHealthHud(Minecraft client) throws Exception {
        if (client.gui.screen() != null) return;
        var platform = Class.forName("net.gasharaujo.soultech.Platform");
        var getMode = platform.getDeclaredMethod("healthHud");
        var cycle = platform.getDeclaredMethod("cycleHealthHud");
        getMode.setAccessible(true);
        cycle.setAccessible(true);
        if (++hudTicks < 160 || hudTicks % 30 != 10) return;
        String mode = getMode.invoke(null).toString();
        check(mode.equals(java.util.List.of("NUMERIC", "PERCENTAGE", "VANILLA").get(hudModes)), "HUD mode " + mode);
        net.minecraft.client.Screenshot.grab(client.gameDirectory, "health-hud-" + mode.toLowerCase(java.util.Locale.ROOT) + ".png",
                client.gameRenderer.mainRenderTarget(), 1, message -> System.out.println("SOULTECH_HUD_SCREENSHOT " + message.getString()));
        cycle.invoke(null);
        if (++hudModes == 3) {
            hudVerified = true;
            check(getMode.invoke(null).toString().equals("NUMERIC"), "HUD cycle restores numeric");
            System.out.println("SOULTECH_HEALTH_HUD_PASSED");
        }
    }

    @SuppressWarnings("unchecked")
    private static void verifyGeore(net.minecraft.server.level.ServerPlayer player, Class<?> tools,
                                    java.lang.reflect.Method gear, Class<?> motor, Object soul) throws Exception {
        var tool = (ItemStack) tools.getMethod("make", gear.getReturnType(), motor).invoke(null, gear.invoke(null, "diamond_drill"), soul);
        var state = tools.getMethod("state", ItemStack.class).invoke(null, tool);
        state.getClass().getField("chamber").setInt(state, 4);
        var upgrades = (java.util.List<String>) state.getClass().getField("upgrades").get(state);
        upgrades.addAll(java.util.List.of("fortune_diamond", "fortune_diamond", "fortune_diamond", "dropless_protection"));
        tools.getMethod("save", ItemStack.class, state.getClass()).invoke(null, tool, state);
        var level = (net.minecraft.server.level.ServerLevel) player.level();
        var pos = player.blockPosition().offset(3, 0, 0);
        var cluster = BuiltInRegistries.BLOCK.getValue(Identifier.parse("geore:diamond_cluster"));
        var shard = BuiltInRegistries.ITEM.getValue(Identifier.parse("geore:diamond_shard"));
        var previous = player.getMainHandItem();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);
        level.setBlockAndUpdate(pos.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        boolean fortune = false;
        for (int i = 0; i < 12; i++) {
            level.setBlockAndUpdate(pos, cluster.defaultBlockState());
            check(player.gameMode.destroyBlock(pos), "break GeOre cluster with Dropless Protection");
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(2));
            int count = drops.stream().map(net.minecraft.world.entity.item.ItemEntity::getItem)
                    .filter(item -> item.is(shard)).mapToInt(ItemStack::getCount).sum();
            check(count >= 4, "full GeOre cluster harvest: " + count);
            fortune |= count > 4;
            for (var drop : drops) if (drop.getItem().is(shard)) drop.discard();
        }
        check(fortune, "Fortune increases GeOre shards");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, previous);
        System.out.println("SOULTECH_GEORE_FORTUNE_PASSED");
    }

    private static void verifyBetterCombat(Class<?> tools, java.lang.reflect.Method gear, Class<?> motor, Object soul) throws Exception {
        var make = tools.getMethod("make", gear.getReturnType(), motor);
        var lookup = Class.forName("net.bettercombat.logic.WeaponRegistry").getMethod("getAttributes", ItemStack.class);
        for (String id : java.util.List.of("iron_claws", "iron_hammer", "iron_drill", "iron_helmet")) {
            var stack = (ItemStack) make.invoke(null, gear.invoke(null, id), soul);
            check((lookup.invoke(null, stack) != null) == (id.endsWith("claws") || id.endsWith("hammer")), "Better Combat attributes for " + id);
        }
        System.out.println("SOULTECH_BETTER_COMBAT_PASSED");
    }

    @SuppressWarnings("unchecked")
    private static void verifyBibliomania(net.minecraft.server.level.ServerPlayer player, Class<?> tools,
                                         java.lang.reflect.Method gear, Class<?> motor) throws Exception {
        var diamond = java.util.Arrays.stream(motor.getEnumConstants())
                .filter(value -> ((Enum<?>) value).name().equals("DIAMOND")).findFirst().orElseThrow();
        var make = tools.getMethod("make", gear.getReturnType(), motor);
        var stateMethod = tools.getMethod("state", ItemStack.class);
        var claws = (ItemStack) make.invoke(null, gear.invoke(null, "diamond_claws"), diamond);
        var state = stateMethod.invoke(null, claws);
        state.getClass().getField("charge").setInt(state, 4);
        ((java.util.List<String>) state.getClass().getField("upgrades").get(state)).addAll(java.util.List.of(
                "speed_diamond", "fortune_iron", "multiply_iron", "beheading_soul", "damage_type_igneous"));
        tools.getMethod("save", ItemStack.class, state.getClass()).invoke(null, claws, state);
        var actions = Class.forName("com.mowmaster.bibliomania.Blocks.MobBook.MobBookActions");
        var weapon = actions.getMethod("isKillWeapon", ItemStack.class);
        check((boolean) weapon.invoke(null, claws), "powered claws accepted by Bibliomania");
        var hammer = (ItemStack) make.invoke(null, gear.invoke(null, "diamond_hammer"), diamond);
        var hammerState = stateMethod.invoke(null, hammer);
        check(!(boolean) weapon.invoke(null, hammer), "empty hammer rejected by Bibliomania");
        hammerState.getClass().getField("charge").setInt(hammerState, 2);
        tools.getMethod("save", ItemStack.class, hammerState.getClass()).invoke(null, hammer, hammerState);
        check((boolean) weapon.invoke(null, hammer), "powered hammer accepted by Bibliomania");

        var level = (net.minecraft.server.level.ServerLevel) player.level();
        var pos = player.blockPosition().offset(4, 0, 0);
        var block = BuiltInRegistries.BLOCK.getValue(Identifier.parse("bibliomania:essence_book"));
        check(level.setBlockAndUpdate(pos, block.defaultBlockState()), "place the real Essence Book");
        var book = level.getBlockEntity(pos);
        check(book != null, "book block entity exists");
        var contentsClass = Class.forName("com.mowmaster.bibliomania.Blocks.EssenceBook.EssenceContents");
        var cow = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:cow"));
        var contents = contentsClass.getConstructor(java.util.Optional.class, net.minecraft.core.component.DataComponentMap.class,
                float.class, int.class, long.class, int.class, int.class, int.class)
                .newInstance(java.util.Optional.of(cow), net.minecraft.core.component.DataComponentMap.EMPTY, 1f, 30,
                        level.getGameTime() + 1000, 0, 0, 0);
        book.getClass().getMethod("setContents", contentsClass).invoke(book, contents);
        var lastKill = book.getClass().getDeclaredField("lastKill");
        lastKill.setAccessible(true);
        lastKill.setLong(book, level.getGameTime() - 2);
        var previous = player.getMainHandItem();
        boolean crouched = player.isShiftKeyDown();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, claws);
        player.setShiftKeyDown(true);
        try {
            var bookBlock = Class.forName("com.mowmaster.bibliomania.Blocks.EssenceBook.EssenceBookBlock");
            bookBlock.getMethod("killAction", net.minecraft.server.level.ServerLevel.class, net.minecraft.core.BlockPos.class,
                    net.minecraft.world.entity.player.Player.class).invoke(null, level, pos, player);
            var after = book.getClass().getMethod("getContents").invoke(book);
            check((int) contentsClass.getMethod("stored").invoke(after) == 28, "bulk book action stops at the two available uses");
            check(state.getClass().getField("charge").getInt(stateMethod.invoke(null, claws)) == 0, "book spends one use per creature");
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(3));
            int beef = drops.stream().map(net.minecraft.world.entity.item.ItemEntity::getItem)
                    .filter(item -> item.is(net.minecraft.world.item.Items.BEEF) || item.is(net.minecraft.world.item.Items.COOKED_BEEF))
                    .mapToInt(ItemStack::getCount).sum();
            check(beef >= 2 && beef % 2 == 0, "book drops include the multiplication upgrade");
            if (net.neoforged.fml.ModList.get().isLoaded("heads")) {
                check(drops.stream().anyMatch(drop -> BuiltInRegistries.ITEM.getKey(drop.getItem().getItem()).toString().equals("heads:cow_head")),
                        "book loot includes beheading upgrade");
            }
            System.out.println("SOULTECH_BIBLIOMANIA_1_1_0_PASSED");
        } finally {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, previous);
            player.setShiftKeyDown(crouched);
            level.removeBlock(pos, false);
        }
    }

    @SuppressWarnings("unchecked")
    private static void verifyHeads(net.minecraft.server.level.ServerPlayer player, Class<?> tools,
                                    java.lang.reflect.Method gear, Class<?> motor, Object soul) throws Exception {
        var make = tools.getMethod("make", gear.getReturnType(), motor);
        var claw = (ItemStack) make.invoke(null, gear.invoke(null, "diamond_claws"), soul);
        var state = tools.getMethod("state", ItemStack.class).invoke(null, claw);
        ((java.util.List<String>) state.getClass().getField("upgrades").get(state)).add("beheading_soul");
        tools.getMethod("save", ItemStack.class, state.getClass()).invoke(null, claw, state);
        var level = (net.minecraft.server.level.ServerLevel) player.level();
        var entity = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:sheep"))
                .create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (!(entity instanceof net.minecraft.world.entity.animal.sheep.Sheep sheep)) throw new AssertionError("create sheep fixture");
        sheep.setColor(net.minecraft.world.item.DyeColor.RED);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, claw);
        var drops = new java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity>();
        tools.getMethod("addMobLoot", net.minecraft.world.entity.LivingEntity.class, net.minecraft.world.entity.player.Player.class, java.util.Collection.class)
                .invoke(null, sheep, player, drops);
        check(drops.stream().anyMatch(drop -> BuiltInRegistries.ITEM.getKey(drop.getItem().getItem()).toString().equals("heads:red_sheep_head")), "Beheading uses the Heads variant");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        System.out.println("SOULTECH_HEADS_PASSED");
    }

    @SuppressWarnings("unchecked")
    private static void verifySophisticated(net.minecraft.server.level.ServerPlayer player, Class<?> tools,
                                            java.lang.reflect.Method gear, Class<?> motor) throws Exception {
        var backpack = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("sophisticatedbackpacks:diamond_backpack")));
        var wrapperClass = Class.forName("net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper");
        var wrapper = wrapperClass.getMethod("fromStack", ItemStack.class).invoke(null, backpack);
        var contents = wrapperClass.getDeclaredMethod("getBackpackContents");
        contents.setAccessible(true);
        contents.invoke(wrapper);
        wrapperClass.getMethod("setSlotNumbers", int.class, int.class).invoke(wrapper, 54, 4);
        var upgrades = wrapper.getClass().getMethod("getUpgradeHandler").invoke(wrapper);
        var set = upgrades.getClass().getMethod("setStackInSlot", int.class, ItemStack.class);
        set.invoke(upgrades, 0, new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("sophisticatedbackpacks:tank_upgrade"))));
        set.invoke(upgrades, 1, new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("sophisticatedbackpacks:battery_upgrade"))));
        var fluid = (net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource>)
                ((java.util.Optional<?>) wrapper.getClass().getMethod("getFluidHandler").invoke(wrapper)).orElseThrow();
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            var fluidApi = Class.forName("net.p3pp3rf1y.sophisticatedcore.api.IStorageFluidHandler");
            int filled = (int) fluidApi.getMethod("insert", net.neoforged.neoforge.transfer.fluid.FluidResource.class, int.class,
                            net.neoforged.neoforge.transfer.transaction.TransactionContext.class, boolean.class)
                    .invoke(fluid, net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.LAVA), 2000, tx, true);
            check(filled == 2000, "fill Sophisticated tank: " + filled);
            tx.commit();
        }
        var energy = (net.neoforged.neoforge.transfer.energy.EnergyHandler)
                ((java.util.Optional<?>) wrapper.getClass().getMethod("getEnergyHandler").invoke(wrapper)).orElseThrow();
        int charged = 0;
        for (int i = 0; i < 64 && charged < 6400; i++) {
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                charged += energy.insert(6400 - charged, tx);
                tx.commit();
            }
        }
        check(charged >= 100, "fill Sophisticated battery: " + charged);
        player.getInventory().setItem(8, backpack);
        var fuel = Class.forName("net.gasharaujo.soultech.SophisticatedFuel").getDeclaredMethod("consume", net.minecraft.world.entity.player.Player.class);
        fuel.setAccessible(true);
        check((Boolean) fuel.invoke(null, player), "Sophisticated tank used as lava fuel");
        long remaining = 0;
        for (int slot = 0; slot < fluid.size(); slot++) remaining += fluid.getAmountAsLong(slot);
        check(remaining == 1000, "exactly one bucket drained");
        System.out.println("SOULTECH_SOPHISTICATED_TANK_PASSED");
        var iron = java.util.Arrays.stream(motor.getEnumConstants()).filter(value -> ((Enum<?>) value).name().equals("IRON")).findFirst().orElseThrow();
        var tool = (ItemStack) tools.getMethod("make", gear.getReturnType(), motor).invoke(null, gear.invoke(null, "iron_drill"), iron);
        var state = tools.getMethod("state", ItemStack.class).invoke(null, tool);
        ((java.util.List<String>) state.getClass().getField("upgrades").get(state)).add("energy_iron");
        tools.getMethod("save", ItemStack.class, state.getClass()).invoke(null, tool, state);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);
    }

    private static void verifyGuide() throws ReflectiveOperationException {
        var registry = Class.forName("guideme.internal.GuideRegistry");
        var guide = registry.getMethod("getById", Identifier.class).invoke(null, id("guide"));
        check(guide != null, "GuideME registration");
        var pages = Class.forName("guideme.PageCollection");
        for (String path : java.util.List.of("index", "bancadas", "carcacas", "motores",
                "camaras", "upgrades", "almas", "componentes")) {
            check(pages.getMethod("getPage", Identifier.class).invoke(guide, id(path + ".md")) != null,
                    "GuideME page " + path);
        }
        System.out.println("SOULTECH_GUIDEME_PASSED");
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath("soultech", path); }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
