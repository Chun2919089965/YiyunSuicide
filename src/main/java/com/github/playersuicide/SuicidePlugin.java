package com.github.playersuicide;

import com.github.playersuicide.api.SuicideAudit;
import org.bstats.bukkit.Metrics;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

public final class SuicidePlugin extends JavaPlugin {
    private final AtomicBoolean reloading = new AtomicBoolean();
    private final Tasks tasks = new Tasks(this);
    private volatile Settings settings;
    private Metrics metrics;

    @Override
    public void onEnable() {
        if (Bukkit.getMinecraftVersion().matches("1\\.20(\\.0)?")) {
            throw new IllegalStateException("Paper or Folia 1.20.1+ required");
        }
        try {
            for (String name : Settings.FILES) {
                if (!new File(getDataFolder(), name).exists()) saveResource(name, false);
            }
            settings = Settings.load(getDataFolder().toPath());
        } catch (Exception error) {
            throw new IllegalStateException("Cannot load YiyunSuicide configuration", error);
        }
        Preferences preferences = new Preferences(this);
        EffectPlayer effects = new EffectPlayer(tasks);
        SuicideService service = new SuicideService(tasks, preferences, effects);
        SuicideCommand command = new SuicideCommand(this, tasks, service, preferences, effects);
        PluginCommand killme = Objects.requireNonNull(getCommand("killme"));
        killme.setExecutor(command);
        killme.setTabCompleter(command);
        getServer().getPluginManager().registerEvents(service, this);
        getServer().getServicesManager().register(SuicideAudit.class, service::identify, this, ServicePriority.Normal);
        Bukkit.getAsyncScheduler().runAtFixedRate(this, task -> command.prune(), 60, 60, TimeUnit.SECONDS);
        if (settings.metrics()) metrics = new Metrics(this, 29976);
    }

    Settings settings() {
        return settings;
    }

    void reload(CommandSender sender) {
        if (!reloading.compareAndSet(false, true)) {
            settings.tell(sender, "reload-busy");
            return;
        }
        Bukkit.getAsyncScheduler().runNow(this, task -> {
            String result;
            try {
                Settings replacement = Settings.load(getDataFolder().toPath());
                settings = replacement;
                result = "reload-success";
            } catch (Exception error) {
                getLogger().log(Level.WARNING, "Reload failed, previous settings retained", error);
                result = "reload-failed";
            } finally {
                reloading.set(false);
            }
            String key = result;
            if (isEnabled()) tasks.reply(sender, () -> settings.tell(sender, key));
        });
    }

    @Override
    public void onDisable() {
        getServer().getServicesManager().unregisterAll(this);
        if (metrics != null) metrics.shutdown();
        Bukkit.getAsyncScheduler().cancelTasks(this);
        Bukkit.getGlobalRegionScheduler().cancelTasks(this);
    }
}
