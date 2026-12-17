package com.github.playersuicide;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

final class Preferences {
    static final String RANDOM = "random";
    static final String OFF = "off";
    static final String PREFIX = "effect:";
    private final NamespacedKey key;

    Preferences(Plugin plugin) {
        key = new NamespacedKey(plugin, "death_effect");
    }

    void save(Player player, String value) {
        if (value == null) player.getPersistentDataContainer().remove(key);
        else player.getPersistentDataContainer().set(key, PersistentDataType.STRING, value);
    }

    String current(Player player, Settings.Effects settings) {
        var data = player.getPersistentDataContainer();
        String stored = data.has(key, PersistentDataType.STRING) ? data.get(key, PersistentDataType.STRING) : null;
        if (OFF.equals(stored)) return OFF;
        if (stored != null && player.hasPermission("yiyunsuicide.effects")) {
            if (RANDOM.equals(stored)) return RANDOM;
            if (stored.startsWith(PREFIX)) {
                Effect selected = settings.find(stored.substring(PREFIX.length()));
                if (selected != null && selected.unlocked(player)) return stored;
            }
        }
        if (settings.mode() == Settings.Mode.RANDOM) return RANDOM;
        Effect fallback = settings.find(settings.defaultId());
        return fallback != null && fallback.unlocked(player) ? PREFIX + fallback.id() : OFF;
    }

    Effect resolve(Player player, Settings.Effects settings) {
        if (!settings.allowed(player.getWorld().getName())) return null;
        String choice = current(player, settings);
        if (OFF.equals(choice)) return null;
        if (!RANDOM.equals(choice)) return settings.find(choice.substring(PREFIX.length()));
        List<Effect> candidates = settings.entries().stream()
                .filter(effect -> effect.weight() > 0 && effect.unlocked(player)).toList();
        long total = candidates.stream().mapToLong(Effect::weight).sum();
        if (total == 0) return null;
        long ticket = ThreadLocalRandom.current().nextLong(total);
        for (Effect effect : candidates) {
            ticket -= effect.weight();
            if (ticket < 0) return effect;
        }
        return null;
    }
}
