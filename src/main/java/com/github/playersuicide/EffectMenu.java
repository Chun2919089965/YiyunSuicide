package com.github.playersuicide;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

record EffectMenu(Settings.Menu menu) {
    private static final String COMMAND = "/yiyunsuicide:killme ";

    Component render(Player player, Settings.Effects effects, String current, int requestedPage) {
        List<Effect> visible = new ArrayList<>();
        int unlocked = 0;
        for (Effect effect : effects.entries()) {
            boolean available = effect.unlocked(player);
            if (available) unlocked++;
            if (available || menu.showLocked()) visible.add(effect);
        }
        if (menu.unlockedFirst()) visible.sort(Comparator.comparing(effect -> !effect.unlocked(player)));
        int pages = Math.max(1, (visible.size() + menu.pageSize() - 1) / menu.pageSize());
        int page = Math.min(requestedPage, pages);
        int first = (page - 1) * menu.pageSize();
        List<Component> lines = new ArrayList<>();
        Map<String, Component> variables = Map.of(
                "current", choiceName(effects, current), "unlocked", Component.text(unlocked),
                "total", Component.text(effects.entries().size()), "page", Component.text(page), "pages", Component.text(pages),
                "previous", page > 1 ? button("previous", "effects " + (page - 1), Map.of()) : Component.empty(),
                "next", page < pages ? button("next", "effects " + (page + 1), Map.of()) : Component.empty(),
                "random", button("random", "random", Map.of()), "disable", button("disable", "off", Map.of()),
                "reset", button("reset", "reset", Map.of()));
        menu.header().forEach(line -> lines.add(Text.render(line, variables)));
        for (Effect effect : visible.subList(first, Math.min(visible.size(), first + menu.pageSize()))) {
            lines.add(row(player, effects, current, effect));
        }
        if (pages > 1) lines.add(Text.render(menu.pagination(), variables));
        menu.footer().forEach(line -> lines.add(Text.render(line, variables)));
        return Component.join(JoinConfiguration.newlines(), lines);
    }

    Component choiceName(Settings.Effects effects, String choice) {
        if (choice == null) return Text.render(menu.buttons().get("reset").text());
        return switch (choice) {
            case Preferences.RANDOM -> Text.render(menu.buttons().get("random").text());
            case Preferences.OFF -> Text.render(menu.buttons().get("disable").text());
            default -> effects.find(choice.substring(Preferences.PREFIX.length())).name();
        };
    }

    private Component row(Player player, Settings.Effects effects, String current, Effect effect) {
        boolean available = effect.unlocked(player);
        boolean selected = current.equals(Preferences.PREFIX + effect.id());
        String selectCommand = "select " + effect.id();
        String buttonId = !available ? "locked" : selected ? "selected" : "select";
        Component name = effect.name().hoverEvent(effect.description()).clickEvent(ClickEvent.runCommand(COMMAND + selectCommand));
        boolean preview = effects.preview() && effect.preview() && (available || effects.previewLocked())
                && player.hasPermission("yiyunsuicide.preview");
        Component previewButton = preview ? button("preview", "preview " + effect.id(), Map.of()) : Component.empty();
        return Text.render(menu.entry(), Map.of("effect", name, "preview", previewButton,
                "select", button(buttonId, selectCommand, Map.of("condition", effect.condition()))));
    }

    private Component button(String key, String command, Map<String, Component> variables) {
        Settings.Button button = menu.buttons().get(key);
        return Text.render(button.text(), variables).hoverEvent(Text.render(button.hover(), variables))
                .clickEvent(ClickEvent.runCommand(COMMAND + command));
    }
}
