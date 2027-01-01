package net.gasharaujo.soultech.compat;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.Mixins;
import org.spongepowered.asm.mixin.extensibility.IMixinConfig;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinErrorHandler;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

public final class IntegrationPlugin implements IMixinConfigPlugin, IMixinErrorHandler {
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();
    private static final String PREFIX = "net.gasharaujo.soultech.mixin.";
    private static final String BOOK = "com.mowmaster.bibliomania.Blocks.MobBook.MobBookActions";
    private static final String PLAYER = "Lnet/minecraft/world/entity/player/Player;";
    private static final String LEVEL = "Lnet/minecraft/server/level/ServerLevel;";
    private static final String KILL = "(" + LEVEL + "Lnet/minecraft/world/entity/Entity;Z"
            + "Lnet/minecraft/world/damagesource/DamageSource;" + PLAYER + "Lnet/minecraft/world/phys/Vec3;Z";

    public static boolean failed(String id) { return FAILED.contains(id); }
    public static Set<String> failures() { return Set.copyOf(FAILED); }

    private static String integration(String name) {
        if (name.startsWith(PREFIX + "Bibliomania")) return "bibliomania";
        if (name.equals(PREFIX + "BetterCombatMixin")) return "bettercombat";
        return null;
    }

    @Override public void onLoad(String pkg) {
        Mixins.registerErrorHandlerClass(IntegrationPlugin.class.getName());
    }

    private static boolean has(ClassNode node, String name, String desc) {
        return node.methods.stream().anyMatch(method -> method.name.equals(name)
                && method.desc.equals(desc) && (method.access & org.objectweb.asm.Opcodes.ACC_STATIC) != 0);
    }

    @Override public boolean shouldApplyMixin(String target, String mixin) {
        String id = integration(mixin);
        if (id == null) return true;
        if (failed(id)) return false;
        try {
            var provider = MixinService.getService().getBytecodeProvider();
            var node = provider.getClassNode(target, true);
            if (mixin.endsWith("BibliomaniaHarvestMixin"))
                return has(node, "harvest", "(" + LEVEL + "Lnet/minecraft/core/BlockPos;" + PLAYER + ")V");
            if (id.equals("bettercombat")) {
                if (has(node, "getAttributes", "(Lnet/minecraft/world/item/ItemStack;)Lnet/bettercombat/api/WeaponAttributes;"))
                    return true;
            } else {
                // Validate both book targets before applying either half of the integration.
                var actions = target.equals(BOOK) ? node : provider.getClassNode(BOOK, true);
                var essence = target.equals(BOOK) ? provider.getClassNode(
                        "com.mowmaster.bibliomania.Blocks.EssenceBook.EssenceBookBlock", true) : node;
                boolean legacy = has(actions, "killOne", KILL + ")Z");
                boolean current = has(actions, "killOne", KILL + "L" + BOOK.replace('.', '/') + "$Collected;)Z");
                if (legacy != current && has(actions, "isKillWeapon", "(Lnet/minecraft/world/item/ItemStack;)Z")
                        && has(essence, "killAction", "(" + LEVEL + "Lnet/minecraft/core/BlockPos;" + PLAYER + ")V")) {
                    return mixin.endsWith("EssenceMixin") || legacy == mixin.endsWith("LegacyMixin");
                }
            }
            disable(id, new IllegalStateException("Unsupported method signature in " + target));
        } catch (Exception | LinkageError failure) {
            disable(id, failure);
        }
        return false;
    }

    private static void disable(String id, Throwable failure) {
        if (FAILED.add(id)) com.mojang.logging.LogUtils.getLogger().warn("Soul Tools disabled integration " + id, failure);
    }

    private ErrorAction handle(Throwable failure, IMixinInfo mixin, ErrorAction action) {
        String id = mixin == null ? null : integration(mixin.getClassName());
        if (id == null) return action;
        disable(id, failure);
        return ErrorAction.WARN;
    }

    @Override public ErrorAction onPrepareError(IMixinConfig config, Throwable failure, IMixinInfo mixin, ErrorAction action) {
        return handle(failure, mixin, action);
    }

    @Override public ErrorAction onApplyError(String target, Throwable failure, IMixinInfo mixin, ErrorAction action) {
        return handle(failure, mixin, action);
    }

    @Override public String getRefMapperConfig() { return null; }
    @Override public List<String> getMixins() { return null; }
    @Override public void acceptTargets(Set<String> own, Set<String> other) {}
    @Override public void preApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
}
