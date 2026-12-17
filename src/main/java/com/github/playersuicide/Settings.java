package com.github.playersuicide;

import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

record Settings(Set<String> blacklist, Set<String> whitelist, boolean whitelistEnabled, int cooldown,
                boolean metrics, boolean debug, Broadcast broadcast, Effects effects, Menu menu,
                Map<String, String> messages) {
    static final List<String> FILES = List.of("config.yml", "messages.yml", "menu.yml", "effects.yml");
    enum Scope { GLOBAL, WORLD, RANGE, SELF }
    enum Mode { FIXED, RANDOM }

    record Broadcast(boolean enabled, Scope scope, int radius, boolean includeSelf, boolean console,
                     boolean suppressVanilla, List<String> messages) {}

    record Effects(boolean enabled, Mode mode, String defaultId, Set<String> disabledWorlds, int distance,
                   boolean sound, boolean particles, boolean lightning, int maxActive, boolean preview,
                   int previewCooldown, boolean previewLocked, List<Effect> entries) {
        Effect find(String id) {
            return entries.stream().filter(effect -> effect.id().equals(id)).findFirst().orElse(null);
        }

        boolean allowed(String world) {
            return enabled && !disabledWorlds.contains(world);
        }
    }

    record Button(String text, String hover) {}
    record Menu(int pageSize, boolean showLocked, boolean unlockedFirst, List<String> header, String entry,
                String pagination, List<String> footer, Map<String, Button> buttons) {}

    boolean denied(String world) {
        return blacklist.contains(world) || (whitelistEnabled && !whitelist.contains(world));
    }

    void tell(CommandSender sender, String key) {
        Text.send(sender, messages.get(key), Map.of());
    }

    void tell(CommandSender sender, String key, String variable, Component value) {
        Text.send(sender, messages.get(key), Map.of(variable, value));
    }

    static Settings load(Path directory) throws IOException, InvalidConfigurationException {
        Values config = read(directory, "config.yml");
        Values messages = read(directory, "messages.yml");
        Values menu = read(directory, "menu.yml");
        Values definitions = read(directory, "effects.yml").section("effects");
        for (String section : List.of("broadcast", "effects", "preview")) {
            if (config.data().containsKey(section)) config.section(section);
        }
        Map<String, String> texts = new HashMap<>();
        for (String key : List.of("help", "usage", "world-denied", "cooldown", "no-permission",
                "no-permission-reload", "player-only", "reload-success", "reload-failed", "reload-busy",
                "scheduler-error", "death-failed", "unavailable", "locked", "selected", "preview", "busy")) {
            texts.put(key, config.text(key + "-message", messages.text(key, null)));
        }
        List<String> broadcasts = config.data().containsKey("broadcast-message")
                ? List.of(config.text("broadcast-message", null)) : messages.strings("broadcast", null);
        Broadcast broadcast = new Broadcast(config.flag("broadcast.enabled", true),
                config.choice("broadcast.scope", Scope.class, "GLOBAL"),
                config.integer("broadcast.radius", 64, 1, 4096), config.flag("broadcast.include-self", true),
                config.flag("broadcast.console", true), config.flag("broadcast.suppress-vanilla-message", true), broadcasts);
        return new Settings(config.flag("enable-blacklist", true) ? Set.copyOf(config.strings("world-blacklist",
                List.of("world_nether", "world_the_end", "creative_world"))) : Set.of(),
                Set.copyOf(config.strings("world-whitelist", List.of("world", "survival_world"))),
                config.flag("enable-whitelist", false), config.flag("enable-cooldown", true)
                ? config.integer("cooldown-seconds", 10, 0, 31536000) : 0,
                config.flag("enable-metrics", true), config.flag("debug", false), broadcast,
                loadEffects(config, definitions), loadMenu(menu), Map.copyOf(texts));
    }

    private static Values read(Path directory, String file) throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        try (var reader = Files.newBufferedReader(directory.resolve(file))) {
            yaml.load(reader);
        } catch (InvalidConfigurationException error) {
            throw new InvalidConfigurationException(file + ": " + error.getMessage(), error);
        }
        if (yaml.getKeys(false).isEmpty()) throw new IllegalArgumentException(file + " is empty");
        return new Values(file, yaml);
    }

    private static Effects loadEffects(Values config, Values definitions) {
        List<Effect> entries = Effect.load(definitions, config);
        String defaultId = config.text("effects.default", "lightning");
        boolean enabled = config.flag("effects.enabled", true);
        Mode mode = config.choice("effects.mode", Mode.class, "FIXED");
        if (enabled && mode == Mode.FIXED && entries.stream().noneMatch(effect -> effect.id().equals(defaultId))) {
            throw config.invalid("effects.default = " + defaultId);
        }
        return new Effects(enabled, mode, defaultId, Set.copyOf(config.strings("effects.disabled-worlds", List.of())),
                config.integer("effects.view-distance", 32, 1, 128), config.flag("effects.enable-sound", true),
                config.flag("effects.enable-particles", true), config.flag("effects.enable-lightning", true),
                config.integer("effects.max-active", 30, 1, 256), config.flag("preview.enabled", true),
                config.integer("preview.cooldown-seconds", 3, 0, 3600), config.flag("preview.allow-locked-effects", true), entries);
    }

    private static Menu loadMenu(Values menu) {
        Map<String, Button> buttons = new HashMap<>();
        for (String key : List.of("select", "selected", "preview", "locked", "random", "disable", "reset", "previous", "next")) {
            Values button = menu.section("buttons." + key);
            buttons.put(key, new Button(button.text("text", null), button.text("hover", null)));
        }
        return new Menu(menu.integer("page-size", 5, 1, 20), menu.flag("show-locked", true),
                menu.flag("unlocked-first", true), menu.strings("header", null), menu.text("entry", null),
                menu.text("pagination", null), menu.strings("footer", null), Map.copyOf(buttons));
    }
}
