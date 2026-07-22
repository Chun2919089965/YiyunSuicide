package com.github.playersuicide;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class SuicideCommand implements CommandExecutor, TabCompleter, Listener {

    @NotNull
    private final JavaPlugin plugin;

    @NotNull
    private final ConfigManager configManager;

    @NotNull
    private final SuicideService suicideService;

    public SuicideCommand(@NotNull JavaPlugin plugin, @NotNull ConfigManager configManager,
                          @NotNull DefaultYiyunSuicideApi suicideApi) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.suicideService = new SuicideService(plugin, configManager, suicideApi);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("yiyunsuicide.reload")) {
                sender.sendMessage(configManager.getNoPermissionReloadMessage());
                return true;
            }
            configManager.reloadConfig();
            sender.sendMessage(configManager.getReloadSuccessMessage());
            return true;
        }

        if (!(sender instanceof Player)) {
            sender.sendMessage(configManager.getPlayerOnlyMessage());
            return true;
        }

        Player player = (Player) sender;
        boolean scheduled = FoliaScheduler.runEntityTask(
                plugin, player, () -> suicideService.handleSuicide(player, label));
        if (!scheduled) {
            player.sendMessage(configManager.getSchedulerErrorMessage());
        }
        return true;
    }

    @NotNull
    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && sender.hasPermission("yiyunsuicide.reload")) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            if ("reload".startsWith(prefix)) {
                return Collections.singletonList("reload");
            }
        }
        return Collections.emptyList();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(@NotNull PlayerDeathEvent event) {
        suicideService.handlePlayerDeath(event);
    }
}
