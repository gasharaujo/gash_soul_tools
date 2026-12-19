package net.gasharaujo.soultech;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Proxy;
import java.util.List;
import net.minecraft.world.level.block.state.BlockState;

final class ReadingGlasses {
    static void register() {
        try {
            String prefix = "com.mowmaster.mowlib.reading.";
            var registry = Class.forName(prefix + "ReadingRegistry");
            var reader = Class.forName(prefix + "ReadingRegistry$BlockReader");
            var state = Class.forName(prefix + "ReadingContext").getMethod("state");
            var paper = Class.forName(prefix + "ReadingPaper").getMethod("of", List.class);
            Object provider = Proxy.newProxyInstance(reader.getClassLoader(), new Class<?>[] {reader},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "read" -> {
                            var lines = WorkstationInfo.lines((BlockState) state.invoke(args[0]));
                            yield lines.isEmpty() ? null : paper.invoke(null, lines);
                        }
                        case "equals" -> proxy == args[0];
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "toString" -> "Soul Tools Workstations";
                        default -> null;
                    });
            registry.getMethod("addBlockReader", reader).invoke(null, provider);
            LogUtils.getLogger().info("Soul Tools registered its Bibliomania Reading Glasses provider");
        } catch (ReflectiveOperationException | LinkageError failure) {
            LogUtils.getLogger().warn("Unable to register the Soul Tools Reading Glasses provider", failure);
        }
    }

    private ReadingGlasses() {}
}
