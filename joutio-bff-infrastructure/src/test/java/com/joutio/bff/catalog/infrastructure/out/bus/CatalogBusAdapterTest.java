package com.joutio.bff.catalog.infrastructure.out.bus;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CatalogBusAdapterTest {

    record ResetScoreCommand(String userId) {
    }

    private final CommandGateway commandGateway = mock(CommandGateway.class);
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final CatalogBusAdapter bus = new CatalogBusAdapter(null, null, null, commandGateway, meters);

    @Test
    void counts_the_refusals_of_the_owner_by_command_and_problem_type() {
        ResetScoreCommand command = new ResetScoreCommand("u1");
        CommandExecutionException refusal = new CommandExecutionException("late",
                null,
                Map.of("type", "urn:joutio:game:answerAfterDeadline"));
        when(commandGateway.send(command)).thenReturn(CompletableFuture.failedFuture(refusal));

        assertThatThrownBy(() -> bus.send("reset-score", command).join());

        double refused = meters.counter("joutio.commands.refused",
                "command", "reset-score",
                "type", "urn:joutio:game:answerAfterDeadline").count();
        assertThat(refused).isEqualTo(1);
    }
}
