package com.joutio.bff.presence;

import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionClosedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionOpenedEvent;
import com.joutio.player.domain.command.PlayerPresenceCommand;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOfflineCommand;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOnlineCommand;
import org.axonframework.commandhandling.NoHandlerForCommandException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * La présence en ligne d'un joueur chez player, d'après le nombre de ses sessions : la première ouverte le passe en
 * ligne, la fermeture de la dernière hors ligne (commandes idempotentes, sans attente). Au démarrage, le routage du bus
 * distribué peut ne pas encore connaître player : la commande est retentée tant que le routage n'est pas prêt, dans une
 * fenêtre bornée.
 */
@Component
public class OnlinePresence {

    private static final Logger logger = LoggerFactory.getLogger(OnlinePresence.class);
    private static final int MAX_ROUTING_ATTEMPTS = 30;
    private static final long ROUTING_RETRY_DELAY_SECONDS = 1;

    private final CommandGateway commands;

    public OnlinePresence(CommandGateway commands) {
        this.commands = commands;
    }

    @EventListener
    public void on(SessionOpenedEvent event) {
        if (event.openSessions() == 1) {
            send(MarkPlayerOnlineCommand.of(event.playerId()), 1);
        }
    }

    @EventListener
    public void on(SessionClosedEvent event) {
        if (event.openSessions() == 0) {
            send(MarkPlayerOfflineCommand.of(event.playerId()), 1);
        }
    }

    private void send(PlayerPresenceCommand command, int attempt) {
        commands.send(command).whenComplete((_, error) -> {
            if (error == null) {
                return;
            }
            if (!isRoutingNotReady(error)) {
                logger.warn("Présence: commande {} en échec", command, error);
                return;
            }
            if (attempt >= MAX_ROUTING_ATTEMPTS) {
                logger.warn("Présence: commande {} abandonnée après {} tentatives (routage indisponible)", command,
                        attempt);
                return;
            }
            CompletableFuture.delayedExecutor(ROUTING_RETRY_DELAY_SECONDS, TimeUnit.SECONDS)
                    .execute(() -> send(command, attempt + 1));
        });
    }

    private static boolean isRoutingNotReady(Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (current instanceof NoHandlerForCommandException) {
                return true;
            }
        }
        return false;
    }
}
