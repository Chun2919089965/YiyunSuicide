package com.github.playersuicide;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

final class Text {
    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final Pattern VARIABLE = Pattern.compile("\\{([a-z_]+)}");
    private static final Pattern LEGACY = Pattern.compile("(?i)[&§][0-9a-fk-orx#]");

    private Text() {}

    static Component render(String template, Map<String, Component> variables) {
        if (LEGACY.matcher(template).find()) {
            return LegacyComponentSerializer.legacyAmpersand().deserialize(template.replace('§', '&'))
                    .replaceText(builder -> builder.match(VARIABLE).replacement((match, original) ->
                            variables.getOrDefault(match.group(1), original.build())));
        }
        TagResolver.Builder tags = TagResolver.builder();
        variables.forEach((name, component) -> tags.resolver(Placeholder.component(name, component)));
        String normalized = VARIABLE.matcher(template).replaceAll(match -> variables.containsKey(match.group(1))
                ? "<" + match.group(1) + ">" : match.group());
        return MINI.deserialize(normalized, tags.build());
    }

    static Component render(String template) {
        return render(template, Map.of());
    }

    static Component lines(List<String> templates, Map<String, Component> variables) {
        return Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(),
                templates.stream().map(template -> render(template, variables)).toList());
    }

    static void send(CommandSender sender, String template, Map<String, Component> variables) {
        if (!template.isBlank()) sender.sendMessage(render(template, variables));
    }
}
