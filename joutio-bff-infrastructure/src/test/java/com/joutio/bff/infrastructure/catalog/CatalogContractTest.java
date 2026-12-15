package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.service.account.AccountDeletionService;
import com.joutio.bff.application.service.game.Matchmakings;
import com.joutio.bff.application.policy.PremiumAccessPolicy;
import com.joutio.bff.application.service.player.ProfileEdits;
import com.joutio.bff.application.service.topic.QuestionReportService;
import com.joutio.bff.application.service.game.RoomService;
import com.joutio.bff.application.service.topic.TopicAuthoringService;
import com.joutio.bff.application.service.player.UserBlockService;
import com.joutio.bff.application.service.player.UserReportService;
import org.axonframework.queryhandling.QueryGateway;
import com.joutio.bff.application.policy.TopicCreationLimitPolicy;
import static org.mockito.Mockito.mock;
import com.fasterxml.jackson.databind.JsonNode;
import com.joutio.bff.application.command.Command;
import com.joutio.bff.application.query.Query;
import com.joutio.bff.application.query.Read;
import com.joutio.bff.application.query.TestQueries;
import io.swagger.v3.core.util.Json;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Contrat du catalogue : génère {@code target/openapi.json} depuis les beans {@link Query} et {@link Command} déclarés
 * dans ce paquet, et vérifie la forme de l'OpenAPI. La CI de release joint ce fichier à la release du BFF ; le client
 * en tire ses types ({@code npm run contract}).
 */
class CatalogContractTest {

    static final Path OUTPUT = Path.of("target", "openapi.json");

    record JoinRoomRequest(String roomId) {
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void writes_the_openapi_of_the_declared_catalog() throws Exception {
        List<Query<?>> queries;
        List<Read<?>> reads;
        List<Command<?>> commands;
        try (var context = new AnnotationConfigApplicationContext()) {
            // Les préparations des commandes ne servent pas à décrire le contrat.
            context.registerBean(PremiumAccessPolicy.class, () -> mock(PremiumAccessPolicy.class));
            context.registerBean(com.joutio.bff.application.service.topic.Requesters.class,
                    () -> mock(com.joutio.bff.application.service.topic.Requesters.class));
            context.registerBean(TopicCreationLimitPolicy.class, () -> mock(TopicCreationLimitPolicy.class));
            context.registerBean(AccountDeletionService.class, () -> mock(AccountDeletionService.class));
            context.registerBean(ProfileEdits.class, () -> mock(ProfileEdits.class));
            context.registerBean(UserBlockService.class, () -> mock(UserBlockService.class));
            context.registerBean(RoomService.class, () -> mock(RoomService.class));
            context.registerBean(Matchmakings.class, () -> mock(Matchmakings.class));
            context.registerBean(TopicAuthoringService.class, () -> mock(TopicAuthoringService.class));
            context.registerBean(QuestionReportService.class, () -> mock(QuestionReportService.class));
            context.registerBean(UserReportService.class, () -> mock(UserReportService.class));
            context.registerBean(QueryGateway.class, () -> mock(QueryGateway.class));
            context.registerBean(com.joutio.bff.application.service.leaderboard.LeaderboardScopeService.class,
                    () -> mock(com.joutio.bff.application.service.leaderboard.LeaderboardScopeService.class));
            context.scan(getClass().getPackageName());
            context.refresh();
            queries = (List) List.copyOf(context.getBeansOfType(Query.class).values());
            reads = (List) List.copyOf(context.getBeansOfType(Read.class).values());
            commands = (List) List.copyOf(context.getBeansOfType(Command.class).values());
        }

        var openApi = CatalogOpenApi.of(System.getProperty("bff.version", "dev"), queries, reads, commands);
        Files.createDirectories(OUTPUT.getParent());
        Files.writeString(OUTPUT, Json.pretty(openApi));

        JsonNode written = Json.mapper().readTree(OUTPUT.toFile());
        assertThat(written.path("components").path("schemas").has("CommandResult")).isTrue();
        assertThat(written.path("components").path("schemas").path("BffErrorType").path("enum").toString())
                .contains("urn:joutio:bff:query:notFound", "urn:joutio:bff:upstream:timeout");
    }

    @Test
    void describes_each_query_with_its_value_and_each_command() {
        JsonNode openApi = Json.mapper().valueToTree(CatalogOpenApi.of("test", List.of(TestQueries.score()), List.of(), List.of(
                Command.of("join-room", JoinRoomRequest.class, (user, body) -> body),
                Command.of("reset-score", user -> user))));

        JsonNode read = openApi.path("paths").path("/api/queries/score/{key}").path("get");
        assertThat(read.path("x-joutio-topic").asText()).isEqualTo("/topic/queries/score/{key}");
        assertThat(read.path("responses").path("200").path("content").path("application/json").path("schema")
                .path("$ref").asText()).isEqualTo("#/components/schemas/ScoreQueryValue");

        JsonNode schemas = openApi.path("components").path("schemas");
        assertThat(schemas.path("ScoreQueryValue").path("properties").path("payload").path("$ref").asText())
                .isEqualTo("#/components/schemas/TestQueriesScoreResponse");
        assertThat(schemas.path("TestQueriesScoreResponse").path("properties").has("points")).isTrue();
        assertThat(read.path("x-joutio-event").asText()).isEqualTo("#/components/schemas/ScoreQueryValue");

        assertThat(openApi.path("paths").path("/api/commands/join-room").path("post").path("requestBody")
                .path("content").path("application/json").path("schema").path("$ref").asText())
                .isEqualTo("#/components/schemas/CatalogContractTestJoinRoomRequest");
        assertThat(openApi.path("paths").path("/api/commands/reset-score").path("post").has("requestBody")).isFalse();
    }
}
