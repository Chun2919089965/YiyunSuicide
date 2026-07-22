package com.github.playersuicide;

import com.github.playersuicide.api.SuicideContext;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class SuicideService {

    @NotNull
    private final Plugin plugin;

    @NotNull
    private final ConfigManager configManager;

    @NotNull
    private final DefaultYiyunSuicideApi suicideApi;

    @NotNull
    private final Map<UUID, Long> cooldownMap = new ConcurrentHashMap<>();

    @NotNull
    private final Set<UUID> suicideFlags = ConcurrentHashMap.newKeySet();

    public SuicideService(@NotNull Plugin plugin, @NotNull ConfigManager configManager,
                          @NotNull DefaultYiyunSuicideApi suicideApi) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.suicideApi = suicideApi;
    }

    public void handleSuicide(@NotNull Player player, @NotNull String commandLabel) {
        if (!player.isOnline() || player.isDead()) {
            return;
        }

        if (!player.hasPermission("yiyunsuicide.killme")) {
            player.sendMessage(configManager.getNoPermissionMessage());
            return;
        }

        if (!player.hasPermission("yiyunsuicide.bypass.world") && isWorldDenied(player.getWorld().getName())) {
            player.sendMessage(configManager.getWorldDeniedMessage());
            return;
        }

        UUID playerId = player.getUniqueId();
        boolean cooldownMarked = false;
        if (!player.hasPermission("yiyunsuicide.bypass") && configManager.isCooldownEnabled()) {
            if (!checkAndMarkCooldown(player)) {
                return;
            }
            cooldownMarked = true;
        }

        if (!executeSuicide(player, commandLabel) && cooldownMarked) {
            cooldownMap.remove(playerId);
        }
    }

    public void handlePlayerDeath(@NotNull PlayerDeathEvent event) {
        if (suicideFlags.remove(event.getEntity().getUniqueId())) {
            event.setDeathMessage(null);
        }
    }

    private boolean executeSuicide(@NotNull Player player, @NotNull String commandLabel) {
        UUID playerId = player.getUniqueId();
        suicideFlags.add(playerId);
        SuicideContext context = null;
        try {
            context = suicideApi.begin(playerId, commandLabel, System.currentTimeMillis());
            setSuicideDamageCause(player);
            player.setHealth(0.0D);

            String formattedMsg = configManager.getBroadcastMessage().replace("{player}", player.getName());
            if (!FoliaScheduler.runGlobalTask(plugin, () -> Bukkit.broadcastMessage(formattedMsg))) {
                plugin.getLogger().warning("[YiyunSuicide] Failed to schedule suicide broadcast.");
            }
            return true;
        } catch (RuntimeException e) {
            suicideFlags.remove(playerId);
            plugin.getLogger().log(Level.WARNING, "[YiyunSuicide] Failed to execute suicide for " + player.getName(), e);
            return false;
        } finally {
            suicideApi.end(context);
        }
    }

    private void setSuicideDamageCause(@NotNull Player player) {
        double damage = Math.max(1.0D, player.getHealth());
        player.setLastDamageCause(new EntityDamageEvent(player, EntityDamageEvent.DamageCause.SUICIDE, damage));
    }

    private boolean checkAndMarkCooldown(@NotNull Player player) {
        long cooldownMillis = configManager.getCooldownSeconds() * 1000L;
        if (cooldownMillis <= 0L) {
            return true;
        }

        UUID playerId = player.getUniqueId();
        long currentTime = System.currentTimeMillis();
        Long lastUsage = cooldownMap.get(playerId);
        if (lastUsage != null) {
            long remaining = cooldownMillis - (currentTime - lastUsage);
            if (remaining > 0L) {
                long seconds = (remaining + 999L) / 1000L;
                String formattedMsg = configManager.getCooldownMessage().replace("{seconds}", String.valueOf(seconds));
                player.sendMessage(formattedMsg);
                return false;
            }
        }

        cooldownMap.put(playerId, currentTime);
        return true;
    }

    private boolean isWorldDenied(@NotNull String worldName) {
        if (configManager.isWorldBlacklistEnabled() && configManager.getWorldBlacklist().contains(worldName)) {
            return true;
        }

        return configManager.isWorldWhitelistEnabled() && !configManager.getWorldWhitelist().contains(worldName);
    }
}
