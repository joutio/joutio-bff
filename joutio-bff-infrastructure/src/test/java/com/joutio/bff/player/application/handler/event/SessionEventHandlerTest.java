package com.joutio.bff.player.application.handler.event;

import com.joutio.bff.player.application.port.in.MarkPlayerOfflineUseCase;
import com.joutio.bff.player.application.port.in.MarkPlayerOnlineUseCase;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionClosedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionOpenedEvent;
import com.joutio.bff.session.domain.identifier.HostIdentifier;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOfflineCommand;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOnlineCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** La présence du joueur suit le nombre de ses sessions, porté par les événements de session. */
class SessionEventHandlerTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final SessionIdentifier SESSION = new SessionIdentifier("s1");
    private static final HostIdentifier HOST = new HostIdentifier("joutio-bff:pod-1");
    private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");

    private final MarkPlayerOnlineUseCase online = mock(MarkPlayerOnlineUseCase.class);
    private final MarkPlayerOfflineUseCase offline = mock(MarkPlayerOfflineUseCase.class);
    private final SessionEventHandler handler = new SessionEventHandler(online, offline);

    @Test
    void the_first_session_opened_marks_the_player_online() {
        handler.on(new SessionOpenedEvent(PLAYER, SESSION, HOST, NOW, 1));

        verify(online).markOnline(MarkPlayerOnlineCommand.of(PLAYER, NOW));
    }

    @Test
    void another_session_opened_changes_nothing() {
        handler.on(new SessionOpenedEvent(PLAYER, SESSION, HOST, NOW, 2));

        verifyNoInteractions(online, offline);
    }

    @Test
    void the_last_session_closed_marks_the_player_offline() {
        handler.on(new SessionClosedEvent(PLAYER, SESSION, NOW, 0, Set.of()));

        verify(offline).markOffline(MarkPlayerOfflineCommand.of(PLAYER, NOW));
    }

    @Test
    void a_session_closed_while_another_remains_changes_nothing() {
        handler.on(new SessionClosedEvent(PLAYER, SESSION, NOW, 1, Set.of()));

        verifyNoInteractions(online, offline);
    }
}
