package com.joutio.bff.player.infrastructure.in.event;

import com.joutio.bff.player.application.port.in.SyncPlayerPresenceUseCase;
import com.joutio.bff.session.domain.event.SessionClosed;
import com.joutio.bff.session.domain.event.SessionOpened;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Le contexte player réagit aux faits de session en synchronisant la présence du joueur. */
class SessionEventListenerTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final SessionIdentifier SESSION = new SessionIdentifier("s1");

    private final SyncPlayerPresenceUseCase presence = mock(SyncPlayerPresenceUseCase.class);
    private final SessionEventListener listener = new SessionEventListener(presence);

    @Test
    void a_session_opened_syncs_the_player_presence() {
        listener.on(new SessionOpened(PLAYER, SESSION));

        verify(presence).sync(PLAYER);
    }

    @Test
    void a_session_closed_syncs_the_player_presence() {
        listener.on(new SessionClosed(PLAYER, SESSION, Set.of()));

        verify(presence).sync(PLAYER);
    }
}
