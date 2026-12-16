package com.joutio.bff.session.infrastructure.out.player;

import com.joutio.bff.session.application.port.out.PlayerPresencePort;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOfflineCommand;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOnlineCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.axonframework.commandhandling.NoHandlerForCommandException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * La présence chez player par le bus de commandes. Au démarrage, le routage du bus distribué peut ne pas encore
 * connaître player : la commande est retentée tant que le routage n'est pas prêt, dans une fenêtre bornée.
 */
@Component
@SecondaryAdapter
public class PlayerPresenceAdapter implements PlayerPresencePort {

    private static final Logger logger = LoggerFactory.getLogger(PlayerPresenceAdapter.class);
    private static final int MAX_ROUTING_ATTEMPTS = 30;
    private static final long ROUTING_RETRY_DELAY_SECONDS = 1;

    private final CommandGateway commandGateway;

    public PlayerPresenceAdapter(CommandGateway commandGateway) {
        this.commandGateway = commandGateway;
    }

    @Override
    public void markOnline(PlayerIdentifier playerId, Instant at) {
        send(MarkPlayerOnlineCommand.of(playerId, at), "online " + playerId.value(), 1);
    }

    @Override
    public void markOffline(PlayerIdentifier playerId, Instant at) {
        send(MarkPlayerOfflineCommand.of(playerId, at), "offline " + playerId.value(), 1);
    }

    private void send(Object command, String description, int attempt) {
        commandGateway.send(command).whenComplete((_, error) -> {
            if (error == null) {
                return;
            }
            if (!isRoutingNotReady(error)) {
                logger.warn("Session: commande {} en échec", description, error);
                return;
            }
            if (attempt >= MAX_ROUTING_ATTEMPTS) {
                logger.warn("Session: commande {} abandonnée après {} tentatives (routage indisponible)",
                        description,
                        attempt);
                return;
            }
            CompletableFuture.delayedExecutor(ROUTING_RETRY_DELAY_SECONDS, TimeUnit.SECONDS)
                    .execute(() -> send(command, description, attempt + 1));
        });
    }

    private static boolean isRoutingNotReady(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof NoHandlerForCommandException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
