package com.github.playersuicide;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SettingsTest {
    @TempDir Path folder;

    @BeforeEach
    void copyDefaults() throws Exception {
        for (String name : Settings.FILES) Files.copy(Path.of("src/main/resources", name), folder.resolve(name));
    }

    @Test
    void defaultsCompileAndTemplatesAreNotExecutableInput() throws Exception {
        Settings settings = Settings.load(folder);
        assertEquals(10, settings.effects().entries().size());
        assertTrue(settings.denied("world_nether"));
        assertFalse(settings.denied("world"));
        assertTrue(settings.effects().entries().stream().noneMatch(effect -> effect.frames().isEmpty()));
        assertEquals(2, settings.effects().find("lightning").frames().size());
        Map<String, Component> data = Map.of("player", Component.text("<red>Steve"));
        for (String template : new String[]{"&c{player}", "§4{player}", "<aqua>{player}", "<yellow><player>"}) {
            assertEquals("<red>Steve", plain(Text.render(template, data)));
        }
    }

    @Test
    void legacySettingsRemainUnmodified() throws Exception {
        String old = "world-blacklist: [world]\nenable-whitelist: true\nworld-whitelist: [world, lobby]\n"
                + "broadcast-message: '&e{player}'\ncooldown-message: '&6{seconds}'\n";
        Files.writeString(folder.resolve("config.yml"), old);
        Settings settings = Settings.load(folder);
        assertEquals("&e{player}", settings.broadcast().messages().get(0));
        assertEquals("&6{seconds}", settings.messages().get("cooldown"));
        assertTrue(settings.denied("world"));
        assertTrue(settings.denied("other"));
        assertFalse(settings.denied("lobby"));
        assertEquals(old, Files.readString(folder.resolve("config.yml")));
    }

    @Test
    void rejectsMalformedFilesAndInvalidBudgets() throws Exception {
        Path config = folder.resolve("config.yml");
        Files.writeString(config, "effects: [");
        assertThrows(InvalidConfigurationException.class, () -> Settings.load(folder));
        for (String bad : new String[]{"enable-cooldown: 'nope'", "cooldown-seconds: -1", "broadcast: wrong",
                "effects: {max-particles: 1}", "effects: {max-duration-ticks: 2}", "effects: {default: invalid}"}) {
            Files.writeString(config, bad);
            assertThrows(IllegalArgumentException.class, () -> Settings.load(folder), bad);
        }
    }

    @Test
    void menuContainsClickableNamespacedControlsAndPages() throws Exception {
        Settings settings = Settings.load(folder);
        Player player = mock(Player.class);
        when(player.hasPermission("yiyunsuicide.preview")).thenReturn(true);
        EffectMenu menu = new EffectMenu(settings.menu());
        Component first = menu.render(player, settings.effects(), "effect:lightning", 1);
        assertTrue(plain(first).contains("天雷降临"));
        assertTrue(plain(first).contains("恢复默认"));
        assertTrue(hasButton(first, "select flame"));
        assertTrue(hasButton(first, "preview lightning"));
        assertTrue(hasButton(first, "effects 2"));
        assertTrue(hasButton(first, "reset"));
        Component last = menu.render(player, settings.effects(), "random", 999);
        assertTrue(plain(last).contains("未解锁"));
        assertTrue(hasButton(last, "effects 1"));
    }

    private boolean hasButton(Component component, String command) {
        return component.clickEvent() != null && component.hoverEvent() != null
                && component.clickEvent().value().equals("/yiyunsuicide:killme " + command)
                || component.children().stream().anyMatch(child -> hasButton(child, command));
    }

    private String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    @Test
    void cooldownRoundsUpAndExpires() {
        AtomicLong clock = new AtomicLong();
        Cooldowns cooldowns = new Cooldowns(clock::get);
        UUID id = UUID.randomUUID();
        cooldowns.start(id, 2);
        clock.addAndGet(999_999_999L);
        assertEquals(2, cooldowns.remaining(id));
        clock.incrementAndGet();
        assertEquals(1, cooldowns.remaining(id));
        clock.addAndGet(1_000_000_000L);
        cooldowns.prune();
        assertEquals(0, cooldowns.remaining(id));
    }
}
