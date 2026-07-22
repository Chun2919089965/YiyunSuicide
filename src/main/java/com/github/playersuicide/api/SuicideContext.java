package com.github.playersuicide.api;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/** Immutable attribution for one accepted suicide command. */
public final class SuicideContext {

    private static final int MAX_COMMAND_LABEL_LENGTH = 64;

    private final UUID playerId;
    private final String commandLabel;
    private final long initiatedAtMillis;

    public SuicideContext(UUID playerId, String commandLabel, long initiatedAtMillis) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        String normalized = Objects.requireNonNull(commandLabel, "commandLabel").trim();
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        normalized = normalized.toLowerCase(Locale.ROOT);
        if (normalized.isEmpty() || normalized.length() > MAX_COMMAND_LABEL_LENGTH) {
            throw new IllegalArgumentException("commandLabel is empty or too long");
        }
        if (initiatedAtMillis < 0L) {
            throw new IllegalArgumentException("initiatedAtMillis must be non-negative");
        }
        this.commandLabel = normalized;
        this.initiatedAtMillis = initiatedAtMillis;
    }

    public UUID playerId() {
        return playerId;
    }

    public String commandLabel() {
        return commandLabel;
    }

    public long initiatedAtMillis() {
        return initiatedAtMillis;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof SuicideContext)) {
            return false;
        }
        SuicideContext that = (SuicideContext) other;
        return initiatedAtMillis == that.initiatedAtMillis
                && playerId.equals(that.playerId)
                && commandLabel.equals(that.commandLabel);
    }

    @Override
    public int hashCode() {
        return Objects.hash(playerId, commandLabel, initiatedAtMillis);
    }

    @Override
    public String toString() {
        return "SuicideContext{" + playerId + ", /" + commandLabel + ", "
                + initiatedAtMillis + '}';
    }
}
