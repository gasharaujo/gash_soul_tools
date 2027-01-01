package net.gasharaujo.soultech;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

final class SelfTest {
    static void run(MinecraftServer server) {
        try {
            check(Catalog.gear().stream().map(gear -> SoulTools.make(gear, Catalog.Motor.STONE).getItem())
                    .distinct().count() == 1, "one assembled equipment registration");
            check(SoulTools.FRAMES.size() == 37, "registered frames");
            check(AssemblyRecipe.recipes().size() == 37 * 7, "recipe browser combinations");
            ItemStack hammer = SoulTools.make(Catalog.gear("iron_hammer"), Catalog.Motor.IRON);
            ItemStack helmet = SoulTools.make(Catalog.gear("soul_helmet"), Catalog.Motor.SOUL);
            check(hammer.isEnchantable() && helmet.isEnchantable(), "assembled equipment is enchantable");
            check(Equipment.enchantmentReference(hammer).is(Items.IRON_SWORD), "hammer enchantment family");
            check(Equipment.enchantmentReference(helmet).is(Items.NETHERITE_HELMET), "armor enchantment family");
            TestPlayer.verifyMigration();

            for (String recipe : List.of("rope", "iron_drill_frame", "iron_claws_frame", "iron_motor", "golden_motor",
                    "stone_chamber", "energy_iron", "memory_accessor", "diamond_soul_workbench", "soul_extractor", "multiply_iron",
                    "damage_type_gravitational", "breathing_iron", "speed_diamond", "luck_netherite", "lava_immunity_tanks", "boon_of_stone_iron", "dropless_protection")) {
                check(TestPlayer.recipeExists(server, recipe), "loaded recipe " + recipe);
            }
            var level = server.overworld();
            TestPlayer.verifyHammer(level, hammer);
            ServerPlayer player = TestPlayer.get(level);
            BlockPos pos = new BlockPos(0, level.getSeaLevel() + 10, 0);
            level.setBlockAndUpdate(pos, Platform.block("netherite_soul_workbench").defaultBlockState());
            check(SoulTools.balance(player) == 4, "initial soul");
            SoulTools.setBalance(player, 0);
            ItemStack unpaid = use(player, pos, "soul_drill_frame", "soul_motor");
            check(SoulTools.gear(unpaid) != null && SoulTools.balance(player) == 0 && SoulTools.state(unpaid).invested() == 0,
                    "assembling existing Soul parts never charges a second time");
            SoulTools.setBalance(player, 4);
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
            check(SoulTools.balance(player) == 4, "installing an existing upgrade never charges");
            check(SoulTools.miningSpeed(drill, Blocks.STONE.defaultBlockState()) >= 1000000, "soul drilling speed");
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            SoulTools.blockUse(player, level, pos, InteractionHand.MAIN_HAND);
            check(SoulTools.balance(player) == 4 && SoulTools.state(drill).upgrades.isEmpty(), "upgrade removed without moving balance");
            verifyModifications(player, pos, drill);
            verifyLavaFuel(player, level);
            verifyBulkCoal(player, level);
            verifyBookWeapons(player);
            verifyWornRecharge(player, TestPlayer.helper(level));
            verifyVisualMotion();
            check(WorkstationInfo.lines(Platform.block("diamond_soul_workbench")).size() == 3
                    && WorkstationInfo.lines(Platform.block("soul_extractor")).size() == 2, "workstation tooltips");
            ItemStack armor = use(player, pos, "soul_helmet_frame", "soul_motor");
            check(SoulTools.balance(player) == 4, "existing armor parts cost nothing to assemble");
            player.setItemSlot(EquipmentSlot.HEAD, armor);
            check(SoulTools.absorb(player, 8) == 7, "Soul armor reduces incoming damage by one eighth");
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            level.setBlockAndUpdate(pos, Platform.block("soul_extractor").defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, armor);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            SoulTools.blockUse(player, level, pos, InteractionHand.MAIN_HAND);
            check(!armor.isEmpty() && SoulTools.balance(player) == 4, "extractor cannot refund an assembly with no payment");
            verifySoulReservations(player, pos);
            verifyLegacyCredit(player, pos);
            verifyUpgradeRework(player, level, pos);
            verifyLargeSoulChamber();
            verifyAddonTiers(player, level, pos);
            verifyDatapack(server, player);
            verifyCombatUpgrades(player, level, pos);
            verifyDrillAndLoot(player, level, pos);
            verifyVersion120(player, level, pos);
            verifyOptionalArmorIntegrations(player);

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
            ItemStack fullDrill = SoulTools.make(Catalog.gear("soul_drill"), Catalog.Motor.SOUL);
            full.gear = Catalog.gear("soul_drill");
            SoulTools.save(fullDrill, full);
            var drops = UpgradeLoot.block(level, pos, Blocks.DIAMOND_ORE.defaultBlockState(), null, player,
                    fullDrill, new ArrayList<>());
            check(drops.size() == 1 && drops.get(0).is(Items.DIAMOND), "Multiply rolls ore even after an empty first roll");
            verifyBossRewards(level, player);
            verifyRepeatLoot(level, player, pos.above(16));
            verifyReleaseChanges(player, level, pos);
            verifyTransmog(player, level, pos.above(8));
            System.out.println("SOULTECH_SELFTEST_PASSED");
        } catch (Throwable failure) {
            System.err.println("SOULTECH_SELFTEST_FAILED");
            failure.printStackTrace();
        } finally {
            server.halt(false);
        }
    }

    private static void verifyRepeatLoot(ServerLevel level, ServerPlayer player, BlockPos pos) {
        var weapon = SoulTools.make(Catalog.gear("diamond_hammer"), Catalog.Motor.SOUL);
        var state = SoulTools.state(weapon);
        state.chamber = 4;
        state.upgrades.addAll(List.of("multiply_iron", "beheading_soul"));
        SoulTools.save(weapon, state);
        var previous = player.getMainHandItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        try {
            var golem = TestPlayer.target(level, "iron_golem", pos.getX(), pos.getY(), pos.getZ());
            golem.die(level.damageSources().playerAttack(player));
            int iron = collect(level, pos, Items.IRON_INGOT);
            check(iron >= 6 && iron <= 10, "Multiply rolls the captured mob table twice: " + iron);
            var skeleton = TestPlayer.target(level, "skeleton", pos.getX(), pos.getY(), pos.getZ());
            skeleton.die(level.damageSources().playerAttack(player));
            check(collect(level, pos, Items.SKELETON_SKULL) == 2, "Soul Beheading rolls on each pass");
            var wither = TestPlayer.target(level, "wither", pos.getX(), pos.getY(), pos.getZ());
            wither.die(level.damageSources().playerAttack(player));
            check(collect(level, pos, Items.NETHER_STAR) == 2, "Multiply includes the Wither's custom star");
            System.out.println("SOULTECH_REPEAT_LOOT_PASSED");
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
        }
    }

