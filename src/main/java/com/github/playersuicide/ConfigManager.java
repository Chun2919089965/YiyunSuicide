package com.github.playersuicide;

import org.bukkit.ChatColor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class ConfigManager {

    @NotNull
    private final JavaPlugin plugin;

    @NotNull
    private final File configFile;

    @NotNull
    private FileConfiguration config;

    @NotNull
    private YamlConfiguration defaultConfig;

    @NotNull
    private Set<String> worldBlacklist = Collections.emptySet();

    @NotNull
    private Set<String> worldWhitelist = Collections.emptySet();

    private boolean worldBlacklistEnabled;
    private boolean worldWhitelistEnabled;
    private boolean cooldownEnabled;
    private long cooldownSeconds;
    private boolean metricsEnabled;

    @NotNull
    private String broadcastMessage;
    @NotNull
    private String worldDeniedMessage;
    @NotNull
    private String cooldownMessage;
    @NotNull
    private String noPermissionMessage;
    @NotNull
    private String noPermissionReloadMessage;
    @NotNull
    private String playerOnlyMessage;
    @NotNull
    private String reloadSuccessMessage;
    @NotNull
    private String schedulerErrorMessage;

    public ConfigManager(@NotNull JavaPlugin plugin) {
        this.plugin = plugin;
        this.configFile = new File(plugin.getDataFolder(), "config.yml");
        loadDefaultConfig();
        initializeConfig();
    }

    private void loadDefaultConfig() {
        try (InputStream stream = plugin.getResource("config.yml")) {
            if (stream != null) {
                defaultConfig = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(stream, StandardCharsets.UTF_8)
                );
            } else {
                defaultConfig = new YamlConfiguration();
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to load bundled config.yml: " + e.getMessage());
            defaultConfig = new YamlConfiguration();
        }
    }

    private void initializeConfig() {
        if (!configFile.exists()) {
            plugin.saveDefaultConfig();
        }
        reloadConfig();
    }

    public void reloadConfig() {
        try (InputStreamReader reader = new InputStreamReader(
            new FileInputStream(configFile), StandardCharsets.UTF_8)) {
            config = YamlConfiguration.loadConfiguration(reader);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to load config.yml: " + e.getMessage());
            config = new YamlConfiguration();
        }

        config.setDefaults(defaultConfig);
        config.options().copyDefaults(true);
        loadCachedValues();
    }

    private void loadCachedValues() {
        worldBlacklistEnabled = config.getBoolean("enable-blacklist", true);
        worldWhitelistEnabled = config.getBoolean("enable-whitelist", false);
        cooldownEnabled = config.getBoolean("enable-cooldown", true);
        cooldownSeconds = Math.max(0L, config.getLong("cooldown-seconds", 10L));
        metricsEnabled = config.getBoolean("enable-metrics", true);

        worldBlacklist = Collections.unmodifiableSet(new HashSet<>(config.getStringList("world-blacklist")));
        worldWhitelist = Collections.unmodifiableSet(new HashSet<>(config.getStringList("world-whitelist")));

        broadcastMessage = colorize(config.getString("broadcast-message",
            "&c&l☠ &7 玩家 &e&l{player} &7 选择了结束自己的生命 &c&l☠"));
        worldDeniedMessage = colorize(config.getString("world-denied-message",
            "&c 此世界不允许使用自杀功能！"));
        cooldownMessage = colorize(config.getString("cooldown-message",
            "&c 自杀冷却中，请等待 &e{seconds} &c 秒"));
        noPermissionMessage = colorize(config.getString("no-permission-message",
            "&c 你没有权限使用此命令！"));
        noPermissionReloadMessage = colorize(config.getString("no-permission-reload-message",
            "&c 你没有权限执行此命令！"));
        playerOnlyMessage = colorize(config.getString("player-only-message",
            "&c 此命令只能由玩家执行！"));
        reloadSuccessMessage = colorize(config.getString("reload-success-message",
            "&a&l✓ 配置文件已重新加载！"));
        schedulerErrorMessage = colorize(config.getString("scheduler-error-message",
            "&c 当前服务器线程调度异常，无法执行命令，请查看后台日志。"));
    }

    @NotNull
    private String colorize(@NotNull String message) {
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    public void saveConfig() {
        try {
            config.save(configFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save config.yml: " + e.getMessage());
        }
    }

    @NotNull
    public Set<String> getWorldBlacklist() {
        return worldBlacklist;
    }

    public boolean isWorldBlacklistEnabled() {
        return worldBlacklistEnabled;
    }

    @NotNull
    public Set<String> getWorldWhitelist() {
        return worldWhitelist;
    }

    public boolean isWorldWhitelistEnabled() {
        return worldWhitelistEnabled;
    }

    public boolean isCooldownEnabled() {
        return cooldownEnabled;
    }

    public long getCooldownSeconds() {
        return cooldownSeconds;
    }

    @NotNull
    public String getBroadcastMessage() {
        return broadcastMessage;
    }

    @NotNull
    public String getWorldDeniedMessage() {
        return worldDeniedMessage;
    }

    @NotNull
    public String getCooldownMessage() {
        return cooldownMessage;
    }

    @NotNull
    public String getNoPermissionMessage() {
        return noPermissionMessage;
    }

    @NotNull
    public String getNoPermissionReloadMessage() {
        return noPermissionReloadMessage;
    }

    @NotNull
    public String getPlayerOnlyMessage() {
        return playerOnlyMessage;
    }

    @NotNull
    public String getReloadSuccessMessage() {
        return reloadSuccessMessage;
    }

    @NotNull
    public String getSchedulerErrorMessage() {
        return schedulerErrorMessage;
    }

    public boolean isMetricsEnabled() {
        return metricsEnabled;
    }
}
