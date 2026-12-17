package com.github.playersuicide;

import com.github.playersuicide.api.SuicideAudit;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

final class SuicideService implements Listener {
    private static final class Attempt {
        final boolean suppress;
        final String command;
        final Effect effect;
        PlayerDeathEvent event;

        Attempt(boolean suppress, String label, Effect effect) {
            this.suppress = suppress;
            this.command = label.substring(label.lastIndexOf(':') + 1).equalsIgnoreCase("suicide") ? "suicide" : "killme";
            this.effect = effect;
        }

        boolean completed() {
            return event != null && !event.isCancelled();
        }
    }

    private final Tasks tasks;
    private final Preferences preferences;
    private final EffectPlayer effects;
    private final BroadcastService broadcasts;
    private final ConcurrentHashMap<UUID, Attempt> attempts = new ConcurrentHashMap<>();
    private final Cooldowns cooldowns = new Cooldowns(System::nanoTime);

    SuicideService(Tasks tasks, Preferences preferences, EffectPlayer effects) {
        this.tasks = tasks;
        this.preferences = preferences;
        this.effects = effects;
        this.broadcasts = new BroadcastService(tasks);
    }

    void prune() {
        cooldowns.prune();
    }

    void execute(Player player, String label, Settings settings) {
        if (!player.isOnline() || player.isDead()) return;
        if (!player.hasPermission("yiyunsuicide.killme")) {
            settings.tell(player, "no-permission");
            return;
        }
        if (!player.hasPermission("yiyunsuicide.bypass.world") && settings.denied(player.getWorld().getName())) {
            settings.tell(player, "world-denied");
            return;
        }
        UUID id = player.getUniqueId();
        boolean limited = settings.cooldown() > 0 && !player.hasPermission("yiyunsuicide.bypass");
        long seconds = limited ? cooldowns.remaining(id) : 0;
        if (seconds > 0) {
            settings.tell(player, "cooldown", "seconds", Component.text(seconds));
            return;
        }
        Location origin = player.getLocation().clone();
        Effect effect = preferences.resolve(player, settings.effects());
        Attempt attempt = new Attempt(settings.broadcast().suppressVanilla(), label, effect);
        if (attempts.putIfAbsent(id, attempt) != null) return;
        try {
            die(player, attempt);
        } catch (RuntimeException error) {
            tasks.plugin().getLogger().log(Level.WARNING, "Death operation failed for " + id, error);
        } finally {
            attempts.remove(id, attempt);
        }
        if (!attempt.completed()) {
            settings.tell(player, "death-failed");
            return;
        }
        if (limited) cooldowns.start(id, settings.cooldown());
        if (settings.debug()) tasks.plugin().getLogger().info("Confirmed death of " + id + ", broadcast " + settings.broadcast().scope());
        tasks.guarded("Death announcement failed", () -> broadcasts.announce(player, origin, settings, effect));
        if (effect != null) {
            tasks.guarded("Death effect failed", () -> effects.play(effect, origin, settings.effects(), null));
        }
    }

    Optional<SuicideAudit.Death> identify(PlayerDeathEvent event) {
        Attempt attempt = attempts.get(event.getEntity().getUniqueId());
        if (attempt == null || attempt.event != event || event.isCancelled()) return Optional.empty();
        Effect effect = attempt.effect;
        return Optional.of(new SuicideAudit.Death(attempt.command, effect == null ? null : effect.id(),
                effect == null ? null : PlainTextComponentSerializer.plainText().serialize(effect.name())));
    }

    private void die(Player player, Attempt attempt) {
        EntityDamageEvent previous = player.getLastDamageCause();
        EntityDamageEvent damage = new EntityDamageEvent(player, EntityDamageEvent.DamageCause.SUICIDE,
                Math.max(1.0, player.getHealth()));
        player.setLastDamageCause(damage);
        try {
            player.setHealth(0);
        } finally {
            if (!attempt.completed() && player.getLastDamageCause() == damage) player.setLastDamageCause(previous);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent event) {
        Attempt attempt = attempts.get(event.getEntity().getUniqueId());
        if (attempt == null || attempt.event != null) return;
        attempt.event = event;
        if (attempt.suppress && !event.isCancelled()) event.deathMessage(null);
    }
}
