package com.joutio.bff.player.application.service;

import com.joutio.bff.player.application.port.out.PlayerPresencePort;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOfflineCommand;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOnlineCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** La présence du joueur est envoyée telle quelle au service player. */
class PlayerPresenceServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");

    private final PlayerPresencePort presence = mock(PlayerPresencePort.class);
    private final PlayerPresenceService service = new PlayerPresenceService(presence);

    @Test
    void marking_online_sends_the_presence_command() {
        MarkPlayerOnlineCommand command = MarkPlayerOnlineCommand.of(PLAYER, NOW);

        service.markOnline(command);

        verify(presence).markOnline(command);
    }

    @Test
    void marking_offline_sends_the_presence_command() {
        MarkPlayerOfflineCommand command = MarkPlayerOfflineCommand.of(PLAYER, NOW);

        service.markOffline(command);

        verify(presence).markOffline(command);
    }
}
