"""Version differences for the singleton equipment item and its world migration."""

def equipment(java, shared, forge, modern):
    imports = [
        "import net.minecraft.world.entity.ai.attributes.AttributeModifier;",
        "import net.minecraft.world.entity.ai.attributes.Attributes;",
    ]
    if not modern:
        imports += [
            "import net.minecraft.world.item.ArmorItem;",
            "import net.minecraft.world.item.ArmorMaterial;",
            "import net.minecraft.world.item.ArmorMaterials;",
            "import net.minecraft.world.InteractionHand;",
            "import net.minecraft.world.InteractionResultHolder;",
        ]
    if not forge:
        imports += [
            "import net.minecraft.core.Holder;",
            "import net.minecraft.core.component.DataComponents;",
            "import net.minecraft.world.entity.EquipmentSlotGroup;",
            "import net.minecraft.world.item.enchantment.Enchantment;",
        ]
    early = "" if modern else """
    @Override
    public EquipmentSlot getEquipmentSlot(ItemStack stack) {
        var gear = SoulTools.gear(stack);
        return gear == null ? EquipmentSlot.MAINHAND : slot(gear);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        var gear = SoulTools.gear(held);
        if (gear == null || !gear.armor()) return InteractionResultHolder.pass(held);
        var slot = slot(gear);
        ItemStack worn = player.getItemBySlot(slot);
        if (BINDING && !player.getAbilities().instabuild) return InteractionResultHolder.fail(held);
        if (!Platform.client(level)) {
            player.setItemSlot(slot, held.copy());
            player.setItemInHand(hand, worn.copy());
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), Platform.client(level));
    }
""".replace("BINDING", ("net.minecraft.world.item.enchantment.EnchantmentHelper.hasBindingCurse(worn)" if forge else
        "net.minecraft.world.item.enchantment.EnchantmentHelper.has(worn, net.minecraft.world.item.enchantment.EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)"))
    extra = """
    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(ToolGrip.EXTENSION);
    }

    @Override
    public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        return com.google.common.collect.ImmutableMultimap.of();
    }

    @Override
    public boolean canBeDepleted() { return false; }

    @Override
    public net.minecraftforge.common.capabilities.ICapabilityProvider initCapabilities(ItemStack stack, net.minecraft.nbt.CompoundTag tag) {
        return UpgradePlatform.radiationProvider(stack);
    }

    @Override
    public String getArmorTexture(ItemStack stack, net.minecraft.world.entity.Entity entity, EquipmentSlot slot, String layer) {
        var gear = SoulTools.gear(stack);
        if (gear == null) return null;
        return "soultech:textures/models/armor/" + gear.material() + "_layer_" + (slot == EquipmentSlot.LEGS ? 2 : 1) + ".png";
    }
""" if forge else "" if modern else """
    @Override
    public net.minecraft.world.item.component.ItemAttributeModifiers getDefaultAttributeModifiers() {
        return net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY;
    }

    static Holder<ArmorMaterial> renderMaterial(ItemStack stack, Holder<ArmorMaterial> fallback) {
        var gear = SoulTools.gear(stack);
        if (gear == null || !gear.armor()) return fallback;
        var vanilla = ((ArmorItem) enchantmentReference(stack).getItem()).getMaterial().value();
        return Holder.direct(new ArmorMaterial(vanilla.defense(), vanilla.enchantmentValue(), vanilla.equipSound(),
                vanilla.repairIngredient(), java.util.List.of(new ArmorMaterial.Layer(Platform.key(gear.material()))),
                vanilla.toughness(), vanilla.knockbackResistance()));
    }
"""
    old_enchant = """
    @Override
    public boolean isEnchantable(ItemStack stack) {
        return SoulTools.gear(stack) != null;
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        var reference = enchantmentReference(stack);
        return reference.getItem().getEnchantmentValue(reference);
    }
"""
    flight = """
    @Override
    public boolean canElytraFly(ItemStack stack, LivingEntity entity) {
        GearState state = SoulTools.state(stack);
        return state.gear != null && state.gear.armor() && state.powered() && state.has("flight") && (!state.soul("flight") || entity instanceof net.minecraft.world.entity.player.Player player && !UpgradeEffects.enabled(player, "flight_mode", true));
    }

    @Override
    public boolean elytraFlightTick(ItemStack stack, LivingEntity entity, int flightTicks) {
        return canElytraFly(stack, entity);
    }

    @Override
    public boolean makesPiglinsNeutral(ItemStack stack, LivingEntity entity) {
        return SoulTools.state(stack).powered() && SoulTools.state(stack).has("gilded");
    }
""" if not modern else ""
    forge_enchant = """
    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack, net.minecraft.world.item.enchantment.Enchantment enchantment) {
        return enchantment.canEnchant(enchantmentReference(stack));
    }

    @Override
    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        ItemStack reference = enchantmentReference(stack);
        return !reference.isEmpty() && net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(book)
                .keySet().stream().allMatch(enchantment -> enchantment.canEnchant(reference));
    }
"""
    neo_enchant = """
    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return enchantment.value().isSupportedItem(enchantmentReference(stack));
    }

    @Override
    public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
        return enchantment.value().isPrimaryItem(enchantmentReference(stack));
    }
"""
    modern_components = """
        ItemStack reference = enchantmentReference(stack);
        stack.set(DataComponents.ENCHANTABLE, reference.get(DataComponents.ENCHANTABLE));
        var state = SoulTools.state(stack);
        if (gear != null && gear.armor() && state.powered() && state.has("flight") && !state.soul("flight"))
            stack.set(DataComponents.GLIDER, net.minecraft.util.Unit.INSTANCE);
        else stack.remove(DataComponents.GLIDER);
        if (gear == null || !gear.armor()) {
            stack.remove(DataComponents.EQUIPPABLE);
            return;
        }
        var vanilla = reference.get(DataComponents.EQUIPPABLE);
        stack.set(DataComponents.EQUIPPABLE, net.minecraft.world.item.equipment.Equippable.builder(slot(gear))
                .setEquipSound(vanilla.equipSound())
                .setAsset(net.minecraft.resources.ResourceKey.create(net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID,
                        Platform.key(state.visualFrame().material()))).build());
"""
    attrs_forge = """
        if (slot(gear) != event.getSlotType()) return;
        if (gear.armor()) {
            var part = AddonRegistry.part(SoulTools.state(event.getItemStack()).frameVariant);
            var stats = part == null ? java.util.Map.<String, Double>of() : part.stats();
            enchantmentReference(event.getItemStack()).getAttributeModifiers(slot(gear)).forEach((attribute, modifier) -> {
                if (!(attribute == Attributes.ARMOR && stats.containsKey("armor_defense"))
                        && !(attribute == Attributes.ARMOR_TOUGHNESS && stats.containsKey("armor_toughness"))
                        && !(attribute == Attributes.KNOCKBACK_RESISTANCE && stats.containsKey("knockback_resistance"))) event.addModifier(attribute, modifier);
            });
            for (var stat : stats.entrySet()) {
                var attribute = switch (stat.getKey()) {
                    case "armor_defense" -> Attributes.ARMOR;
                    case "armor_toughness" -> Attributes.ARMOR_TOUGHNESS;
                    default -> Attributes.KNOCKBACK_RESISTANCE;
                };
                var id = java.util.UUID.nameUUIDFromBytes(("soultech:" + slot(gear).getName() + stat.getKey()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                event.addModifier(attribute, new AttributeModifier(id, "Addon armor", stat.getValue(), AttributeModifier.Operation.ADDITION));
            }
        } else if (!gear.drill()) {
            event.addModifier(Attributes.ATTACK_SPEED, new AttributeModifier(
                    java.util.UUID.fromString("FA233E1C-4180-4865-B01B-BCCE9785ACA3"), "Weapon speed",
                    SoulTools.weaponSpeed(SoulTools.state(event.getItemStack()), null) - 4, AttributeModifier.Operation.ADDITION));
            event.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                    java.util.UUID.fromString("CB3F55D3-645C-4F38-A497-9C13A33DB5CF"), "Weapon modifier",
                    SoulTools.damage(SoulTools.state(event.getItemStack())) - 1, AttributeModifier.Operation.ADDITION));
        }
"""
    attrs_neo = """
        var group = EquipmentSlotGroup.bySlot(slot(gear));
        if (gear.armor()) {
            var part = AddonRegistry.part(SoulTools.state(event.getItemStack()).frameVariant);
            var stats = part == null ? java.util.Map.<String, Double>of() : part.stats();
            enchantmentReference(event.getItemStack()).forEachModifier(slot(gear), (attribute, modifier) -> {
                if (!(attribute == Attributes.ARMOR && stats.containsKey("armor_defense"))
                        && !(attribute == Attributes.ARMOR_TOUGHNESS && stats.containsKey("armor_toughness"))
                        && !(attribute == Attributes.KNOCKBACK_RESISTANCE && stats.containsKey("knockback_resistance"))) event.addModifier(attribute, modifier, group);
            });
            for (var stat : stats.entrySet()) {
                var attribute = switch (stat.getKey()) {
                    case "armor_defense" -> Attributes.ARMOR;
                    case "armor_toughness" -> Attributes.ARMOR_TOUGHNESS;
                    default -> Attributes.KNOCKBACK_RESISTANCE;
                };
                event.addModifier(attribute, new AttributeModifier(Platform.key("addon_" + slot(gear).getName() + "_" + stat.getKey()),
                        stat.getValue(), AttributeModifier.Operation.ADD_VALUE), group);
            }
        } else if (!gear.drill()) {
            event.addModifier(Attributes.ATTACK_SPEED, new AttributeModifier(
                    @SPEED_BASE@, SoulTools.weaponSpeed(SoulTools.state(event.getItemStack()), null) - 4,
                    AttributeModifier.Operation.ADD_VALUE), group);
            event.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                    @BASE@, SoulTools.damage(SoulTools.state(event.getItemStack())) - 1,
                    AttributeModifier.Operation.ADD_VALUE), group);
        }
""".replace("@SPEED_BASE@", 'Item.BASE_ATTACK_SPEED_ID' if modern else 'net.minecraft.resources.ResourceLocation.withDefaultNamespace("base_attack_speed")').replace("@BASE@", 'Item.BASE_ATTACK_DAMAGE_ID' if modern else 'net.minecraft.resources.ResourceLocation.withDefaultNamespace("base_attack_damage")')
    java("Equipment", shared | {
        "IMPORTS": "\n".join(imports),
        "ITEM_CLASS": "Item" if modern else "ArmorItem",
        "SUPER": (
            "properties" if modern else "ArmorMaterials.IRON, ArmorItem.Type.HELMET, properties"
        ),
        "HURT_TYPE": "void" if modern else "boolean",
        "HURT_RETURN": "" if modern else "return true;",
        "KEEP_ENCHANTMENTS": (
            """return net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(stack)
                .keySet().stream().allMatch(enchantment -> enchantment.canEnchant(reference));""" if forge else
            """return net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantmentsForCrafting(stack)
                .keySet().stream().allMatch(enchantment -> enchantment.value().isSupportedItem(reference));"""
        ),
        "ATTRIBUTES": attrs_forge if forge else attrs_neo,
        "ENABLE_GLIDER": """if (enabled && !stack.has(DataComponents.GLIDER)) stack.set(DataComponents.GLIDER, net.minecraft.util.Unit.INSTANCE);
        if (!enabled && stack.has(DataComponents.GLIDER)) stack.remove(DataComponents.GLIDER);""" if modern else "",
        "COMPONENTS": modern_components if modern else "",
        "ENCHANTMENTS": (old_enchant if not modern else "") + (forge_enchant if forge else neo_enchant),
        "EXTRA": early + extra + flight,
    })
