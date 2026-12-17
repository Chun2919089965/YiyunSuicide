package com.github.playersuicide;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

record BroadcastService(Tasks tasks) {
    void announce(Player source, Location origin, Settings settings, Effect effect) {
        Settings.Broadcast broadcast = settings.broadcast();
        if (!broadcast.enabled()) return;
        List<String> choices = effect == null || effect.messages().isEmpty() ? broadcast.messages() : effect.messages();
        if (choices.isEmpty()) return;
        String template = choices.get(ThreadLocalRandom.current().nextInt(choices.size()));
        if (template.isBlank()) return;
        Component message = Text.render(template, Map.of(
                "player", Component.text(source.getName()), "displayname", source.displayName(),
                "world", Component.text(origin.getWorld().getName()),
                "x", Component.text(origin.getBlockX()), "y", Component.text(origin.getBlockY()),
                "z", Component.text(origin.getBlockZ()),
                "effect", Component.text(effect == null ? "off" : effect.id()),
                "effect_name", effect == null ? Component.empty() : effect.name()));
        if (broadcast.console()) tasks.guarded("Console broadcast failed", () -> Bukkit.getConsoleSender().sendMessage(message));
        if (broadcast.includeSelf()) tasks.guarded("Self broadcast failed", () -> source.sendMessage(message));
        if (broadcast.scope() == Settings.Scope.SELF) return;
        for (Player recipient : Bukkit.getOnlinePlayers()) {
            if (recipient == source) continue;
            tasks.guarded("Broadcast dispatch failed", () -> tasks.entity(recipient, () -> {
                if (recipient.isOnline() && matches(recipient, origin, broadcast)) {
                    recipient.sendMessage(message);
                    if (settings.debug()) tasks.plugin().getLogger().info("Broadcast sent to " + recipient.getName());
                }
            }));
        }
    }

    static boolean matches(Player recipient, Location origin, Settings.Broadcast broadcast) {
        return switch (broadcast.scope()) {
            case GLOBAL -> true;
            case WORLD -> recipient.getWorld() == origin.getWorld();
            case RANGE -> recipient.getWorld() == origin.getWorld()
                    && recipient.getLocation().distanceSquared(origin) <= broadcast.radius() * broadcast.radius();
            case SELF -> false;
        };
    }
}
