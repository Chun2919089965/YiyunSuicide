package com.github.playersuicide;

import com.github.playersuicide.api.SuicideContext;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultYiyunSuicideApiTest {

    private static final UUID PLAYER =
            UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    void exposesOnlyTheCurrentContextAndUsesExactCleanup() {
        DefaultYiyunSuicideApi api = new DefaultYiyunSuicideApi();
        SuicideContext first = api.begin(PLAYER, "/KILLME", 10L);
        SuicideContext second = api.begin(PLAYER, "suicide", 20L);

        assertEquals(second, api.activeSuicide(PLAYER).orElseThrow(AssertionError::new));
        api.end(first);
        assertEquals(second, api.activeSuicide(PLAYER).orElseThrow(AssertionError::new));
        api.end(second);
        assertTrue(!api.activeSuicide(PLAYER).isPresent());

        assertEquals("killme", first.commandLabel());
        assertEquals(1, api.apiVersion());
    }

    @Test
    void validatesPublicContextData() {
        assertThrows(IllegalArgumentException.class,
                () -> new SuicideContext(PLAYER, "///", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> new SuicideContext(PLAYER, "killme", -1L));
    }
}
