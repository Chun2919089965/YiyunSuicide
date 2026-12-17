package com.github.playersuicide;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

interface Emission {
    enum Type { PARTICLE, RING, SPIRAL, COLUMN, SOUND, LIGHTNING }

    record Sound(String key, float volume, float pitch) implements Emission {
        public void play(Player viewer, Location origin, Settings.Effects settings, boolean preview) {
            if (settings.sound()) viewer.playSound(origin, key, volume, pitch);
        }
    }

    record Dust(Particle particle, int count, double x, double y, double z,
                double spreadX, double spreadY, double spreadZ, double speed) implements Emission {
        public void play(Player viewer, Location origin, Settings.Effects settings, boolean preview) {
            if (settings.particles()) {
                viewer.spawnParticle(particle, origin.getX() + x, origin.getY() + y, origin.getZ() + z,
                        count, spreadX, spreadY, spreadZ, speed);
            }
        }
    }

    record Lightning() implements Emission {
        public void play(Player viewer, Location origin, Settings.Effects settings, boolean preview) {
            if (!preview || !settings.lightning()) return;
            if (settings.sound()) viewer.playSound(origin, "entity.lightning_bolt.thunder", 0.45f, 1.0f);
            if (settings.particles()) viewer.spawnParticle(Particle.ELECTRIC_SPARK, origin.clone().add(0, 3, 0),
                    30, 0.12, 2.5, 0.12, 0.02);
        }
    }

    void play(Player viewer, Location origin, Settings.Effects settings, boolean preview);

    static List<Effect.Frame> compile(Values effect, Values config) {
        int maxActions = config.integer("effects.max-actions", 20, 1, 64);
        int maxTicks = config.integer("effects.max-duration-ticks", 60, 1, 400);
        int remaining = config.integer("effects.max-particles", 200, 1, 2000);
        int strikes = config.integer("effects.max-lightning", 2, 0, 4);
        if (!(effect.data().get("actions") instanceof List<?> entries) || entries.isEmpty() || entries.size() > maxActions) {
            throw effect.invalid("actions");
        }
        Map<Integer, List<Emission>> timeline = new TreeMap<>();
        int index = 0;
        for (Object entry : entries) {
            if (!(entry instanceof Map<?, ?> map)) throw effect.invalid("actions[" + index + "]");
            Values action = new Values(effect.path() + ".actions[" + index++ + "]", map);
            Type type = action.choice("type", Type.class, null);
            int delay = action.integer("delay", 0, 0, maxTicks);
            List<Emission> start = timeline.computeIfAbsent(delay, tick -> new ArrayList<>());
            switch (type) {
                case SOUND -> {
                    String key = action.text("sound", null);
                    if (!key.matches("([a-z0-9_.-]+:)?[a-z0-9_./-]+")) throw action.invalid("sound");
                    start.add(new Sound(key, (float) action.number("volume", 0.8, 0, 4),
                            (float) action.number("pitch", 1, 0.5, 2)));
                }
                case LIGHTNING -> {
                    if (--strikes < 0) throw effect.invalid("effects.max-lightning");
                    start.add(new Lightning());
                    remaining -= 30;
                }
                case PARTICLE -> {
                    int count = action.integer("count", 10, 1, 2000);
                    remaining -= count;
                    start.add(new Dust(resolve(action), count, 0, action.number("height", 0.8, -8, 32), 0,
                            action.number("offset-x", 0.4, 0, 16), action.number("offset-y", 0.4, 0, 16),
                            action.number("offset-z", 0.4, 0, 16), action.number("speed", 0.03, 0, 2)));
                }
                case RING, SPIRAL, COLUMN -> {
                    int points = action.integer("points", 24, 2, 2000);
                    remaining -= points;
                    if (remaining >= 0) shape(timeline, action, type, points, delay, maxTicks);
                }
            }
            if (remaining < 0) throw effect.invalid("effects.max-particles");
        }
        return timeline.entrySet().stream().filter(entry -> !entry.getValue().isEmpty())
                .map(entry -> new Effect.Frame(entry.getKey(), List.copyOf(entry.getValue()))).toList();
    }

    private static void shape(Map<Integer, List<Emission>> timeline, Values action, Type type,
                              int points, int delay, int maxTicks) {
        Particle particle = resolve(action);
        int duration = action.integer("duration", 0, 0, maxTicks - delay);
        double radius = type == Type.COLUMN ? 0 : action.number("radius", 1, 0, 16);
        double height = action.number("height", type == Type.RING ? 0.2 : 3, -8, 32);
        double turns = type == Type.SPIRAL ? action.number("turns", 2, 0, 20) : 1;
        for (int point = 0; point < points; point++) {
            double progress = (double) point / (points - 1);
            double angle = Math.PI * 2 * turns * (type == Type.RING ? (double) point / points : progress);
            int tick = delay + (int) Math.round(duration * progress);
            timeline.computeIfAbsent(tick, ignored -> new ArrayList<>()).add(new Dust(particle, 1,
                    radius * Math.cos(angle), type == Type.RING ? height : height * progress,
                    radius * Math.sin(angle), 0, 0, 0, 0));
        }
    }

    private static Particle resolve(Values action) {
        String name = action.text("particle", null).toUpperCase(Locale.ROOT);
        List<String> candidates = switch (name) {
            case "EXPLOSION_EMITTER", "EXPLOSION_HUGE" -> List.of("EXPLOSION_EMITTER", "EXPLOSION_HUGE");
            case "LARGE_SMOKE", "SMOKE_LARGE" -> List.of("LARGE_SMOKE", "SMOKE_LARGE");
            case "SMOKE", "SMOKE_NORMAL" -> List.of("SMOKE", "SMOKE_NORMAL");
            case "ENCHANT", "ENCHANTMENT_TABLE" -> List.of("ENCHANT", "ENCHANTMENT_TABLE");
            case "FIREWORK", "FIREWORKS_SPARK" -> List.of("FIREWORK", "FIREWORKS_SPARK");
            case "TOTEM_OF_UNDYING", "TOTEM" -> List.of("TOTEM_OF_UNDYING", "TOTEM");
            default -> List.of(name);
        };
        for (String candidate : candidates) {
            try {
                Particle particle = Particle.valueOf(candidate);
                if (particle.getDataType() == Void.class) return particle;
            } catch (IllegalArgumentException ignored) {
            }
        }
        throw action.invalid("particle = " + name + " (requires a particle without extra data)");
    }
}
