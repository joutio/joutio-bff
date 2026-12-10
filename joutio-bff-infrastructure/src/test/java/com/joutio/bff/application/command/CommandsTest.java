package com.joutio.bff.application.command;

import com.joutio.bff.application.problem.BffError;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotBlank;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static com.joutio.bff.application.problem.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CommandsTest {

    record JoinRequest(@NotBlank String roomId) {
    }

    record JoinRoomCommand(String roomId, String userId) {
    }

    record ResetScoreCommand(String userId) {
    }

    private final ObjectMapper json = new ObjectMapper();
    private final CommandGateway gateway = mock(CommandGateway.class);
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final List<String> after = new java.util.ArrayList<>();
    private final Commands commands = new Commands(List.of(
            Command.of("join-room", JoinRequest.class, (user, body) -> new JoinRoomCommand(body.roomId(), user)),
            Command.of("reset-score", ResetScoreCommand::new),
            Command.of("close-score", ResetScoreCommand::new).then(user -> {
                after.add(user);
                return CompletableFuture.completedFuture(null);
            }),
            Command.of("purge-score", ResetScoreCommand::new).admin()),
            gateway, json, Validation.buildDefaultValidatorFactory().getValidator(), meters);

    @Test
    void returns_the_id_of_a_created_aggregate() throws Exception {
        when(gateway.send(any())).thenReturn(CompletableFuture.completedFuture("room-1"));

        CommandResult result = commands.send("join-room", Caller.player("u1"), json.readTree("{\"roomId\":\"r1\"}")).get();

        assertThat(result.id()).isEqualTo("room-1");
    }

    @Test
    void returns_the_value_of_a_typed_identifier() throws Exception {
        when(gateway.send(any())).thenReturn(CompletableFuture.completedFuture(new RoomIdentifier("room-1")));

        CommandResult result = commands.send("join-room", Caller.player("u1"), json.readTree("{\"roomId\":\"r1\"}")).get();

        assertThat(result.id()).isEqualTo("room-1");
    }

    @Test
    void answers_once_the_following_step_is_done() throws Exception {
        when(gateway.send(any())).thenReturn(CompletableFuture.completedFuture(null));

        commands.send("close-score", Caller.player("u1"), null).get();

        assertThat(after).containsExactly("u1");
    }

    @Test
    void counts_the_refusals_of_the_owner_by_command_and_problem_type() {
        when(gateway.send(any())).thenReturn(CompletableFuture.failedFuture(new CommandExecutionException("late",
                null, java.util.Map.of("type", "urn:joutio:game:answerAfterDeadline"))));

        assertThatThrownBy(() -> commands.send("reset-score", Caller.player("u1"), null).get());

        assertThat(meters.counter("joutio.commands.refused", "command", "reset-score", "type",
                "urn:joutio:game:answerAfterDeadline").count()).isEqualTo(1);
    }

    @Test
    void sends_the_command_built_from_the_body_for_the_current_player() throws Exception {
        when(gateway.send(any())).thenReturn(CompletableFuture.completedFuture(null));

        CommandResult result = commands.send("join-room", Caller.player("u1"), json.readTree("{\"roomId\":\"r1\"}")).get();

        verify(gateway).send(new JoinRoomCommand("r1", "u1"));
        assertThat(result).isEqualTo(new CommandResult(null));
    }

    @Test
    void sends_a_command_without_body() throws Exception {
        when(gateway.send(any())).thenReturn(CompletableFuture.completedFuture(null));

        commands.send("reset-score", Caller.player("u1"), null).get();

        verify(gateway).send(new ResetScoreCommand("u1"));
    }

    @Test
    void refuses_unknown_commands_and_invalid_bodies_without_sending() throws Exception {
        assertThatThrownBy(() -> commands.send("nope", Caller.player("u1"), null).get())
                .cause().is(problem(BffError.UNKNOWN_COMMAND));
        assertThatThrownBy(() -> commands.send("join-room", Caller.player("u1"), null).get())
                .cause().is(problem(BffError.INVALID_COMMAND_BODY));
        assertThatThrownBy(() -> commands.send("join-room", Caller.player("u1"), json.readTree("{\"roomId\":\" \"}")).get())
                .cause().is(problem(BffError.INVALID_COMMAND_BODY))
                .hasMessageContaining("roomId");
        assertThatThrownBy(() -> commands.send("join-room", Caller.player("u1"), json.readTree("{\"roomId\":[1]}")).get())
                .cause().is(problem(BffError.INVALID_COMMAND_BODY));
        verifyNoInteractions(gateway);
    }

    @Test
    void reserves_admin_commands_to_administrators() throws Exception {
        when(gateway.send(any())).thenReturn(CompletableFuture.completedFuture(null));

        assertThatThrownBy(() -> commands.send("purge-score", Caller.player("u1"), null).get())
                .cause().is(problem(BffError.COMMAND_FORBIDDEN));
        verifyNoInteractions(gateway);

        commands.send("purge-score", new Caller("admin", true), null).get();
        verify(gateway).send(new ResetScoreCommand("admin"));
    }

    @Test
    void rejects_two_commands_with_the_same_name() {
        assertThatThrownBy(() -> new Commands(List.of(Command.of("reset-score", ResetScoreCommand::new),
                Command.of("reset-score", ResetScoreCommand::new),
            Command.of("purge-score", ResetScoreCommand::new).admin()), gateway, json,
                Validation.buildDefaultValidatorFactory().getValidator(), new SimpleMeterRegistry()))
                .isInstanceOf(IllegalStateException.class);
    }
}
