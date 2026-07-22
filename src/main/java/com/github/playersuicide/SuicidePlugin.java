package com.github.playersuicide;

import com.github.playersuicide.api.YiyunSuicideApi;
import org.bstats.bukkit.Metrics;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.ServicePriority;
import org.jetbrains.annotations.NotNull;

public class SuicidePlugin extends JavaPlugin {

    private ConfigManager configManager;
    private DefaultYiyunSuicideApi suicideApi;

    @Override
    public void onEnable() {
        configManager = new ConfigManager(this);
        suicideApi = new DefaultYiyunSuicideApi();
        getServer().getServicesManager().register(
                YiyunSuicideApi.class, suicideApi, this, ServicePriority.Normal);

        PluginCommand killmeCommand = getCommand("killme");
        if (killmeCommand == null) {
            getLogger().severe("Command 'killme' is missing from plugin.yml. Disabling plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        SuicideCommand command = new SuicideCommand(this, configManager, suicideApi);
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
        if (suicideApi != null) {
            getServer().getServicesManager().unregister(YiyunSuicideApi.class, suicideApi);
            suicideApi.clear();
            suicideApi = null;
        }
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
