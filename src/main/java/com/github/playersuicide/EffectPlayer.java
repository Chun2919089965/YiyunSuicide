package com.github.playersuicide;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

final class EffectPlayer {
    private final Tasks tasks;
    private final AtomicInteger active = new AtomicInteger();

    EffectPlayer(Tasks tasks) {
        this.tasks = tasks;
    }

    boolean play(Effect effect, Location origin, Settings.Effects settings, Player previewer) {
        if (active.incrementAndGet() > settings.maxActive()) {
            active.decrementAndGet();
            return false;
        }
        List<Effect.Frame> frames = effect.frames();
        try {
            Bukkit.getGlobalRegionScheduler().runDelayed(tasks.plugin(), task -> active.decrementAndGet(),
                    frames.get(frames.size() - 1).tick() + 2L);
        } catch (RuntimeException error) {
            active.decrementAndGet();
            throw error;
        }
        if (previewer != null) {
            show(previewer, origin, settings, frames, 0, true);
            return true;
        }
        if (settings.lightning() && settings.sound()) {
            for (Effect.Frame frame : frames) {
                for (Emission action : frame.actions()) {
                    if (action instanceof Emission.Lightning) strike(origin, frame.tick());
                }
            }
        }
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            tasks.guarded("Effect dispatch failed", () -> tasks.entity(viewer,
                    () -> show(viewer, origin, settings, frames, 0, !settings.sound())));
        }
        return true;
    }

    private void strike(Location origin, int delay) {
        Runnable action = () -> tasks.guarded("Visual lightning failed", () -> {
            var world = origin.getWorld();
            if (world.isChunkLoaded(origin.getBlockX() >> 4, origin.getBlockZ() >> 4)) {
                world.strikeLightningEffect(origin);
            }
        });
        var scheduler = Bukkit.getRegionScheduler();
        if (delay > 0) scheduler.runDelayed(tasks.plugin(), origin, task -> action.run(), delay);
        else scheduler.execute(tasks.plugin(), origin, action);
    }

    private void show(Player viewer, Location origin, Settings.Effects settings, List<Effect.Frame> frames,
                      int index, boolean simulateLightning) {
        if (!viewer.isOnline() || viewer.getWorld() != origin.getWorld()
                || viewer.getLocation().distanceSquared(origin) > settings.distance() * settings.distance()) return;
        Effect.Frame frame = frames.get(index);
        int delay = frame.tick() - (index == 0 ? 0 : frames.get(index - 1).tick());
        Runnable render = () -> tasks.guarded("Effect frame failed", () -> {
            if (viewer.getWorld() != origin.getWorld()
                    || viewer.getLocation().distanceSquared(origin) > settings.distance() * settings.distance()) return;
            for (Emission action : frame.actions()) action.play(viewer, origin, settings, simulateLightning);
            if (index + 1 < frames.size()) show(viewer, origin, settings, frames, index + 1, simulateLightning);
        });
        if (delay == 0) render.run();
        else viewer.getScheduler().execute(tasks.plugin(), render, null, delay);
    }
}
