package com.github.playersuicide.api;

import java.util.Optional;
import java.util.UUID;

/** Public v1 service exposed through Bukkit's ServicesManager. */
public interface YiyunSuicideApi {

    int API_VERSION = 1;

    int apiVersion();

    /**
     * Returns a context only while this plugin is synchronously causing the player's death.
     */
    Optional<SuicideContext> activeSuicide(UUID playerId);
}
