package com.github.playersuicide;

import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class SuicideCommand implements TabExecutor {
    private final SuicidePlugin plugin;
    private final Tasks tasks;
    private final SuicideService service;
    private final Preferences preferences;
    private final EffectPlayer effects;
    private final Cooldowns previews = new Cooldowns(System::nanoTime);

    SuicideCommand(SuicidePlugin plugin, Tasks tasks, SuicideService service, Preferences preferences, EffectPlayer effects) {
        this.plugin = plugin;
        this.tasks = tasks;
        this.service = service;
        this.preferences = preferences;
        this.effects = effects;
    }

    void prune() {
        previews.prune();
        service.prune();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (sender instanceof Player player) {
            boolean queued = tasks.entity(player, () -> dispatch(player, label, args, plugin.settings()));
            if (!queued) plugin.getLogger().warning("Player command dropped: player retired");
        } else dispatch(sender, label, args, plugin.settings());
        return true;
    }

    void dispatch(CommandSender sender, String label, String[] args, Settings settings) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            if (sender.hasPermission("yiyunsuicide.reload")) plugin.reload(sender);
            else settings.tell(sender, "no-permission-reload");
            return;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("help")) {
            settings.tell(sender, "help");
            return;
        }
        if (!(sender instanceof Player player)) {
            settings.tell(sender, "player-only");
            return;
        }
        if (args.length == 0) {
            service.execute(player, label, settings);
            return;
        }
        if (!player.hasPermission("yiyunsuicide.effects")) {
            settings.tell(player, "no-permission");
            return;
        }
        Settings.Effects catalog = settings.effects();
        String action = args[0].toLowerCase(Locale.ROOT);
        if (!catalog.enabled()) {
            settings.tell(player, "unavailable");
            return;
        }
        EffectMenu menu = new EffectMenu(settings.menu());
        if (action.equals("effects") && (args.length == 1 || args.length == 2 && args[1].matches("[1-9][0-9]{0,5}"))) {
            int page = args.length == 1 ? 1 : Integer.parseInt(args[1]);
            player.sendMessage(menu.render(player, catalog, preferences.current(player, catalog), page));
            return;
        }
        String choice;
        if (args.length == 2 && (action.equals("select") || action.equals("preview"))) {
            Effect effect = catalog.find(args[1].toLowerCase(Locale.ROOT));
            if (effect == null) {
                settings.tell(player, "unavailable");
                return;
            }
            if (action.equals("preview")) {
                preview(player, settings, effect);
                return;
            }
            if (!effect.unlocked(player)) {
                settings.tell(player, "locked", "condition", effect.condition());
                return;
            }
            choice = Preferences.PREFIX + effect.id();
        } else if (args.length == 1 && List.of("random", "off", "reset").contains(action)) {
            choice = action.equals("reset") ? null : action;
        } else {
            settings.tell(player, "usage");
            return;
        }
        preferences.save(player, choice);
        settings.tell(player, "selected", "effect", menu.choiceName(catalog, choice));
    }

    private void preview(Player player, Settings settings, Effect effect) {
        Settings.Effects catalog = settings.effects();
        if (!player.hasPermission("yiyunsuicide.preview")) {
            settings.tell(player, "no-permission");
        } else if (!catalog.preview() || !effect.preview() || !catalog.allowed(player.getWorld().getName())) {
            settings.tell(player, "unavailable");
        } else if (!catalog.previewLocked() && !effect.unlocked(player)) {
            settings.tell(player, "locked", "condition", effect.condition());
        } else {
            long left = catalog.previewCooldown() == 0 ? 0 : previews.remaining(player.getUniqueId());
            if (left > 0) settings.tell(player, "cooldown", "seconds", Component.text(left));
            else if (effects.play(effect, player.getLocation().clone(), catalog, player)) {
                previews.start(player.getUniqueId(), catalog.previewCooldown());
                settings.tell(player, "preview", "effect", effect.name());
            } else settings.tell(player, "busy");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 0 || args.length > 2) return List.of();
        List<String> options = new ArrayList<>();
        Settings.Effects catalog = plugin.settings().effects();
        boolean accessible = sender instanceof Player && catalog.enabled() && sender.hasPermission("yiyunsuicide.effects");
        boolean preview = catalog.preview() && sender.hasPermission("yiyunsuicide.preview");
        if (args.length == 1) {
            options.add("help");
            if (sender.hasPermission("yiyunsuicide.reload")) options.add("reload");
            if (accessible) {
                options.addAll(List.of("effects", "select", "off", "reset", "random"));
                if (preview) options.add("preview");
            }
        } else if (accessible && (args[0].equalsIgnoreCase("select") || preview && args[0].equalsIgnoreCase("preview"))) {
            boolean forPreview = args[0].equalsIgnoreCase("preview");
            for (Effect effect : catalog.entries()) {
                if (forPreview && !effect.preview()) continue;
                if (effect.unlocked((Player) sender) || forPreview && catalog.previewLocked()) options.add(effect.id());
            }
        }
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.startsWith(prefix)).toList();
    }
}
