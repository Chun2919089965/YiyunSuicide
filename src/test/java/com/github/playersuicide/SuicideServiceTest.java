package com.github.playersuicide;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SuicideServiceTest {
    private final Player source = mock(Player.class);
    private final Player observer = mock(Player.class);
    private final PlayerDeathEvent death = mock(PlayerDeathEvent.class);
    private final ConsoleCommandSender console = mock(ConsoleCommandSender.class);
    private final EffectPlayer effects = mock(EffectPlayer.class);
    private final Preferences preferences = mock(Preferences.class);
    private final UUID id = UUID.randomUUID();
    private Settings settings;
    private SuicideService service;

    @BeforeEach
    void prepare() throws Exception {
        settings = Settings.load(Path.of("src/main/resources"));
        Plugin plugin = mock(Plugin.class);
        when(plugin.getLogger()).thenReturn(mock(Logger.class));
        service = new SuicideService(new Tasks(plugin), preferences, effects);
        World world = mock(World.class);
        when(world.getName()).thenReturn("world");
        when(source.getWorld()).thenReturn(world);
        when(source.getLocation()).thenReturn(new Location(world, 1, 70, 2));
        when(source.getName()).thenReturn("Steve");
        when(source.displayName()).thenReturn(Component.text("Steve"));
        when(source.getUniqueId()).thenReturn(id);
        when(source.isOnline()).thenReturn(true);
        when(source.hasPermission("yiyunsuicide.killme")).thenReturn(true);
        when(observer.isOnline()).thenReturn(true);
        when(death.getEntity()).thenReturn(source);
        when(preferences.resolve(source, settings.effects())).thenReturn(settings.effects().find("lightning"));
    }

    @Test
    void sendsOnceToPlayerObserverAndConsoleWithoutBroadcastPermission() {
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getConsoleSender).thenReturn(console);
            bukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of(source, observer));
            bukkit.when(() -> Bukkit.isOwnedByCurrentRegion(observer)).thenReturn(true);
            doAnswer(call -> {
                assertTrue(service.identify(death).isEmpty());
                service.onDeath(death);
                var audit = service.identify(death).orElseThrow();
                assertEquals("suicide", audit.command());
                assertEquals("lightning", audit.effectId());
                assertFalse(audit.effectName().isBlank());
                PlayerDeathEvent other = mock(PlayerDeathEvent.class);
                when(other.getEntity()).thenReturn(source);
                assertTrue(service.identify(other).isEmpty());
                return null;
            }).when(source).setHealth(0);
            service.execute(source, "suicide", settings);
            assertTrue(service.identify(death).isEmpty());
            verify(death).deathMessage(null);
            verify(source).sendMessage(any(Component.class));
            verify(observer).sendMessage(any(Component.class));
            verify(console).sendMessage(any(Component.class));
            Location origin = source.getLocation();
            verify(effects).play(any(), eq(origin), any(), isNull());
            service.execute(source, "killme", settings);
            verify(source, times(1)).setHealth(0);
        }
    }

    @Test
    void disabledEffectsAndNamespacedCommandAreCapturedOnlyDuringDeath() {
        when(preferences.resolve(source, settings.effects())).thenReturn(null);
        doAnswer(call -> {
            service.onDeath(death);
            var audit = service.identify(death).orElseThrow();
            assertEquals("killme", audit.command());
            assertNull(audit.effectId());
            assertNull(audit.effectName());
            when(death.isCancelled()).thenReturn(true);
            assertTrue(service.identify(death).isEmpty());
            return null;
        }).when(source).setHealth(0);
        service.execute(source, "yiyunsuicide:KillMe", settings);
        assertTrue(service.identify(death).isEmpty());
        verifyNoInteractions(effects);
    }

    @Test
    void preferenceSurvivesLossAndRestorationOfPermission() {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getName()).thenReturn("YiyunSuicide");
        Preferences store = new Preferences(plugin);
        PersistentDataContainer data = mock(PersistentDataContainer.class);
        when(source.getPersistentDataContainer()).thenReturn(data);
        when(source.hasPermission("yiyunsuicide.effects")).thenReturn(true);
        when(data.has(any(), eq(PersistentDataType.STRING))).thenReturn(true);
        when(data.get(any(), eq(PersistentDataType.STRING))).thenReturn("effect:yiyun");
        assertEquals("lightning", store.resolve(source, settings.effects()).id());
        when(source.hasPermission("yiyunsuicide.effect.yiyun")).thenReturn(true);
        assertEquals("yiyun", store.resolve(source, settings.effects()).id());
        verify(data, never()).remove(any());
        verify(data, never()).set(any(), any(), any());
        when(data.get(any(), eq(PersistentDataType.STRING))).thenReturn("off");
        assertNull(store.resolve(source, settings.effects()));
        store.save(source, null);
        verify(data).remove(argThat(key -> key.toString().equals("yiyunsuicide:death_effect")));
    }

    @Test
    void broadcastFailureDoesNotUndoDeathOrCooldown() {
        doAnswer(call -> {
            service.onDeath(death);
            return null;
        }).when(source).setHealth(0);
        when(source.displayName()).thenThrow(new IllegalStateException("message unavailable"));
        service.execute(source, "killme", settings);
        service.execute(source, "killme", settings);
        verify(source).setHealth(0);
        verify(effects).play(any(), any(), any(), isNull());
        assertTrue(service.identify(death).isEmpty());
    }

    @Test
    void rangeDoesNotSendAcrossWorldsOrOutsideRadius() {
        Settings.Broadcast range = new Settings.Broadcast(true, Settings.Scope.RANGE, 20, false, false, true, List.of("test"));
        Location origin = source.getLocation();
        when(observer.getWorld()).thenReturn(mock(World.class));
        assertFalse(BroadcastService.matches(observer, origin, range));
        World world = origin.getWorld();
        when(observer.getWorld()).thenReturn(world);
        when(observer.getLocation()).thenReturn(origin.clone().add(21, 0, 0), origin.clone().add(20, 0, 0));
        assertFalse(BroadcastService.matches(observer, origin, range));
        assertTrue(BroadcastService.matches(observer, origin, range));
    }

    @Test
    void lateCancellationDoesNotBroadcastOrConsumeCooldown() {
        doAnswer(call -> {
            service.onDeath(death);
            when(death.isCancelled()).thenReturn(true);
            return null;
        }).when(source).setHealth(0);
        service.execute(source, "killme", settings);
        service.execute(source, "killme", settings);
        verify(source, times(2)).setHealth(0);
        assertTrue(service.identify(death).isEmpty());
        verifyNoInteractions(effects);
    }

    @Test
    void missingEventCannotHideFutureDeaths() {
        service.execute(source, "killme", settings);
        service.onDeath(death);
        verify(death, never()).deathMessage(any());
        assertTrue(service.identify(death).isEmpty());
        verifyNoInteractions(effects);
    }

    @Test
    void noAccessOrAnInvalidCommandNeverTriggersDeath() {
        when(source.hasPermission("yiyunsuicide.effects")).thenReturn(true);
        SuicideCommand command = new SuicideCommand(null, null, service, preferences, effects);
        for (String line : List.of("relod", "help", "reload abc", "test", "select", "preview", "effects -1", "off bad")) {
            command.dispatch(source, "killme", line.split(" "), settings);
        }
        when(source.hasPermission("yiyunsuicide.killme")).thenReturn(false);
        command.dispatch(source, "killme", new String[0], settings);
        verify(source, never()).setHealth(anyDouble());
        verifyNoInteractions(effects, preferences);
    }

    @Test
    void previewIsPrivateAndHasAnIndependentCooldown() {
        when(source.hasPermission("yiyunsuicide.effects")).thenReturn(true);
        when(source.hasPermission("yiyunsuicide.preview")).thenReturn(true);
        when(effects.play(any(), any(), any(), eq(source))).thenReturn(true);
        SuicideCommand command = new SuicideCommand(null, null, service, preferences, effects);
        command.dispatch(source, "killme", new String[]{"preview", "lightning"}, settings);
        command.dispatch(source, "killme", new String[]{"preview", "lightning"}, settings);
        verify(effects).play(eq(settings.effects().find("lightning")), any(), any(), eq(source));
        verify(source, never()).setHealth(anyDouble());
        verifyNoInteractions(preferences);
    }
}
