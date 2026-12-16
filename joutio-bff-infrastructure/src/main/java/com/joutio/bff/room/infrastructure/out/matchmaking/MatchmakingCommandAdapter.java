package com.joutio.bff.room.infrastructure.out.matchmaking;

import com.joutio.bff.room.application.port.out.MatchmakingCommandPort;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.microservice.core.domain.exception.BaseProblem;
import com.joutio.microservice.core.domain.exception.ProblemCategory;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.HandlerExecutionException;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * Les commandes de présence par le bus de commandes de matchmaking. Un refus de matchmaking revient du bus en
 * {@link HandlerExecutionException} ; il est rétabli en problème ({@link BaseProblem}), que l'application sait lire.
 */
@Component
@SecondaryAdapter
public class MatchmakingCommandAdapter implements MatchmakingCommandPort {

    private final CommandGateway commandGateway;

    public MatchmakingCommandAdapter(CommandGateway commandGateway) {
        this.commandGateway = commandGateway;
    }

    @Override
    public CompletableFuture<Void> enter(RoomCommand.EnterRoomCommand command) {
        return send(command);
    }

    @Override
    public CompletableFuture<Void> leave(RoomCommand.LeaveRoomCommand command) {
        return send(command);
    }

    @Override
    public CompletableFuture<Void> cancel(MatchmakingCommand.CancelMatchmakingCommand command) {
        return send(command);
    }

    private CompletableFuture<Void> send(Object command) {
        CompletableFuture<Void> sent = commandGateway.send(command).thenAccept(_ -> {
        });
        return sent.exceptionallyCompose(failure -> CompletableFuture.failedFuture(relayed(failure)));
    }

    /** Le refus d'un service, rétabli depuis les détails du bus ; tout autre échec, tel quel. */
    private static Throwable relayed(Throwable failure) {
        Throwable cause = failure;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof HandlerExecutionException remote
                && remote.getDetails().orElse(null) instanceof Map<?, ?> details) {
            return new RelayedProblem(details);
        }
        return failure;
    }

    /** Le problème d'un service relayé par le bus : seuls son type, son titre et son détail sont relus. */
    private static final class RelayedProblem extends BaseProblem {

        RelayedProblem(Map<?, ?> details) {
            super(
                    Objects.toString(details.get("type"), null),
                    ProblemCategory.BUSINESS_INVALID_COMMAND,
                    Objects.toString(details.get("title"), null),
                    Objects.toString(details.get("detail"), null),
                    Map.of());
        }
    }
}
