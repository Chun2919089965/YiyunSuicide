package com.github.playersuicide;

import org.bstats.bukkit.Metrics;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

public class SuicidePlugin extends JavaPlugin {

    private ConfigManager configManager;

    @Override
    public void onEnable() {
        configManager = new ConfigManager(this);

        PluginCommand killmeCommand = getCommand("killme");
        if (killmeCommand == null) {
            getLogger().severe("Command 'killme' is missing from plugin.yml. Disabling plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        SuicideCommand command = new SuicideCommand(this, configManager);
        killmeCommand.setExecutor(command);
        killmeCommand.setTabCompleter(command);
        getServer().getPluginManager().registerEvents(command, this);

        if (configManager.isMetricsEnabled()) {
            int pluginId = 29976;
            new Metrics(this, pluginId);
        }

        if (FoliaScheduler.isFolia()) {
            getLogger().info("Folia scheduler detected; entity-safe suicide execution enabled.");
        }
    }

    @Override
    public void onDisable() {
        if (configManager != null) {
            configManager.saveConfig();
        }
    }

    @NotNull
    public ConfigManager getConfigManager() {
        if (configManager == null) {
            throw new IllegalStateException("ConfigManager is not initialized yet.");
        }
        return configManager;
    }
}
