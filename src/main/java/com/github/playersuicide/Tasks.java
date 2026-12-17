package com.github.playersuicide;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.logging.Level;

record Tasks(Plugin plugin) {
    boolean entity(Player player, Runnable action) {
        if (Bukkit.isOwnedByCurrentRegion(player)) {
            action.run();
            return true;
        }
        return player.getScheduler().execute(plugin, action, null, 1L);
    }

    void reply(CommandSender sender, Runnable action) {
        if (sender instanceof Player player) entity(player, action);
        else Bukkit.getGlobalRegionScheduler().execute(plugin, action);
    }

    void guarded(String operation, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException error) {
            plugin.getLogger().log(Level.WARNING, operation, error);
        }
    }
}
