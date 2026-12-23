package com.joutio.bff.presence;

import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionClosedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionOpenedEvent;
import com.joutio.bff.session.domain.identifier.HostIdentifier;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOfflineCommand;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOnlineCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** La présence en ligne suit le nombre de sessions du joueur, porté par les événements de session. */
class OnlinePresenceTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final SessionIdentifier SESSION = new SessionIdentifier("s1");
    private static final HostIdentifier HOST = new HostIdentifier("joutio-bff:pod-1");
    private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");

    private final CommandGateway commands = mock(CommandGateway.class);
    private final OnlinePresence presence = new OnlinePresence(commands);

    OnlinePresenceTest() {
        when(commands.send(any())).thenReturn(CompletableFuture.completedFuture(null));
    }

    @Test
    void the_first_session_opened_marks_the_player_online() {
        presence.on(new SessionOpenedEvent(PLAYER, SESSION, HOST, NOW, 1));

        verify(commands).send(MarkPlayerOnlineCommand.of(PLAYER));
    }

    @Test
    void another_session_opened_changes_nothing() {
        presence.on(new SessionOpenedEvent(PLAYER, SESSION, HOST, NOW, 2));

        verifyNoInteractions(commands);
    }

    @Test
    void the_last_session_closed_marks_the_player_offline() {
        presence.on(new SessionClosedEvent(PLAYER, SESSION, NOW, 0, Set.of()));

        verify(commands).send(MarkPlayerOfflineCommand.of(PLAYER));
    }

    @Test
    void a_session_closed_while_another_remains_changes_nothing() {
        presence.on(new SessionClosedEvent(PLAYER, SESSION, NOW, 1, Set.of()));

        verifyNoInteractions(commands);
    }
}