    private static int collect(ServerLevel level, BlockPos pos, net.minecraft.world.item.Item item) {
        int count = 0;
        for (var entity : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(4))) {
            if (!entity.getItem().is(item)) continue;
            count += entity.getItem().getCount();
            entity.discard();
        }
        return count;
    }

    private static void verifyTransmog(ServerPlayer player, ServerLevel level, BlockPos pos) {
        var ingredients = new ArrayList<ItemStack>();
        for (String color : List.of("red", "blue", "white", "lime", "black", "yellow", "orange", "purple"))
            ingredients.add(new ItemStack(Platform.vanillaItem(color + "_dye")));
        ingredients.add(4, new ItemStack(Items.SMOOTH_STONE_SLAB));
        check(TestPlayer.craftGrid(level, Transmog.ID, ingredients).is(Platform.item(Transmog.ID)), "table accepts mixed dyes");
        ingredients.set(0, new ItemStack(Items.STICK));
        check(TestPlayer.craftGrid(level, Transmog.ID, ingredients).isEmpty(), "table rejects non-dyes");

        var wing = SoulTools.make(Catalog.gear("diamond_chestplate"), Catalog.Motor.SOUL);
        var flight = SoulTools.state(wing);
        flight.upgrades.add("flight_soul");
        SoulTools.save(wing, flight);
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        player.setItemSlot(EquipmentSlot.CHEST, wing);
        UpgradeEffects.tick(player);
        check(player.getAbilities().mayfly, "Soul Flight defaults to free flight");
        UpgradeEffects.setToggle(player, "flight_mode", false);
        SoulTools.tick(player);
        check(!player.getAbilities().mayfly && UpgradePlatform.canGlide(player.getItemBySlot(EquipmentSlot.CHEST), player), "Soul Flight switches to elytra");
        UpgradeEffects.setToggle(player, "flight_mode", true);
        SoulTools.tick(player);
        check(player.getAbilities().mayfly && !UpgradePlatform.canGlide(player.getItemBySlot(EquipmentSlot.CHEST), player), "Soul Flight restores free flight");
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        UpgradeEffects.tick(player);

        var gear = SoulTools.make(Catalog.gear("diamond_hammer"), Catalog.Motor.DIAMOND);
        var state = SoulTools.state(gear);
        state.chamber = 4;
        state.charge = 300;
        double damage = SoulTools.damage(state);
        double speed = SoulTools.weaponSpeed(state, null);
        state.upgrades.addAll(List.of("damage_iron", "speed_iron"));
        check(SoulTools.damage(state) == damage + 2 && SoulTools.weaponSpeed(state, null) == speed * 2, "weapon item attributes include upgrades");
        for (int i = 0; i < 3; i++) Transmog.adjust(state, i, -1);
        SoulTools.save(gear, state);
        var saved = SoulTools.state(gear);
        check(saved.visualFrame().tier() == 3 && saved.visualMotor() == Catalog.Motor.GOLD && saved.visualChamber() == 3
                && saved.gear.tier() == 4 && saved.motor == Catalog.Motor.DIAMOND && saved.chamber == 4
                && saved.charge == 300 && saved.upgrades.equals(state.upgrades), "transmog changes only appearance");
        for (int i = 0; i < 3; i++) {
            Transmog.adjust(saved, i, 1);
            Transmog.adjust(saved, i, 1);
        }
        check(saved.frameSkin == 0 && saved.motorSkin == 0 && saved.chamberSkin == 0, "original tiers cap appearance");
        var previous = player.getMainHandItem();
        level.setBlockAndUpdate(pos, Platform.block(Transmog.ID).defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, gear);
        check(Transmog.interact(player, pos, InteractionHand.MAIN_HAND, true) && player.getMainHandItem().isEmpty()
                && Transmog.display(level, pos) != null && SoulTools.assembled(Transmog.display(level, pos).getSlot(0).get()), "table stores equipment");
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        check(Transmog.display(level, pos) == null, "table releases display on removal");
        player.setItemInHand(InteractionHand.MAIN_HAND, previous);
    }

    private static void verifyReleaseChanges(ServerPlayer player, ServerLevel level, BlockPos pos) {
        var tool = SoulTools.make(Catalog.gear("iron_drill"), Catalog.Motor.IRON);
        var state = SoulTools.state(tool);
        state.chamber = 4;
        state.charge = 100;
        check(!SoulTools.canInstallUpgrade(player, state, stack("fortune_diamond")), "frame blocks higher upgrade tiers");
        check(SoulTools.canInstallUpgrade(player, state, stack("fortune_iron")), "equal frame upgrade tier");
        check(!Catalog.UPGRADES.contains("fortune_lapis") && Platform.item("fortune_lapis") == Platform.item("fortune_iron"), "deprecated upgrade migrates to replacement");
        level.setBlockAndUpdate(pos, Platform.block("wooden_soul_workbench").defaultBlockState());
        var frame = stack("iron_drill_frame");
        click(player, pos, frame, stack("wooden_crank"));
        check(!frame.isEmpty(), "wood workbench rejects iron part");
        var drill = SoulTools.make(Catalog.gear("soul_drill"), Catalog.Motor.SOUL);
        var drillState = SoulTools.state(drill);
        drillState.upgrades.add("fortune_soul");
        SoulTools.save(drill, drillState);
        check(UpgradeLoot.fortuneLevel(SoulTools.state(drill)) == 255, "infinite motor gives Soul Fortune 255");
        boolean extraDiamonds = false;
        for (int i = 0; i < 8 && !extraDiamonds; i++) {
            var ore = UpgradeLoot.block(level, pos, Blocks.DIAMOND_ORE.defaultBlockState(), null, player, drill,
                    new ArrayList<>(List.of(new ItemStack(Items.DIAMOND))));
            extraDiamonds = ore.stream().mapToInt(ItemStack::getCount).sum() > 1;
        }
        check(extraDiamonds, "Soul Fortune increases diamond ore drops");
        state.upgrades.add("multiply_soul");
        check(UpgradeLoot.fortuneLevel(state) == 255, "Soul Multiply sets maximum Fortune");
        SoulTools.save(tool, state);
        boolean multipliedOre = false;
        for (int i = 0; i < 8; i++) {
            var ore = UpgradeLoot.block(level, pos, Blocks.DIAMOND_ORE.defaultBlockState(), null, player, tool,
                    new ArrayList<>(List.of(new ItemStack(Items.DIAMOND))));
            multipliedOre |= ore.stream().mapToInt(ItemStack::getCount).sum() > 1;
        }
        check(multipliedOre, "Soul Multiply affects real Fortune loot tables");
        var weapon = SoulTools.make(Catalog.gear("diamond_claws"), Catalog.Motor.DIAMOND);
        var weaponState = SoulTools.state(weapon);
        var infinite = SoulTools.make(Catalog.gear("soul_claws"), Catalog.Motor.SOUL);
        var infiniteState = SoulTools.state(infinite);
        check(UpgradeLoot.fortuneLevel(infiniteState) == 0, "Soul motor alone grants no Fortune");
        infiniteState.upgrades.add("fortune_soul");
        SoulTools.save(infinite, infiniteState);
        player.setItemInHand(InteractionHand.MAIN_HAND, infinite);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        UpgradeLoot.resetLooting(player);
        check(UpgradeLoot.looting(player) == 255, "infinite motor gives Soul Looting 255");
        UpgradeLoot.resetLooting(player);
        weaponState.charge = 100;
        weaponState.upgrades.add("multiply_soul");
        SoulTools.save(weapon, weaponState);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        check(UpgradeLoot.looting(player) == 255, "Soul Multiply sets maximum Looting");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        state.upgrades.clear();
        state.upgrades.addAll(List.of("evasion_iron", "evasion_soul"));
        check(Math.abs(state.amount("evasion", .06) - .66) < .00001, "Soul and regular evasion stack");
        System.out.println("SOULTECH_1_0_1_PASSED");
    }

    private static void verifyBookWeapons(ServerPlayer player) {
        ItemStack weapon = SoulTools.make(Catalog.gear("diamond_claws"), Catalog.Motor.DIAMOND);
        var state = SoulTools.state(weapon);
        check(!SoulTools.bookWeapon(weapon), "empty weapon cannot operate essence book");
        state.charge = 4;
        state.upgrades.add("speed_diamond");
        SoulTools.save(weapon, state);
        var previous = player.getMainHandItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        check(SoulTools.bookWeapon(weapon) && SoulTools.bookCooldown(player, 10) == 2, "powered weapon and speed upgrade in essence book");
        SoulTools.weaponHit(player);
        SoulTools.weaponHit(player);
        check(!SoulTools.bookWeapon(weapon), "book stops when weapon runs out of uses");
        player.setItemInHand(InteractionHand.MAIN_HAND, previous);
        check(!SoulTools.bookWeapon(SoulTools.make(Catalog.gear("diamond_drill"), Catalog.Motor.SOUL)), "drills are not book weapons");
        System.out.println("SOULTECH_1_1_0_PASSED");
    }

    private static void verifyBulkCoal(ServerPlayer player, ServerLevel level) {
        String previous = AddonRegistry.snapshot();
        var main = player.getMainHandItem();
        var off = player.getOffhandItem();
        var stored = player.getInventory().getItem(35);
        boolean creative = player.getAbilities().instabuild;
        boolean crouched = player.isShiftKeyDown();
        try {
            AddonRegistry.receive("{\"test:bulk_motor\":{\"kind\":\"motor_tier\",\"base\":\"iron_motor\",\"capacity\":1024,\"recharge\":128}}");
            var drill = SoulTools.make(Catalog.gear("iron_drill"), Catalog.Motor.IRON);
            var state = SoulTools.state(drill);
            state.motorVariant = "test:bulk_motor";
            SoulTools.save(drill, state);
            player.setItemInHand(InteractionHand.MAIN_HAND, drill);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.COAL, 2));
            player.getInventory().setItem(35, new ItemStack(Items.CHARCOAL, 2));
            player.getAbilities().instabuild = false;
            player.setShiftKeyDown(true);
            SoulTools.recharge(player, level, InteractionHand.MAIN_HAND);
            check(SoulTools.state(drill).pending == 1024 && player.getOffhandItem().isEmpty()
                    && player.getInventory().getItem(35).isEmpty(), "bulk coal consumes all available fuel and queues uses");
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, main);
            player.setItemInHand(InteractionHand.OFF_HAND, off);
            player.getInventory().setItem(35, stored);
            player.getAbilities().instabuild = creative;
            player.setShiftKeyDown(crouched);
            AddonRegistry.receive(previous);
        }
    }

    private static void verifyLavaFuel(ServerPlayer player, ServerLevel level) {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        var inventory = player.getInventory();
        ItemStack stored = inventory.getItem(35);
        boolean creative = player.getAbilities().instabuild;
        boolean crouched = player.isShiftKeyDown();
        try {
            player.setShiftKeyDown(true);
            player.getAbilities().instabuild = false;
            for (var motor : List.of(Catalog.Motor.DIAMOND, Catalog.Motor.NETHERITE)) {
                ItemStack drill = SoulTools.make(Catalog.gear("diamond_drill"), motor);
                player.setItemInHand(InteractionHand.MAIN_HAND, drill);
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.LAVA_BUCKET));
                inventory.setItem(35, new ItemStack(Items.LAVA_BUCKET));
                SoulTools.recharge(player, level, InteractionHand.MAIN_HAND);
                check(SoulTools.state(drill).pending == 2048 && player.getOffhandItem().is(Items.BUCKET)
                        && inventory.getItem(35).is(Items.BUCKET), "bulk lava from both hands and inventory " + motor);
                inventory.setItem(35, new ItemStack(Items.WATER_BUCKET));
                SoulTools.recharge(player, level, InteractionHand.MAIN_HAND);
                check(SoulTools.state(drill).pending == 2048 && inventory.getItem(35).is(Items.WATER_BUCKET), "water cannot fuel " + motor);

                inventory.setItem(35, new ItemStack(Items.LAVA_BUCKET));
                player.getAbilities().instabuild = true;
                SoulTools.recharge(player, level, InteractionHand.MAIN_HAND);
                check(SoulTools.state(drill).pending == motor.capacity * 2 && inventory.getItem(35).is(Items.LAVA_BUCKET), "creative fills motor and keeps lava " + motor);
                player.getAbilities().instabuild = false;
                GearState full = SoulTools.state(drill);
                full.charge = motor.capacity * 2;
                full.pending = 0;
                SoulTools.save(drill, full);
                SoulTools.recharge(player, level, InteractionHand.MAIN_HAND);
                check(SoulTools.state(drill).charge == motor.capacity * 2 && inventory.getItem(35).is(Items.LAVA_BUCKET), "full motor keeps lava " + motor);
            }
            ItemStack drill = SoulTools.make(Catalog.gear("diamond_drill"), Catalog.Motor.DIAMOND);
            player.setItemInHand(InteractionHand.OFF_HAND, drill);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
            SoulTools.recharge(player, level, InteractionHand.OFF_HAND);
            check(SoulTools.state(drill).pending == 2048 && player.getMainHandItem().is(Items.BUCKET)
                    && inventory.getItem(35).is(Items.BUCKET), "bulk lava motor in offhand");
        } finally {
            player.getAbilities().instabuild = creative;
            player.setShiftKeyDown(crouched);
            player.setItemInHand(InteractionHand.MAIN_HAND, main);
            player.setItemInHand(InteractionHand.OFF_HAND, off);
            inventory.setItem(35, stored);
        }
    }

    private static void verifyBossRewards(ServerLevel level, ServerPlayer player) {
        int initial = SoulTools.balance(player);
        TestPlayer.defeat(level, player, "zombie");
        check(SoulTools.balance(player) == initial, "normal mobs give no souls");
        TestPlayer.defeat(level, player, "wither");
        check(SoulTools.balance(player) == initial + 4, "first Wither gives one soul");
        TestPlayer.defeat(level, player, "wither");
        check(SoulTools.balance(player) == initial + 4, "another Wither gives no extra soul");
        TestPlayer.defeat(level, player, "ender_dragon");
        check(SoulTools.balance(player) == initial + 8, "first dragon gives its own soul");

        String fixture = "test_mod:boss";
        Component name = Component.literal("Test boss");
        BossRewards.award(player, fixture, name);
        check(SoulTools.balance(player) == initial + 9, "a mod boss gives one quarter");
        BossRewards.award(player, fixture, name);
        check(SoulTools.balance(player) == initial + 9, "a mod boss only pays once");

        ServerPlayer other = TestPlayer.helper(level);
        int otherInitial = SoulTools.balance(other);
        TestPlayer.defeat(level, other, "wither");
        check(SoulTools.balance(other) == otherInitial + 4, "each player gets a first defeat");
        TestPlayer.copyAccount(player, other);
        TestPlayer.defeat(level, other, "wither");
        BossRewards.award(other, fixture, name);
        check(SoulTools.balance(other) == initial + 9, "respawn keeps the balance and both kinds of boss records");

        for (String id : List.of("warden", "elder_guardian")) {
            int before = SoulTools.balance(other);
            TestPlayer.defeat(level, other, id);
            check(SoulTools.balance(other) == before + Catalog.SOUL, id + " grants a soul");
            TestPlayer.defeat(level, other, id);
            check(SoulTools.balance(other) == before + Catalog.SOUL, id + " only pays once");
        }

        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            if (!BuiltInRegistries.ENTITY_TYPE.getKey(type).toString().equals("cataclysm:ignis")) continue;
            TestPlayer.reportDefeat(level, player, type);
            check(SoulTools.balance(player) == initial + 10, "tagged Cataclysm boss gives one quarter");
            TestPlayer.reportDefeat(level, player, type);
            check(SoulTools.balance(player) == initial + 10, "different entities of one mod boss type only pay once");
            System.out.println("SOULTECH_CATACLYSM_BOSS_PASSED");
        }
    }

    private static void verifySoulReservations(ServerPlayer player, BlockPos pos) {
        var level = player.level();
        var bench = Platform.block("netherite_soul_workbench").defaultBlockState();
        var extractor = Platform.block("soul_extractor").defaultBlockState();
        level.setBlockAndUpdate(pos, bench);

        convert(player, pos, "netherite_boots_frame", 16, false);
        check(SoulTools.balance(player) == 3, "armor frame conversion spends one quarter");
        ItemStack frame = takeReservedPart(player, "soul_boots_frame", 1);
        convert(player, pos, "netherite_motor", 16, false);
        check(SoulTools.balance(player) == 2, "Soul motor conversion spends one quarter");
        ItemStack motor = takeReservedPart(player, "soul_motor", 1);
        check(SoulTools.reservedStars(frame) == 16 && SoulTools.reservedStars(motor) == 16, "loose parts record stars");
        ItemStack drill = SoulTools.make(Catalog.gear("iron_drill"), Catalog.Motor.STONE);
        var drillState = SoulTools.state(drill);
        drillState.chamber = 1;
        drillState.upgrades.add("speed_soul");
        SoulTools.save(drill, drillState);
        level.setBlockAndUpdate(pos, Platform.block("diamond_soul_workbench").defaultBlockState());
        click(player, pos, drill, motor);
        check(motor.isEmpty() && SoulTools.state(drill).motor == Catalog.Motor.SOUL
                && SoulTools.state(drill).motorCredit == 1 && SoulTools.state(drill).has("speed")
                && SoulTools.balance(player) == 2, "quarter-soul motor installs on a drill with a Soul upgrade");
        click(player, pos, drill, stack("stone_crank"));
        motor = takeReservedPart(player, "soul_motor", 1);
        check(SoulTools.reservedStars(motor) == 16 && SoulTools.balance(player) == 2,
                "quarter-soul motor swap preserves its payment");
        click(player, pos, drill, ItemStack.EMPTY);
        click(player, pos, drill, ItemStack.EMPTY);

        ItemStack weaponFrame = stack("iron_claws_frame");
        click(player, pos, weaponFrame, motor);
        check(weaponFrame.isEmpty() && motor.isEmpty(), "quarter-soul motor assembles a weapon");
        ItemStack weapon = takeFromInventory(player, item -> Catalog.gear("iron_claws").equals(SoulTools.gear(item)));
        check(SoulTools.state(weapon).motorCredit == 1 && SoulTools.state(weapon).motor == Catalog.Motor.SOUL,
                "weapon assembly preserves quarter-soul motor credit");
        click(player, pos, weapon, stack("iron_drill_frame"));
        check(Catalog.gear("iron_drill").equals(SoulTools.gear(weapon)) && SoulTools.state(weapon).motorCredit == 1,
                "frame swap preserves a quarter-soul motor on a tool");
        click(player, pos, weapon, stack("stone_crank"));
        motor = takeReservedPart(player, "soul_motor", 1);
        level.setBlockAndUpdate(pos, bench);
        click(player, pos, frame, motor);
        check(frame.isEmpty() && motor.isEmpty() && SoulTools.balance(player) == 2,
                "armor assembly credits both prepaid parts");
        ItemStack boots = takeFromInventory(player, item -> Catalog.gear("soul_boots").equals(SoulTools.gear(item)));
        GearState state = SoulTools.state(boots.copy());
        check(state.owner.equals(player.getStringUUID()) && state.convertedFrame && state.convertedMotorCost == 1,
                "assembled armor retains both conversions in item data");

        level.setBlockAndUpdate(pos, extractor);
        int stars = starCount(player);
        click(player, pos, boots, ItemStack.EMPTY);
        check(boots.isEmpty() && SoulTools.balance(player) == 4 && starCount(player) == stars + 32,
                "extracting assembled armor recovers both souls and both star payments");
        ItemStack baseFrame = takeFromInventory(player, item -> item.is(Platform.item("netherite_boots_frame")));
        takeFromInventory(player, item -> item.is(Platform.item("netherite_motor")));
        click(player, pos, baseFrame, ItemStack.EMPTY);
        check(!baseFrame.isEmpty() && starCount(player) == stars + 32 && SoulTools.balance(player) == 4,
                "recovered netherite frame cannot refund a second time");

        level.setBlockAndUpdate(pos, bench);
        convert(player, pos, "netherite_drill_frame", 16, false);
        check(SoulTools.balance(player) == 0, "drill frame conversion spends one soul");
        ItemStack drillFrame = takeReservedPart(player, "soul_drill_frame", 4);
        ItemStack deniedSource = stack("netherite_motor");
        ItemStack deniedStars = new ItemStack(Items.NETHER_STAR, 16);
        click(player, pos, deniedStars, deniedSource);
        check(deniedSource.getCount() == 1 && deniedStars.getCount() == 16 && SoulTools.balance(player) == 0,
                "failed conversion keeps the materials and balance");

        level.setBlockAndUpdate(pos, extractor);
        click(player, pos, drillFrame, ItemStack.EMPTY);
        check(drillFrame.isEmpty() && SoulTools.balance(player) == 4 && starCount(player) == stars + 48,
                "extracting a loose frame recovers the soul and stars");
        ItemStack unbound = SoulTools.make(Catalog.gear("soul_drill"), Catalog.Motor.SOUL);
        click(player, pos, unbound, ItemStack.EMPTY);
        check(!unbound.isEmpty() && SoulTools.balance(player) == 4 && starCount(player) == stars + 48,
                "extractor cannot refund an unpaid preview");

        level.setBlockAndUpdate(pos, bench);
        convert(player, pos, "netherite_motor", 16, true);
        check(SoulTools.balance(player) == 3, "reversed hand order also charges one quarter for a Soul motor");
        ItemStack replacement = takeReservedPart(player, "soul_motor", 1);
        ItemStack legacyMotor = replacement.copy();
        var legacyData = Platform.data(legacyMotor);
        legacyData.putInt("reserved_soul_quarters", 4);
        Platform.writeData(legacyMotor, legacyData);
        level.setBlockAndUpdate(pos, Platform.block("diamond_soul_workbench").defaultBlockState());
        click(player, pos, drill, replacement);
        check(replacement.isEmpty() && SoulTools.state(drill).convertedMotorCost == 1 && SoulTools.balance(player) == 3,
                "Soul motor installation preserves the fixed conversion cost");
        click(player, pos, drill, stack("stone_crank"));
        check(SoulTools.state(drill).motor == Catalog.Motor.STONE && SoulTools.balance(player) == 3,
                "motor swap preserves the paid part until extraction");
        ItemStack removedMotor = takeReservedPart(player, "soul_motor", 1);
        level.setBlockAndUpdate(pos, extractor);
        click(player, pos, removedMotor, ItemStack.EMPTY);
        check(SoulTools.balance(player) == 4 && starCount(player) == stars + 64,
                "extractor recovers stars after a motor swap");

        level.setBlockAndUpdate(pos, bench);
        convert(player, pos, "speed_netherite", 4, false);
        ItemStack upgrade = takeReservedPart(player, "speed_soul", 1);
        check(SoulTools.balance(player) == 3 && SoulTools.reservedStars(upgrade) == 4,
                "upgrade conversion spends a quarter soul and four stars");
        click(player, pos, drill, stack("stone_chamber"));
        var container = new SimpleContainer(1);
        container.setItem(0, upgrade);
        var upgradeSlot = new Slot(container, 0, 0, 0);
        var equipment = (Equipment) drill.getItem();
        check(equipment.overrideStackedOnOther(drill, upgradeSlot, ClickAction.SECONDARY, player)
                && container.getItem(0).isEmpty() && SoulTools.state(drill).convertedUpgrades.contains("speed_soul")
                && SoulTools.balance(player) == 3, "inventory installation retains the paid upgrade");
        check(equipment.overrideStackedOnOther(drill, upgradeSlot, ClickAction.SECONDARY, player)
                && SoulTools.reservedSoul(container.getItem(0)) == 1 && SoulTools.balance(player) == 3,
                "inventory removal returns the upgrade with its payment");
        level.setBlockAndUpdate(pos, extractor);
        click(player, pos, container.removeItem(0, 1), ItemStack.EMPTY);
        check(SoulTools.balance(player) == 4 && starCount(player) == stars + 68,
                "extractor recovers the upgrade quarter and four stars");
        takeFromInventory(player, item -> item.is(Platform.item("speed_netherite")));

        // Previously converted one-soul motors retain their original payment and work with every frame.
        SoulTools.setBalance(player, 0);
        level.setBlockAndUpdate(pos, bench);
        click(player, pos, drill, legacyMotor);
        check(legacyMotor.isEmpty() && SoulTools.state(drill).motorCredit == 4 && SoulTools.balance(player) == 0,
                "legacy Soul motor remains universal and installs with no available souls");
        click(player, pos, drill, stack("stone_crank"));
        ItemStack legacyReturned = takeReservedPart(player, "soul_motor", 4);
        int legacyStars = starCount(player);
        level.setBlockAndUpdate(pos, extractor);
        click(player, pos, legacyReturned, ItemStack.EMPTY);
        check(SoulTools.balance(player) == 4 && starCount(player) == legacyStars + 16,
                "legacy motor refunds its original recorded payment");
    }

    private static void verifyUpgradeRework(ServerPlayer player, ServerLevel level, BlockPos pos) {
        var bench = Platform.block("netherite_soul_workbench").defaultBlockState();
        var extractor = Platform.block("soul_extractor").defaultBlockState();
        int balance = SoulTools.balance(player);
        int stars = starCount(player);
        level.setBlockAndUpdate(pos, bench);
        convert(player, pos, "netherite_chamber", 16, false);
        ItemStack chamber = takeReservedPart(player, "soul_chamber", 4);
        ItemStack drill = SoulTools.make(Catalog.gear("netherite_drill"), Catalog.Motor.DIAMOND);
        GearState state = SoulTools.state(drill);
        state.charge = 4096;
        SoulTools.save(drill, state);
        click(player, pos, drill, chamber);
        check(chamber.isEmpty() && SoulTools.state(drill).slots() == Integer.MAX_VALUE, "paid Soul chamber has no slot limit");
        for (int i = 0; i < 12; i++) click(player, pos, drill, stack("speed_iron"));
        click(player, pos, drill, stack("speed_gold"));
        click(player, pos, drill, stack("speed_diamond"));
        click(player, pos, drill, stack("speed_netherite"));
        state = SoulTools.state(drill.copy());
        check(state.upgrades.size() == 15 && state.level("speed") == 21 && state.invested() == 4,
                "unlimited chamber and additive tiers survive item serialization");
        ItemStack small = stack("stone_chamber");
        click(player, pos, drill, small);
        check(!small.isEmpty() && SoulTools.state(drill).slots() == Integer.MAX_VALUE, "downgrade preserves existing upgrades");
        ItemStack armorUpgrade = stack("night_vision_iron");
        click(player, pos, drill, armorUpgrade);
        check(!armorUpgrade.isEmpty(), "armor upgrades cannot be installed on a drill");
        check(SoulTools.miningSpeed(drill, Blocks.STONE.defaultBlockState()) == 9 + 21 * 3, "mining speed is three per level");
        level.setBlockAndUpdate(pos, extractor);
        click(player, pos, drill, ItemStack.EMPTY);
        check(drill.isEmpty() && SoulTools.balance(player) == balance && starCount(player) == stars + 16, "Soul chamber refunds one soul and sixteen stars");

        level.setBlockAndUpdate(pos, bench);
        ItemStack weapon = SoulTools.make(Catalog.gear("diamond_claws"), Catalog.Motor.DIAMOND);
        state = SoulTools.state(weapon);
        state.charge = 100;
        state.chamber = 4;
        SoulTools.save(weapon, state);
        click(player, pos, weapon, stack("damage_type_igneous"));
        ItemStack competing = stack("damage_type_electric");
        click(player, pos, weapon, competing);
        check(!competing.isEmpty() && UpgradeEffects.damageType(SoulTools.state(weapon)).equals("in_fire"), "only one damage type per weapon");
        click(player, pos, weapon, stack("damage_iron"));
        click(player, pos, weapon, stack("damage_diamond"));
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        check(UpgradeEffects.weaponBonus(player) == 8, "weapon damage adds two per level");
        convert(player, pos, "damage_type_sonic", 4, false);
        ItemStack soulDamage = takeReservedPart(player, "damage_type_soul", 1);
        level.setBlockAndUpdate(pos, extractor);
        click(player, pos, soulDamage, ItemStack.EMPTY);
        takeFromInventory(player, item -> SoulTools.id(item).equals("damage_type_sonic"));
        check(SoulTools.balance(player) == balance && starCount(player) == stars + 20, "Soul damage conversion remembers its exact precursor");

        ItemStack armor = SoulTools.make(Catalog.gear("diamond_chestplate"), Catalog.Motor.DIAMOND);
        state = SoulTools.state(armor);
        state.charge = 4096;
        state.chamber = 5;
        state.upgrades.addAll(List.of("lava_immunity_iron", "health_flat_diamond", "health_multiply_iron", "luck_soul", "regeneration_soul", "death_protection_iron", "breathing_iron", "step_assist_soul", "debuff_remover_soul"));
        SoulTools.save(armor, state);
        player.setItemSlot(EquipmentSlot.CHEST, armor);
        UpgradeEffects.tick(player);
        check(UpgradeEffects.protects(player, level.damageSources().inFire()), "lava immunity prevents fire damage");
        UpgradePlatform.effect(player, "poison", 200, 0);
        check(player.getActiveEffects().stream().noneMatch(UpgradePlatform::harmful), "Soul Debuff Remover prevents negative effect application");
        check(UpgradeEffects.heal(player, 2) == 4, "Soul regeneration doubles healing");
        check(Math.abs(player.getMaxHealth() - 27.3) < .01, "Max Health adds two points per level and Health Multiplier adds 5% per level");
        var chest = new ArrayList<>(List.of(new ItemStack(Items.DIAMOND, 3)));
        UpgradeLoot.chest(player, chest);
        check(chest.stream().mapToInt(ItemStack::getCount).sum() == 6, "Soul luck doubles chest loot");
        state.upgrades.add("phase_soul");
        SoulTools.save(armor, state);
        UpgradeEffects.setToggle(player, "phase", true);
        UpgradeEffects.tick(player);
        var start = player.position();
        boolean wasSneaking = player.isShiftKeyDown();
        player.setShiftKeyDown(false);
        var wall = pos.above(4);
        var previous = level.getBlockState(wall);
        var above = level.getBlockState(wall.above());
        var below = level.getBlockState(wall.below());
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(wall.above(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(wall.below(), Blocks.STONE.defaultBlockState());
        player.setPos(wall.getX() - .5, wall.getY(), wall.getZ() + .5);
        check(!player.getAbilities().flying && !player.getAbilities().mayfly, "Phase alone grants no flight");
        var step = new net.minecraft.world.phys.Vec3(.1, -.08, 0);
        for (int i = 0; i < 10; i++) player.move(net.minecraft.world.entity.MoverType.SELF, step);
        check(Math.abs(player.getX() - wall.getX() - .5) < .01, "Phase enters a two-block wall in small steps");
        check(!player.isInWall(), "Phase prevents suffocation at eye height");
        check(player.getY() < wall.getY(), "Phase preserves falling in midair");
        player.setPos(wall.getX() + .5, wall.getY(), wall.getZ() + .5);
        player.move(net.minecraft.world.entity.MoverType.SELF, new net.minecraft.world.phys.Vec3(0, -.08, 0));
        check(player.getY() == wall.getY(), "Phase retains floor collision");
        player.setShiftKeyDown(true);
        player.move(net.minecraft.world.entity.MoverType.SELF, new net.minecraft.world.phys.Vec3(0, -.2, 0));
        player.setShiftKeyDown(false);
        check(player.getY() < wall.getY() - .15, "Phase descends through stone while sneaking");
        player.move(net.minecraft.world.entity.MoverType.SELF, new net.minecraft.world.phys.Vec3(0, 1.2, 0));
        check(player.getY() > wall.getY() + .95, "Phase climbs through stone");
        player.setPos(wall.getX() + .5, wall.getY(), wall.getZ() + .5);
        for (int i = 0; i < 10; i++) player.move(net.minecraft.world.entity.MoverType.SELF, step);
        check(player.getX() > wall.getX() + 1, "Phase exits the wall");
        UpgradeEffects.setToggle(player, "phase", false);
        UpgradeEffects.tick(player);
        player.setPos(wall.getX() - .5, wall.getY(), wall.getZ() + .5);
        check(!SoulTools.isPhasing(player), "Phase toggle turns off");
        player.setOnGround(false);
        for (int i = 0; i < 10; i++) player.move(net.minecraft.world.entity.MoverType.SELF, step);
        check(player.getX() < wall.getX(), "Phase restores wall collisions when disabled");
        player.setPos(start.x, start.y, start.z);
        player.setShiftKeyDown(wasSneaking);
        level.setBlockAndUpdate(wall, previous);
        level.setBlockAndUpdate(wall.above(), above);
        level.setBlockAndUpdate(wall.below(), below);
        check(UpgradeEffects.deathProtection(player) && !UpgradeEffects.deathProtection(player)
                && SoulTools.state(armor).charge == 3072, "death protection spends 512 uses and respects its cooldown");
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        UpgradeEffects.tick(player);

        ItemStack bucket = new ItemStack(Items.LAVA_BUCKET);
        check(LavaFuel.craftingContainer(bucket, 1000, false) != null && LavaFuel.craftingContainer(bucket, 4000, false) == null
                && LavaFuel.craftingContainer(bucket, 1000, true).is(Items.BUCKET) && bucket.is(Items.LAVA_BUCKET), "crafting consumes the lava and preserves the container");
        check(BoonWeights.ores(level, pos, Blocks.SAND.defaultBlockState()).stream().anyMatch(ore -> ore.item() == Items.PRISMARINE), "sand Boon produces prismarine");
        check(BoonWeights.ores(level, pos, Blocks.STONE.defaultBlockState()).stream().anyMatch(ore -> ore.item() == Items.DIAMOND_ORE), "Boon reads the biome's placed ore features");
        verifyTrashFilter(player);
    }

    private static void verifyLargeSoulChamber() throws java.io.IOException {
        GearState state = new GearState();
        state.gear = Catalog.gear("diamond_drill");
        state.motor = Catalog.Motor.DIAMOND;
        state.chamber = 5;
        state.upgrades.addAll(java.util.Collections.nCopies(8000, "speed_netherite"));
        var bytes = new java.io.ByteArrayOutputStream();
        net.minecraft.nbt.NbtIo.write(state.write(), new java.io.DataOutputStream(bytes));
        var read = net.minecraft.nbt.NbtIo.read(new java.io.DataInputStream(new java.io.ByteArrayInputStream(bytes.toByteArray())));
        check(GearState.read(read).upgrades.size() == 8000, "Soul chamber persists beyond a single NBT string's size limit");
    }

    private static void verifyTrashFilter(ServerPlayer player) {
        ItemStack filter = stack("trash_iron");
        var container = new SimpleContainer(2);
        container.setItem(0, filter);
        ItemStack sample = new ItemStack(Items.COBBLESTONE, 2);
        container.setItem(1, sample);
        Slot slot = new Slot(container, 0, 0, 0);
        SlotAccess cursor = new SlotAccess() {
            @Override public ItemStack get() { return container.getItem(1); }
            @Override public boolean set(ItemStack stack) { container.setItem(1, stack); return true; }
        };
        check(((UpgradeItem) filter.getItem()).overrideOtherStackedOnMe(filter, sample, slot, ClickAction.SECONDARY, player, cursor)
                && sample.getCount() == 1, "trash upgrade takes exactly one filter sample");
        filter = TestPlayer.promoteTrash(player, filter);
        check(SoulTools.id(filter).equals("trash_gold") && Platform.string(Platform.data(filter), SoulTools.TRASH_FILTER).equals("minecraft:cobblestone"),
                "crafting a higher Trash tier preserves its stored filter sample");
        var drill = SoulTools.make(Catalog.gear("golden_drill"), Catalog.Motor.IRON);
        var state = SoulTools.state(drill);
        state.chamber = 2;
        check(SoulTools.canInstallUpgrade(player, state, filter) && SoulTools.installUpgrade(player, drill, state, filter), "configured trash upgrade installs");
        var saved = SoulTools.state(drill.copy());
        ItemStack returned = SoulTools.lastUpgrade(saved);
        container.setItem(1, ItemStack.EMPTY);
        check(((UpgradeItem) returned.getItem()).overrideOtherStackedOnMe(returned, ItemStack.EMPTY, slot, ClickAction.SECONDARY, player, cursor)
                && container.getItem(1).is(Items.COBBLESTONE) && container.getItem(1).getCount() == 1, "trash sample survives installation and removal");
    }

    private static void verifyAddonTiers(ServerPlayer player, ServerLevel level, BlockPos pos) {
        String previous = AddonRegistry.snapshot();
        try {
            AddonRegistry.receive("""
                    {"test:steel":{"kind":"frame_tier","base":"diamond","name":"Steel","mining_speed":15},
                     "test:crank":{"kind":"motor_tier","base":"stone_crank","capacity":300,"recharge":9},
                     "test:chamber":{"kind":"chamber_tier","slots":12},
                     "test:upgrade_tier":{"kind":"upgrade_tier","level":3},
                     "test:boost":{"kind":"upgrade","effect":"speed","category":"drill","tier":"test:upgrade_tier"}}
                    """);
            level.setBlockAndUpdate(pos, Platform.block("netherite_soul_workbench").defaultBlockState());
            ItemStack frame = AddonRegistry.partStack("test:steel/drill_frame");
            ItemStack motor = AddonRegistry.partStack("test:crank");
            click(player, pos, frame, motor);
            check(frame.isEmpty() && motor.isEmpty(), "addon frame and motor assemble");
            ItemStack tool = takeFromInventory(player, item -> SoulTools.state(item).frameVariant.equals("test:steel/drill_frame"));
            click(player, pos, tool, AddonRegistry.partStack("test:chamber"));
            click(player, pos, tool, AddonRegistry.upgradeStack("test:boost"));
            player.setItemInHand(InteractionHand.MAIN_HAND, tool);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            SoulTools.recharge(player, level, InteractionHand.MAIN_HAND);
            var state = SoulTools.state(tool.copy());
            check(state.capacity() == 300 && state.charge == 18 && state.slots() == 12 && state.level("speed") == 3
                    && SoulTools.miningSpeed(tool, Blocks.STONE.defaultBlockState()) == 24, "addon tier stats persist and apply");
            click(player, pos, tool, stack("iron_drill_frame"));
            check(SoulTools.state(tool).frameVariant.equals("test:steel/drill_frame"), "downgrade rejects an incompatible higher upgrade");
            SoulTools.removeUpgrade(player, tool, SoulTools.state(tool));
            click(player, pos, tool, stack("iron_drill_frame"));
            takeFromInventory(player, item -> SoulTools.id(item).equals("test:steel/drill_frame"));
        } finally { AddonRegistry.receive(previous); }
    }

    private static void verifyDatapack(MinecraftServer server, ServerPlayer player) {
        if (!TestPlayer.recipeExists(server, "addon_fixture_upgrade")) return;
        check(AddonRegistry.part("testpack:alloy/drill_frame") != null && AddonRegistry.part("testpack:crank").capacity() == 320
                && AddonRegistry.part("testpack:chamber").slots() == 14, "addon definitions loaded from datapack resources");
        ItemStack addon = TestPlayer.addonRecipe(server, "addon_fixture_upgrade", new ItemStack(Items.PAPER));
        check(SoulTools.id(addon).equals("testpack:boost") && UpgradeCatalog.get("testpack:boost").level() == 3
                && UpgradeCatalog.get("testpack:boost").value("per_level", 0) == 4, "data-driven upgrade recipe preserves tier and values");
        ItemStack part = TestPlayer.addonRecipe(server, "addon_fixture_part", new ItemStack(Items.AMETHYST_SHARD));
        check(SoulTools.id(part).equals("testpack:alloy/drill_frame"), "data-driven frame recipe has valid addon data");
        ItemStack armor = SoulTools.make(Catalog.gear("diamond_chestplate"), Catalog.Motor.DIAMOND);
        var state = SoulTools.state(armor);
        state.charge = 100;
        state.upgrades.add("luck_soul");
        state.chamber = 1;
        SoulTools.save(armor, state);
        player.setItemSlot(EquipmentSlot.CHEST, armor);
        check(TestPlayer.chestLoot(player) == 6, "Soul luck doubles loot through the actual chest loot table");
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        System.out.println("SOULTECH_DATAPACK_PASSED");
    }

    private static void verifyCombatUpgrades(ServerPlayer player, ServerLevel level, BlockPos pos) {
        ItemStack weapon = SoulTools.make(Catalog.gear("diamond_claws"), Catalog.Motor.DIAMOND);
        var state = SoulTools.state(weapon);
        state.charge = 200;
        state.chamber = 4;
        state.upgrades.addAll(List.of("speed_soul", "damage_type_soul", "echo_soul", "damage_iron"));
        SoulTools.save(weapon, state);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.setPos(pos.getX() + .5, pos.getY() + 2, pos.getZ() + .5);
        player.setYRot(0);
        player.setXRot(0);
        UpgradeEffects.tick(player);
        var target = TestPlayer.target(level, "iron_golem", player.getX(), player.getY(), player.getZ() + 3);
        var next = TestPlayer.target(level, "iron_golem", player.getX() + 3, player.getY(), player.getZ() + 3);
        check(SoulTools.attack(player, target) && target.getHealth() < target.getMaxHealth(), "typed Soul attack deals damage");
        var third = TestPlayer.target(level, "iron_golem", player.getX() + 7, player.getY(), player.getZ() + 3);
        var outside = TestPlayer.target(level, "iron_golem", player.getX() + 9, player.getY(), player.getZ() + 3);
        float firstHit = target.getHealth();
        UpgradeEffects.tickAttacks(player, level.getGameTime() + 20);
        check(target.getHealth() < firstHit && next.getHealth() < next.getMaxHealth(), "Soul echo repeats damage and chains to matching target");
        target.discard();
        check(third.getHealth() < third.getMaxHealth() && outside.getHealth() == outside.getMaxHealth(), "echo chains within the original radius only");
        next.discard();
        third.discard();
        outside.discard();

        state = SoulTools.state(weapon);
        state.upgrades.remove("echo_soul");
        state.upgrades.add("air_slash_soul");
        SoulTools.save(weapon, state);
        var jump = TestPlayer.target(level, "iron_golem", player.getX() + 3, player.getY(), player.getZ() + 5);
        var last = TestPlayer.target(level, "iron_golem", player.getX() + 6, player.getY(), player.getZ() + 5);
        var airTarget = TestPlayer.target(level, "iron_golem", player.getX(), player.getY(), player.getZ() + 5);
        check(UpgradeEffects.airSlash(player), "full swing launches an air slash");
        for (int i = 0; i < 8; i++) UpgradeEffects.tickAttacks(player, level.getGameTime() + i);
        check(airTarget.getHealth() < airTarget.getMaxHealth(), "air slash collides with entities and deals damage");
        check(jump.getHealth() < jump.getMaxHealth() && last.getHealth() < last.getMaxHealth(), "air slash chains more than once");
        jump.discard();
        last.discard();
        airTarget.discard();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    private static void verifyDrillAndLoot(ServerPlayer player, ServerLevel level, BlockPos pos) {
        ItemStack silk = SoulTools.make(Catalog.gear("wooden_drill"), Catalog.Motor.DIAMOND);
        var silkState = SoulTools.state(silk);
        silkState.charge = 100;
        silkState.chamber = 1;
        silkState.upgrades.add("silk_touch_soul");
        SoulTools.save(silk, silkState);
        player.setItemInHand(InteractionHand.MAIN_HAND, silk);
        UpgradeEffects.setToggle(player, "silk_touch", true);
        check(Blocks.OBSIDIAN.defaultBlockState().canHarvestBlock(level, pos, player), "Soul Silk Touch allows harvesting beyond the frame's normal tier");
        ItemStack tool = SoulTools.make(Catalog.gear("diamond_drill"), Catalog.Motor.DIAMOND);
        GearState state = SoulTools.state(tool);
        state.chamber = 4;
        state.charge = 100;
        state.upgrades.addAll(List.of("silk_touch_iron", "boon_of_stone_soul"));
        SoulTools.save(tool, state);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        var drops = UpgradeLoot.block(level, pos, Blocks.DIAMOND_ORE.defaultBlockState(), null, player, tool,
                new ArrayList<>(List.of(new ItemStack(Items.DIAMOND))));
        check(drops.stream().anyMatch(item -> item.is(Items.DIAMOND_ORE)), "Silk Touch uses vanilla block loot");
        UpgradeEffects.setToggle(player, "silk_touch", false);
        drops = UpgradeLoot.block(level, pos, Blocks.STONE.defaultBlockState(), null, player, tool, new ArrayList<>());
        check(!drops.isEmpty(), "Soul Boon guarantees a registered ore on eligible stone");
        state = SoulTools.state(tool);
        state.upgrades.clear();
        state.upgrades.add("smelter_iron");
        SoulTools.save(tool, state);
        int charge = state.charge;
        drops = UpgradeLoot.block(level, pos, Blocks.IRON_ORE.defaultBlockState(), null, player, tool,
                new ArrayList<>(List.of(new ItemStack(Items.RAW_IRON, 2))));
        check(drops.size() == 1 && drops.get(0).is(Items.IRON_INGOT) && drops.get(0).getCount() == 2
                && SoulTools.state(tool).charge == charge - 2, "Smelter converts actual drops and charges one additional use");

        state = SoulTools.state(tool);
        state.upgrades.clear();
        state.upgrades.add("trash_soul");
        state.trashFilters.put(0, "minecraft:cobblestone");
        SoulTools.save(tool, state);
        charge = state.charge;
        drops = UpgradeLoot.block(level, pos, Blocks.STONE.defaultBlockState(), null, player, tool,
                new ArrayList<>(List.of(new ItemStack(Items.COBBLESTONE, 2))));
        check(drops.isEmpty() && SoulTools.state(tool).charge == charge + 16, "Soul Trash voids filtered items and restores four uses per item");

        UpgradeEffects.setToggle(player, "trash", false);
        drops = UpgradeLoot.block(level, pos, Blocks.STONE.defaultBlockState(), null, player, tool,
                new ArrayList<>(List.of(new ItemStack(Items.COBBLESTONE, 2))));
        check(!drops.isEmpty(), "Trash toggle keeps filtered items");
        UpgradeEffects.setToggle(player, "trash", true);
        BlockPos chest = pos.offset(3, 0, 0);
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        state = SoulTools.state(tool);
        state.upgrades.clear();
        state.trashFilters.clear();
        state.upgrades.add("magnet_soul");
        SoulTools.save(tool, state);
        check(UpgradeLoot.bindMagnet(player, tool, chest), "Soul Magnet binds to a real container");
        drops = UpgradeLoot.block(level, pos, Blocks.STONE.defaultBlockState(), null, player, tool,
                new ArrayList<>(List.of(new ItemStack(Items.COBBLESTONE, 5))));
        var block = (net.minecraft.world.Container) level.getBlockEntity(chest);
        int received = 0;
        for (int slot = 0; slot < block.getContainerSize(); slot++) if (block.getItem(slot).is(Items.COBBLESTONE)) received += block.getItem(slot).getCount();
        check(drops.isEmpty() && received == 5, "Soul Magnet transfers block loot into the bound container");
        level.setBlockAndUpdate(chest, Blocks.AIR.defaultBlockState());
        state = SoulTools.state(tool);
        state.upgrades.clear();
        state.upgrades.add("hammer_iron");
        state.charge = 100;
        SoulTools.save(tool, state);
        BlockPos center = pos.offset(0, 4, 5);
        player.setPos(center.getX() + .5, center.getY() - 1, center.getZ() - 2.5);
        player.setYRot(0);
        player.setXRot(0);
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) level.setBlockAndUpdate(center.offset(x, y, 0), Blocks.STONE.defaultBlockState());
        player.gameMode.destroyBlock(center);
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) check(level.getBlockState(center.offset(x, y, 0)).isAir(), "Hammer breaks a 3x3 plane");
        state = SoulTools.state(tool);
        state.upgrades.clear();
        state.upgrades.add("hammer_soul");
        SoulTools.save(tool, state);
        UpgradeEffects.setToggle(player, "hammer_radius", true);
        UpgradeEffects.setToggle(player, "hammer_depth", true);
        UpgradeEffects.setToggle(player, "hammer_depth", true);
        for (int d = 0; d < 3; d++) for (int x = -2; x <= 2; x++)
            level.setBlockAndUpdate(center.offset(x, 0, d), Blocks.STONE.defaultBlockState());
        player.gameMode.destroyBlock(center);
        check(level.getBlockState(center.offset(1, 0, 1)).isAir() && !level.getBlockState(center.offset(2, 0, 0)).isAir()
                && !level.getBlockState(center.offset(0, 0, 2)).isAir(), "Hammer keys independently choose 3x3 and two layers");
        UpgradeEffects.setToggle(player, "silk_touch", true);
    }

    private static void verifyVersion120(ServerPlayer player, ServerLevel level, BlockPos pos) {
        var tool = SoulTools.make(Catalog.gear("diamond_drill"), Catalog.Motor.SOUL);
        var state = SoulTools.state(tool);
        state.chamber = 4;
        SoulTools.save(tool, state);
        var upgrade = stack("speed_soul");
        check(SoulTools.canInstallUpgrade(player, state, upgrade), "Soul motor accepts Soul upgrades");
        var armor = SoulTools.make(Catalog.gear("soul_helmet"), Catalog.Motor.SOUL);
        var armorState = SoulTools.state(armor);
        armorState.chamber = 5;
        check(SoulTools.canInstallUpgrade(player, armorState, upgrade), "Soul armor accepts Soul upgrades with Soul chamber");
        check(SoulTools.installUpgrade(player, tool, state, upgrade), "install Soul speed");
        state = SoulTools.state(tool);
        state.chamber = 5;
        state.upgrades.add("dropless_protection");
        SoulTools.save(tool, state);
        check(!SoulTools.canInstallUpgrade(player, state, stack("fortune_soul")), "Soul chamber rejects Soul upgrades on tools");
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        SoulTools.tick(player);
        state = SoulTools.state(tool);
        check(state.upgrades.equals(List.of("dropless_protection")), "legacy Soul upgrade ejected without removing regular upgrades");
        takeFromInventory(player, item -> item.is(Platform.item("speed_soul")));

        // Use the full conversion path to verify paid upgrades keep their reservation when ejected.
        level.setBlockAndUpdate(pos, Platform.block("netherite_soul_workbench").defaultBlockState());
        int balance = SoulTools.balance(player);
        convert(player, pos, "fortune_netherite", 4, false);
        ItemStack paid = takeReservedPart(player, "fortune_soul", 1);
        state.chamber = 4;
        SoulTools.save(tool, state);
        click(player, pos, tool, paid);
        check(paid.isEmpty(), "paid Soul upgrade accepted by a regular chamber with a Soul motor");
        click(player, pos, tool, stack("soul_chamber"));
        ItemStack returned = takeReservedPart(player, "fortune_soul", 1);
        check(SoulTools.reservedStars(returned) == 4 && SoulTools.balance(player) == balance - 1
                && SoulTools.state(tool).upgrades.equals(List.of("dropless_protection")),
                "Soul chamber ejects the paid upgrade and preserves its stars and credits");
        level.setBlockAndUpdate(pos, Platform.block("soul_extractor").defaultBlockState());
        click(player, pos, returned, ItemStack.EMPTY);
        check(SoulTools.balance(player) == balance, "ejected upgrade remains refundable");
        state = SoulTools.state(tool);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);

        BlockPos glass = pos.offset(0, 2, 0);
        level.setBlockAndUpdate(glass, Blocks.GLASS.defaultBlockState());
        check(UpgradeLoot.preventDroplessBreak(player, glass), "dropless protection rejects glass without Silk Touch");
        state.upgrades.add("silk_touch_iron");
        SoulTools.save(tool, state);
        UpgradeEffects.setToggle(player, "silk_touch", true);
        check(!UpgradeLoot.preventDroplessBreak(player, glass), "dropless protection allows a Silk Touch drop");
        level.setBlockAndUpdate(glass, Blocks.STONE.defaultBlockState());
        check(SoulTools.capBreakSpeed(player, Blocks.STONE.defaultBlockState(), glass, 1000000) < 1000000,
                "dropless protection includes Stone Speed");
        UpgradeEffects.setToggle(player, "silk_touch", false);
        check(!UpgradeLoot.preventDroplessBreak(player, glass), "dropless protection allows stone");
        level.setBlockAndUpdate(glass, Blocks.AMETHYST_CLUSTER.defaultBlockState());
        state.upgrades.add("fortune_diamond");
        state.upgrades.add("multiply_iron");
        SoulTools.save(tool, state);
        check(!UpgradeLoot.preventDroplessBreak(player, glass), "protected cluster has a viable roll");
        var prepared = UpgradeLoot.block(level, glass, level.getBlockState(glass), null, player, tool, new ArrayList<>());
        check(prepared.stream().mapToInt(ItemStack::getCount).sum() >= 8, "dropless protection reuses both full cluster rolls");
        state.upgrades.remove("multiply_iron");
        SoulTools.save(tool, state);
        boolean bonus = false;
        for (int i = 0; i < 20; i++) {
            var drops = UpgradeLoot.block(level, glass, level.getBlockState(glass), null, player, tool, new ArrayList<>());
            bonus |= drops.stream().mapToInt(ItemStack::getCount).sum() > 4;
        }
        check(bonus, "Fortune uses full crystal cluster harvest");
        verifyConfiguredLimits(player, armor, armorState, state);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        level.setBlockAndUpdate(glass, Blocks.AIR.defaultBlockState());
        UpgradeEffects.setToggle(player, "silk_touch", true);
        System.out.println("SOULTECH_1_2_0_PASSED");
    }

    private static void verifyConfiguredLimits(ServerPlayer player, ItemStack armor, GearState armorState, GearState toolState) {
        // The test profile may supply custom limits; exercise the live configuration values.
        int count = 0;
        while (count < 12 && !Platform.upgradeLimitReached(toolState, UpgradeCatalog.get("fortune_diamond"))) {
            toolState.upgrades.add("fortune_diamond");
            count++;
        }
        if (Platform.upgradeLimitReached(toolState, UpgradeCatalog.get("fortune_diamond")))
            check(!SoulTools.canInstallUpgrade(player, toolState, stack("fortune_diamond")), "configured upgrade count blocks installation");
        armorState.upgrades.addAll(java.util.Collections.nCopies(100, "health_flat_netherite"));
        armorState.upgrades.add("health_multiply_soul");
        armorState.upgrades.add("evasion_soul");
        SoulTools.save(armor, armorState);
        player.setItemSlot(EquipmentSlot.HEAD, armor);
        UpgradeEffects.tick(player);
        check(player.getMaxHealth() <= Math.max(20, Platform.maxUpgradeHealth()) + .01, "configured maximum upgrade health");
        if (Platform.maxEvasion() == 0)
            check(!UpgradeEffects.protects(player, player.level().damageSources().inFire()), "zero configured evasion disables Soul Evasion");
        System.out.println("SOULTECH_LIMITS_PASSED: health=" + Platform.maxUpgradeHealth() + ", evasion=" + Platform.maxEvasion());
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        UpgradeEffects.tick(player);
    }

    private static void verifyOptionalArmorIntegrations(ServerPlayer player) throws Exception {
        ItemStack armor = SoulTools.make(Catalog.gear("diamond_chestplate"), Catalog.Motor.DIAMOND);
        GearState state = SoulTools.state(armor);
        state.charge = 2000;
        state.chamber = 4;
        state.upgrades.addAll(List.of("breathing_iron", "radiation_shielding_soul"));
        SoulTools.save(armor, state);
        ItemStack previous = player.getItemBySlot(EquipmentSlot.CHEST);
        player.setItemSlot(EquipmentSlot.CHEST, armor);
        try {
            try {
                Class<?> oxygen = Class.forName("earth.terrarium.adastra.api.events.AdAstraEvents$EntityOxygenEvent");
                check((Boolean) oxygen.getMethod("fire", net.minecraft.world.entity.Entity.class, boolean.class).invoke(null, player, false), "Ad Astra oxygen callback");
                Class<?> tick = Class.forName("earth.terrarium.adastra.api.events.AdAstraEvents$OxygenTickEvent");
                check(!(Boolean) tick.getMethod("fire", ServerLevel.class, net.minecraft.world.entity.LivingEntity.class).invoke(null, player.level(), player), "Ad Astra prevents oxygen depletion");
                System.out.println("SOULTECH_AD_ASTRA_PASSED");
            } catch (ClassNotFoundException absent) { }
            try {
                Class<?> shielding = Class.forName("mekanism.api.radiation.capability.IRadiationShielding");
                check(TestPlayer.recipeExists(((ServerLevel) player.level()).getServer(), "radiation_shielding_iron"), "uranium activates radiation shielding recipe");
                Object capability = UpgradePlatform.radiationCapability(armor);
                check(capability != null && ((Number) shielding.getMethod("getRadiationShielding").invoke(capability)).doubleValue() == 1,
                        "Mekanism reads full radiation shielding capability");
                Class<?> radiation = Class.forName("mekanism.api.radiation.capability.IRadiationEntity");
                Object dose = UpgradePlatform.radiationHandler(player);
                check(dose != null, "Mekanism entity radiation capability");
                radiation.getMethod("set", double.class).invoke(dose, 10.0);
                UpgradePlatform.radiation(player, List.of(armor));
                check(Math.abs(((Number) radiation.getMethod("getRadiation").invoke(dose)).doubleValue() - 9) < .0001
                        && SoulTools.state(armor).charge == 1800, "Soul radiation cleans 10% for 10% charge");
                radiation.getMethod("set", double.class).invoke(dose, 0.0);
                System.out.println("SOULTECH_MEKANISM_PASSED");
            } catch (ClassNotFoundException absent) { }
        } finally { player.setItemSlot(EquipmentSlot.CHEST, previous); }
    }

    private static void click(ServerPlayer player, BlockPos pos, ItemStack main, ItemStack off) {
        player.setItemInHand(InteractionHand.MAIN_HAND, main);
        player.setItemInHand(InteractionHand.OFF_HAND, off);
        check(SoulTools.blockUse(player, player.level(), pos, InteractionHand.MAIN_HAND), "workstation interaction");
    }

    private static void convert(ServerPlayer player, BlockPos pos, String part, int starCost, boolean starsInMainHand) {
        ItemStack source = stack(part);
        ItemStack stars = new ItemStack(Items.NETHER_STAR, starCost);
        click(player, pos, starsInMainHand ? stars : source, starsInMainHand ? source : stars);
        check(source.isEmpty() && stars.isEmpty(), "conversion consumes materials for " + part);
    }

    private static int starCount(ServerPlayer player) {
        var inventory = player.getInventory();
        int stars = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.getItem(slot);
            if (stack.is(Items.NETHER_STAR)) stars += stack.getCount();
        }
        return stars;
    }

    private static ItemStack takeReservedPart(ServerPlayer player, String id, int quarters) {
        return takeFromInventory(player, candidate -> candidate.is(Platform.item(id))
                && SoulTools.reservedSoul(candidate) == quarters);
    }

    private static ItemStack takeFromInventory(ServerPlayer player, Predicate<ItemStack> matches) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack candidate = inventory.getItem(slot);
            if (matches.test(candidate)) return inventory.removeItem(slot, 1);
        }
        throw new IllegalStateException("expected output in inventory");
    }

    private static void verifyModifications(ServerPlayer player, BlockPos bench, ItemStack drill) {
        var equipment = (Equipment) drill.getItem();
        var container = new SimpleContainer(2);
        container.setItem(0, drill);
        var gearSlot = new Slot(container, 0, 0, 0);
        SlotAccess cursor = new SlotAccess() {
            @Override public ItemStack get() { return container.getItem(1); }
            @Override public boolean set(ItemStack stack) {
                container.setItem(1, stack);
                return true;
            }
        };
        ItemStack upgrade = stack("speed_soul");
        check(equipment.overrideOtherStackedOnMe(drill, upgrade, gearSlot, ClickAction.SECONDARY, player, cursor)
                && upgrade.isEmpty() && SoulTools.balance(player) == 4, "right click equipped slot to install without charging");
        player.setItemInHand(InteractionHand.MAIN_HAND, drill);
        player.setItemInHand(InteractionHand.OFF_HAND, stack("soul_drill_frame"));
        SoulTools.blockUse(player, player.level(), bench, InteractionHand.MAIN_HAND);
        check(SoulTools.gear(drill).id().equals("soul_drill") && player.getOffhandItem().isEmpty(),
                "Soul frame accepts Soul upgrades with a regular chamber");
        check(equipment.overrideOtherStackedOnMe(drill, ItemStack.EMPTY, gearSlot, ClickAction.SECONDARY, player, cursor)
                && container.getItem(1).is(Platform.item("speed_soul")) && SoulTools.balance(player) == 4,
                "empty cursor removes upgrade without changing balance");
        ItemStack stack = stack("speed_iron");
        stack.setCount(2);
        container.setItem(1, stack);
        var upgradeSlot = new Slot(container, 1, 0, 0);
        check(equipment.overrideStackedOnOther(drill, upgradeSlot, ClickAction.SECONDARY, player)
                && container.getItem(1).getCount() == 1 && SoulTools.state(drill).upgrades.equals(List.of("speed_iron")),
                "equipment on cursor takes one upgrade");

        check(SoulTools.gear(drill).id().equals("soul_drill") && SoulTools.balance(player) == 4
                && SoulTools.state(drill).charge == 2 && SoulTools.state(drill).chamber == 1
                && SoulTools.state(drill).upgrades.equals(List.of("speed_iron")),
                "swap frame keeps charge, chamber and upgrades");
        ItemStack returned = ItemStack.EMPTY;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            var candidate = player.getInventory().getItem(i);
            if (candidate.is(Platform.item("iron_drill_frame"))) returned = candidate;
        }
        check(!returned.isEmpty(), "previous frame returned");
        player.setItemInHand(InteractionHand.OFF_HAND, returned.copy());
        SoulTools.blockUse(player, player.level(), bench, InteractionHand.MAIN_HAND);
        check(SoulTools.gear(drill).id().equals("iron_drill") && SoulTools.balance(player) == 4,
                "swapping away from a Soul frame keeps balance");
    }

    private static void verifyLegacyCredit(ServerPlayer player, BlockPos pos) {
        var bench = Platform.block("netherite_soul_workbench").defaultBlockState();
        var extractor = Platform.block("soul_extractor").defaultBlockState();
        var level = player.level();
        level.setBlockAndUpdate(pos, bench);
        ItemStack old = SoulTools.make(Catalog.gear("soul_drill"), Catalog.Motor.IRON);
        var data = Platform.data(old);
        data.remove("credit_version");
        data.putString("owner", player.getStringUUID());
        Platform.writeData(old, data);
        int initial = SoulTools.balance(player);
        int stars = starCount(player);
        click(player, pos, old, stack("iron_drill_frame"));
        check(SoulTools.balance(player) == initial && SoulTools.state(old).invested() == 0,
                "old paid frame is removed without another charge or refund");
        ItemStack legacy = takeReservedPart(player, "soul_drill_frame", 4);
        check(SoulTools.reservedStars(legacy) == 0, "legacy assembly keeps its soul credit without inventing stars");
        level.setBlockAndUpdate(pos, extractor);
        click(player, pos, legacy, ItemStack.EMPTY);
        check(legacy.isEmpty() && SoulTools.balance(player) == initial + 4 && starCount(player) == stars,
                "legacy assembly credit is refunded only by extraction");
        SoulTools.setBalance(player, initial);
    }

    private static void verifyVisualMotion() {
        var idle = new VisualMotion.Rotor();
        var mining = new VisualMotion.Rotor();
        idle.phase(1_000_000_000L, false);
        mining.phase(1_000_000_000L, true);
        int idlePose = idle.phase(1_200_000_000L, false);
        int miningPose = mining.phase(1_200_000_000L, true);
        check(idlePose == 0 && miningPose >= 6 && miningPose < VisualMotion.POSES,
                "a mining drill advances through more poses than an idle drill");
        check(VisualMotion.crankAngle(120, 100, 0) == 0 && VisualMotion.crankAngle(120, 105, 0) == 180
                && VisualMotion.crankAngle(120, 120, 0) == 0 && VisualMotion.crankAngle(120, 70, 0) == 0,
                "a synchronized wind-up produces two turns and returns the handle to rest");
    }

    private static void verifyWornRecharge(ServerPlayer player, ServerPlayer helper) {
        var iron = SoulTools.make(Catalog.gear("iron_helmet"), Catalog.Motor.WOOD);
        var diamond = SoulTools.make(Catalog.gear("diamond_chestplate"), Catalog.Motor.STONE);
        var coal = SoulTools.make(Catalog.gear("iron_boots"), Catalog.Motor.IRON);
        player.setItemSlot(EquipmentSlot.HEAD, iron);
        player.setItemSlot(EquipmentSlot.CHEST, diamond);
        player.setItemSlot(EquipmentSlot.FEET, coal);
        check(!SoulTools.rechargeWornCranks(helper, player, InteractionHand.MAIN_HAND), "helper must sneak");
        helper.setShiftKeyDown(true);
        check(SoulTools.rechargeWornCranks(helper, player, InteractionHand.MAIN_HAND)
                && SoulTools.state(iron).charge == 4 && SoulTools.state(diamond).charge == 8
                && SoulTools.state(coal).charge == 0, "helper winds only worn cranks");
        check(SoulTools.state(iron).crankReady == player.level().getGameTime() + GearState.WIND_TICKS
                && SoulTools.state(iron).crankReady == SoulTools.state(diamond).crankReady,
                "helper writes one synchronized animation window on the wearer's armor");
        SoulTools.rechargeWornCranks(helper, player, InteractionHand.MAIN_HAND);
        check(SoulTools.state(iron).charge == 4 && SoulTools.state(diamond).charge == 8, "worn crank cooldown");
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
    }

    private static ItemStack use(ServerPlayer player, BlockPos pos, String main, String off) {
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack(main));
        player.setItemInHand(InteractionHand.OFF_HAND, stack(off));
        check(SoulTools.blockUse(player, player.level(), pos, InteractionHand.MAIN_HAND), "workbench interaction");
        String gear = main.substring(0, main.length() - "_frame".length());
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack found = player.getInventory().getItem(i);
            if (Catalog.gear(gear).equals(SoulTools.gear(found))) return found.copy();
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack stack(String id) { return new ItemStack(Platform.item(id)); }

    private static void check(boolean reached, String step) {
        if (!reached) throw new IllegalStateException(step);
    }

    private SelfTest() {}
}
