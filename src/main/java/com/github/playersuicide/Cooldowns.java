package com.github.playersuicide;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

final class Cooldowns {
    private final ConcurrentHashMap<UUID, Long> deadlines = new ConcurrentHashMap<>();
    private final LongSupplier clock;

    Cooldowns(LongSupplier clock) {
        this.clock = clock;
    }

    long remaining(UUID id) {
        Long deadline = deadlines.get(id);
        if (deadline == null) return 0;
        long left = deadline - clock.getAsLong();
        if (left <= 0) {
            deadlines.remove(id, deadline);
            return 0;
        }
        return TimeUnit.NANOSECONDS.toSeconds(left - 1) + 1;
    }

    void start(UUID id, int seconds) {
        if (seconds > 0) deadlines.put(id, clock.getAsLong() + TimeUnit.SECONDS.toNanos(seconds));
    }

    void prune() {
        long now = clock.getAsLong();
        deadlines.entrySet().removeIf(entry -> entry.getValue() - now <= 0);
    }
}
