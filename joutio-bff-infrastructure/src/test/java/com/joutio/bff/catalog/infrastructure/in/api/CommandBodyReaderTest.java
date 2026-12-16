package com.joutio.bff.catalog.infrastructure.in.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.shared.domain.exception.BffError;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CommandBodyReaderTest {

    record JoinRequest(@NotBlank String roomId) {
    }

    record JoinRoomCommand(String roomId, String userId) {
    }

    record ResetScoreCommand(String userId) {
    }

    private final ObjectMapper json = new ObjectMapper();
    private final CommandBodyReader bodies = new CommandBodyReader(json,
            Validation.buildDefaultValidatorFactory().getValidator());
    private final CommandDeclaration<JoinRequest> join =
            CommandDeclaration.of("join-room", JoinRequest.class, (session, body) -> new JoinRoomCommand(body.roomId(), session.userId().value()));

    @Test
    void reads_a_valid_body() throws Exception {
        assertThat(bodies.read(join, json.readTree("{\"roomId\":\"r1\"}"))).isEqualTo(new JoinRequest("r1"));
    }

    @Test
    void reads_nothing_for_a_command_without_body() {
        assertThat(bodies.read(CommandDeclaration.of("reset-score", session -> new ResetScoreCommand(session.userId().value())), null)).isNull();
    }

    @Test
    void refuses_a_missing_invalid_or_unreadable_body() {
        assertThatThrownBy(() -> bodies.read(join, null))
                .is(problem(BffError.INVALID_COMMAND_BODY));
        assertThatThrownBy(() -> bodies.read(join, json.readTree("{\"roomId\":\" \"}")))
                .is(problem(BffError.INVALID_COMMAND_BODY))
                .hasMessageContaining("roomId");
        assertThatThrownBy(() -> bodies.read(join, json.readTree("{\"roomId\":[1]}")))
                .is(problem(BffError.INVALID_COMMAND_BODY));
    }
}
