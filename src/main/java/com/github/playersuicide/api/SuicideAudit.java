package com.github.playersuicide.api;

import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.Optional;

public interface SuicideAudit {
    record Death(String command, String effectId, String effectName) {}

    Optional<Death> identify(PlayerDeathEvent event);
}
