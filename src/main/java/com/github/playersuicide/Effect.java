package com.github.playersuicide;

import net.kyori.adventure.text.Component;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

record Effect(String id, Component name, int order, int weight, String permission, Component condition,
              Component description, boolean preview, List<String> messages, List<Frame> frames) {
    record Frame(int tick, List<Emission> actions) {}

    boolean unlocked(Player player) {
        return permission.isBlank() || player.hasPermission(permission) || player.hasPermission("yiyunsuicide.effect.*");
    }

    static List<Effect> load(Values definitions, Values config) {
        List<Effect> effects = new ArrayList<>();
        for (var entry : definitions.data().entrySet()) {
            String id = entry.getKey().toString();
            if (id.contains(".")) continue;
            if (!id.matches("[a-z0-9_-]{1,48}") || !(entry.getValue() instanceof ConfigurationSection)) {
                throw definitions.invalid(id);
            }
            Values values = definitions.section(id);
            if (!values.flag("enabled", true)) continue;
            effects.add(new Effect(id, Text.render(values.text("display-name", id)),
                    values.integer("order", 100, 0, 100000), values.integer("weight", 1, 0, 100000),
                    values.text("permission", ""), Text.render(values.text("unlock-condition", "需要对应权限")),
                    Text.lines(values.strings("description", List.of()), java.util.Map.of()), values.flag("preview", true),
                    values.strings("messages", List.of()), Emission.compile(values, config)));
        }
        return effects.stream().sorted(Comparator.comparingInt(Effect::order)).toList();
    }
}
