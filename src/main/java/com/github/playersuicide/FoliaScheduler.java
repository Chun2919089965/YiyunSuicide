package com.github.playersuicide;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Method;
import java.util.function.Consumer;
import java.util.logging.Level;

public final class FoliaScheduler {

    private static final boolean IS_FOLIA;
    private static final Method GS_RUN;
    private static final Object GS_INSTANCE;

    static {
        boolean folia = false;
        Method run = null;
        Object instance = null;
        try {
            Method getter = Bukkit.class.getMethod("getGlobalRegionScheduler");
            instance = getter.invoke(null);
            Class<?> gsClass = Class.forName(
                "io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler"
            );
            for (Method method : gsClass.getMethods()) {
                Class<?>[] parameterTypes = method.getParameterTypes();
                if (method.getName().equals("run")
                    && parameterTypes.length == 2
                    && Plugin.class.isAssignableFrom(parameterTypes[0])
                    && Consumer.class.isAssignableFrom(parameterTypes[1])) {
                    run = method;
                    break;
                }
            }
            folia = (instance != null && run != null);
        } catch (ReflectiveOperationException ignored) {
        }
        IS_FOLIA = folia;
        GS_INSTANCE = instance;
        GS_RUN = run;
    }

    private FoliaScheduler() {
    }

    public static boolean isFolia() {
        return IS_FOLIA;
    }

    @SuppressWarnings("unchecked")
    public static boolean runGlobalTask(@NotNull Plugin plugin, @NotNull Runnable task) {
        if (IS_FOLIA) {
            try {
                GS_RUN.invoke(GS_INSTANCE, plugin, (Consumer<Object>) scheduledTask -> task.run());
                return true;
            } catch (ReflectiveOperationException e) {
                plugin.getLogger().log(Level.WARNING, "[YiyunSuicide] Failed to schedule Folia global task.", e);
                return false;
            }
        }
        return runBukkitTask(plugin, task);
    }

    @SuppressWarnings("unchecked")
    public static boolean runEntityTask(@NotNull Plugin plugin, @NotNull Entity entity,
                                        @NotNull Runnable task) {
        if (IS_FOLIA) {
            try {
                Method getScheduler = entity.getClass().getMethod("getScheduler");
                Object scheduler = getScheduler.invoke(entity);
                Method run = scheduler.getClass().getMethod("run",
                    Plugin.class, Consumer.class, Runnable.class);
                Object scheduledTask = run.invoke(scheduler, plugin, (Consumer<Object>) ignored -> task.run(), null);
                return scheduledTask != null;
            } catch (ReflectiveOperationException e) {
                plugin.getLogger().log(Level.WARNING, "[YiyunSuicide] Failed to schedule Folia entity task.", e);
                return false;
            }
        }
        return runBukkitTask(plugin, task);
    }

    private static boolean runBukkitTask(@NotNull Plugin plugin, @NotNull Runnable task) {
        if (Bukkit.isPrimaryThread()) {
            task.run();
            return true;
        }
        Bukkit.getScheduler().runTask(plugin, task);
        return true;
    }
}
