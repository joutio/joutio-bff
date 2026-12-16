package com.joutio.bff.player.application.service;

import com.joutio.bff.player.application.port.out.PlayerPresencePort;
import com.joutio.bff.session.application.port.in.CheckPlayerSessionsUseCase;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La présence chez player suit l'état des sessions du joueur dans le BFF. */
class PlayerPresenceServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");

    private final CheckPlayerSessionsUseCase sessions = mock(CheckPlayerSessionsUseCase.class);
    private final PlayerPresencePort presence = mock(PlayerPresencePort.class);
    private final PlayerPresenceService service =
            new PlayerPresenceService(sessions, presence, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void a_player_with_an_open_session_is_online() {
        when(sessions.hasSessions(PLAYER)).thenReturn(true);

        service.sync(PLAYER);

        verify(presence).markOnline(PLAYER, NOW);
    }

    @Test
    void a_player_without_any_open_session_is_offline() {
        when(sessions.hasSessions(PLAYER)).thenReturn(false);

        service.sync(PLAYER);

        verify(presence).markOffline(PLAYER, NOW);
    }
}
