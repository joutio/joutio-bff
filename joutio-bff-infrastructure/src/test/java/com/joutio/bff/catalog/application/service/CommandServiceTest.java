package com.joutio.bff.catalog.application.service;

import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.application.port.out.CatalogBusPort;
import com.joutio.bff.catalog.domain.query.CommandResult;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.account.TestSessions;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CommandServiceTest {

    record JoinRequest(String roomId) {
    }

    record JoinRoomCommand(String roomId, String userId) {
    }

    record ResetScoreCommand(String userId) {
    }

    private final CatalogBusPort gateway = mock(CatalogBusPort.class);
    private final List<String> after = new ArrayList<>();
    private final CommandService commands = new CommandService(List.of(
            CommandDeclaration.of("join-room", JoinRequest.class,
                    (session, body) -> new JoinRoomCommand(body.roomId(), session.userId().value())),
            CommandDeclaration.of("reset-score", session -> new ResetScoreCommand(session.userId().value())),
            CommandDeclaration.of("close-score", session -> new ResetScoreCommand(session.userId().value())).then(session -> {
                after.add(session.userId().value());
                return CompletableFuture.completedFuture(null);
            }),
            CommandDeclaration.of("purge-score", session -> new ResetScoreCommand(session.userId().value())).admin()),
            gateway);

    @Test
    void returns_the_id_of_a_created_aggregate() throws Exception {
        when(gateway.send(anyString(), any())).thenReturn(CompletableFuture.completedFuture("room-1"));

        CommandResult result = send("join-room", TestSessions.player("u1"), new JoinRequest("r1"));

        assertThat(result.id()).isEqualTo("room-1");
    }

    @Test
    void returns_the_value_of_a_typed_identifier() throws Exception {
        when(gateway.send(anyString(), any())).thenReturn(CompletableFuture.completedFuture(new RoomIdentifier("room-1")));

        CommandResult result = send("join-room", TestSessions.player("u1"), new JoinRequest("r1"));

        assertThat(result.id()).isEqualTo("room-1");
    }

    @Test
    void answers_once_the_following_step_is_done() throws Exception {
        when(gateway.send(anyString(), any())).thenReturn(CompletableFuture.completedFuture(null));

        send("close-score", TestSessions.player("u1"), null);

        assertThat(after).containsExactly("u1");
    }

    @Test
    void sends_the_command_built_from_the_body_for_the_current_player() throws Exception {
        when(gateway.send(anyString(), any())).thenReturn(CompletableFuture.completedFuture(null));

        CommandResult result = send("join-room", TestSessions.player("u1"), new JoinRequest("r1"));

        verify(gateway).send("join-room", new JoinRoomCommand("r1", "u1"));
        assertThat(result).isEqualTo(new CommandResult(null));
    }

    @Test
    void sends_a_command_without_body() throws Exception {
        when(gateway.send(anyString(), any())).thenReturn(CompletableFuture.completedFuture(null));

        send("reset-score", TestSessions.player("u1"), null);

        verify(gateway).send("reset-score", new ResetScoreCommand("u1"));
    }

    @Test
    void refuses_an_unknown_command() {
        assertThatThrownBy(() -> commands.command("nope", TestSessions.player("u1")))
                .is(problem(BffError.UNKNOWN_COMMAND));
    }

    @Test
    void reserves_admin_commands_to_administrators() throws Exception {
        when(gateway.send(anyString(), any())).thenReturn(CompletableFuture.completedFuture(null));

        assertThatThrownBy(() -> commands.command("purge-score", TestSessions.player("u1")))
                .is(problem(BffError.COMMAND_FORBIDDEN));

        send("purge-score", TestSessions.admin("admin"), null);
        verify(gateway).send("purge-score", new ResetScoreCommand("admin"));
    }

    @Test
    void rejects_two_commands_with_the_same_name() {
        List<CommandDeclaration<?>> duplicated = List.of(
                CommandDeclaration.of("reset-score", session -> new ResetScoreCommand(session.userId().value())),
                CommandDeclaration.of("reset-score", session -> new ResetScoreCommand(session.userId().value())));

        assertThatThrownBy(() -> new CommandService(duplicated, gateway))
                .isInstanceOf(IllegalStateException.class);
    }

    @SuppressWarnings("unchecked")
    private <B> CommandResult send(String name, SessionPlayer caller, B body) throws Exception {
        CommandDeclaration<B> command = (CommandDeclaration<B>) commands.command(name, caller);
        return commands.send(command, caller, body).get();
    }
}
