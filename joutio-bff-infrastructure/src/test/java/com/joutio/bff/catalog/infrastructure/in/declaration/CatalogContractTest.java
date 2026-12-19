package com.joutio.bff.catalog.infrastructure.in.declaration;

import com.fasterxml.jackson.databind.JsonNode;
import com.joutio.bff.account.application.port.in.AwaitAccountDeletionUseCase;
import com.joutio.bff.account.application.port.in.ConfirmAccountDeletionUseCase;
import com.joutio.bff.catalog.application.service.TestQueries;
import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.leaderboard.application.port.in.ReadTopicLeaderboardUseCase;
import com.joutio.bff.leaderboard.application.port.in.ReadTopicRankUseCase;
import com.joutio.bff.moderation.application.port.in.SearchAdminUsersUseCase;
import com.joutio.bff.player.application.port.in.CheckPlayerBlockUseCase;
import com.joutio.bff.player.application.port.in.EquipTitleUseCase;
import com.joutio.bff.player.application.port.in.UpdateAvatarUseCase;
import com.joutio.bff.report.application.port.in.LocateQuestionReportUseCase;
import com.joutio.bff.report.application.port.in.ReadQuestionReportUseCase;
import com.joutio.bff.report.application.port.in.ReportPlayerUseCase;
import com.joutio.bff.report.application.port.in.ReportQuestionUseCase;
import com.joutio.bff.room.application.port.in.CreateBotRoomUseCase;
import com.joutio.bff.room.application.port.in.CreateChallengeUseCase;
import com.joutio.bff.room.application.port.in.CreateSharedRoomUseCase;
import com.joutio.bff.room.application.port.in.EnterMatchmakingUseCase;
import com.joutio.bff.topic.application.port.in.BrowseTopicsUseCase;
import com.joutio.bff.topic.application.port.in.CountTopicFacetsUseCase;
import com.joutio.bff.topic.application.port.in.CreateQuestionUseCase;
import com.joutio.bff.topic.application.port.in.CreateTopicUseCase;
import com.joutio.bff.topic.application.port.in.EditQuestionUseCase;
import com.joutio.bff.topic.application.port.in.EditTopicUseCase;
import com.joutio.bff.topic.application.port.in.ListEditorQuestionsUseCase;
import com.joutio.bff.topic.application.port.in.PublishTopicUseCase;
import com.joutio.bff.topic.application.port.in.ReadMemberPremiumUseCase;
import com.joutio.bff.topic.application.port.in.ReadRequesterUseCase;
import com.joutio.bff.topic.application.port.in.ReturnQuestionUseCase;
import com.joutio.bff.topic.application.port.in.SuggestTopicsAndPlayersUseCase;
import io.swagger.v3.core.util.Json;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Contrat du catalogue : génère {@code target/openapi.json} depuis les beans {@link SubscribableQueryDeclaration} et {@link CommandDeclaration} déclarés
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
        List<SubscribableQueryDeclaration<?>> queries;
        List<QueryDeclaration<?>> reads;
        List<CommandDeclaration<?>> commands;
        try (var context = new AnnotationConfigApplicationContext()) {
            // Les cas d'usage des préparations ne servent pas à décrire le contrat.
            List<Class<?>> useCases = List.of(
                    ReadRequesterUseCase.class,
                    ReadMemberPremiumUseCase.class,
                    PublishTopicUseCase.class,
                    EditTopicUseCase.class,
                    EditQuestionUseCase.class,
                    ReturnQuestionUseCase.class,
                    CreateTopicUseCase.class,
                    CreateQuestionUseCase.class,
                    CreateChallengeUseCase.class,
                    CreateSharedRoomUseCase.class,
                    CreateBotRoomUseCase.class,
                    EnterMatchmakingUseCase.class,
                    UpdateAvatarUseCase.class,
                    EquipTitleUseCase.class,
                    CheckPlayerBlockUseCase.class,
                    BrowseTopicsUseCase.class,
                    CountTopicFacetsUseCase.class,
                    SuggestTopicsAndPlayersUseCase.class,
                    ListEditorQuestionsUseCase.class,
                    ReadTopicLeaderboardUseCase.class,
                    ReadTopicRankUseCase.class,
                    ConfirmAccountDeletionUseCase.class,
                    AwaitAccountDeletionUseCase.class,
                    ReportQuestionUseCase.class,
                    ReportPlayerUseCase.class,
                    LocateQuestionReportUseCase.class,
                    ReadQuestionReportUseCase.class,
                    SearchAdminUsersUseCase.class);
            for (Class<?> useCase : useCases) {
                register(context, useCase);
            }
            context.registerBean(Clock.class, Clock::systemUTC);
            context.scan(getClass().getPackageName(),
                    "com.joutio.bff.report.infrastructure.in.declaration",
                    "com.joutio.bff.moderation.infrastructure.in.declaration");
            context.refresh();
            queries = (List) List.copyOf(context.getBeansOfType(SubscribableQueryDeclaration.class).values());
            reads = (List) List.copyOf(context.getBeansOfType(QueryDeclaration.class).values());
            commands = (List) List.copyOf(context.getBeansOfType(CommandDeclaration.class).values());
        }

        var openApi = CatalogOpenApi.of(System.getProperty("bff.version", "dev"), queries, reads, commands);
        Files.createDirectories(OUTPUT.getParent());
        Files.writeString(OUTPUT, Json.pretty(openApi));

        JsonNode written = Json.mapper().readTree(OUTPUT.toFile());
        assertThat(written.path("components").path("schemas").has("CommandResult")).isTrue();
        assertThat(written.path("components").path("schemas").path("BffErrorType").path("enum").toString())
                .contains("urn:joutio:bff:query:notFound", "urn:joutio:bff:upstream:timeout");
    }

    private static <T> void register(AnnotationConfigApplicationContext context, Class<T> type) {
        context.registerBean(type, () -> mock(type));
    }

    @Test
    void describes_each_query_with_its_value_and_each_command() {
        JsonNode openApi = Json.mapper().valueToTree(CatalogOpenApi.of("test", List.of(TestQueries.score()), List.of(), List.of(
                CommandDeclaration.of("join-room", JoinRoomRequest.class, (user, body) -> body),
                CommandDeclaration.of("reset-score", user -> user))));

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
