package com.github.playersuicide;

import com.github.playersuicide.api.SuicideContext;
import com.github.playersuicide.api.YiyunSuicideApi;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

final class DefaultYiyunSuicideApi implements YiyunSuicideApi {

    private final ConcurrentMap<UUID, SuicideContext> active = new ConcurrentHashMap<>();

    @Override
    public int apiVersion() {
        return API_VERSION;
    }

    @Override
    public Optional<SuicideContext> activeSuicide(UUID playerId) {
        if (playerId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(active.get(playerId));
    }

    SuicideContext begin(UUID playerId, String commandLabel, long initiatedAtMillis) {
        SuicideContext context = new SuicideContext(playerId, commandLabel, initiatedAtMillis);
        active.put(playerId, context);
        return context;
    }

    void end(SuicideContext context) {
        if (context != null) {
            active.remove(context.playerId(), context);
        }
    }

    void clear() {
        active.clear();
    }
}
