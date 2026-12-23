package com.joutio.bff.contract;

import com.fasterxml.jackson.databind.JsonNode;
import com.joutio.bff.channel.RoomPresence;
import com.joutio.bff.feed.FeedSignal;
import com.joutio.bff.shared.infrastructure.in.api.BffProblemExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Contrat des routes REST des apps joueur (écrans et actions) : springdoc le lit des contrôleurs et l'écrit dans
 * {@code target/openapi.json}, d'où {@code @joutio/client} tire ses types.
 */
@WebMvcTest(useDefaultFilters = false, includeFilters = {
        @ComponentScan.Filter(type = FilterType.CUSTOM, classes = ClientApiControllers.class),
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = BffProblemExceptionHandler.class)})
@AutoConfigureMockMvc(addFilters = false)
@OpenApiSlice
class ApiContractTest {

    static final Path OUTPUT = Path.of("target", "openapi.json");

    @Autowired
    private MockMvc mockMvc;

    @TestConfiguration
    static class Pushed {

        /**
         * Les records poussés par STOMP que les routes REST ne décrivent pas : le signal du fil et le refus d'entrée dans
         * un salon. Les toasts ({@code NotificationItem}) et les états du canal de jeu sont déjà ceux des écrans.
         */
        @Bean
        PushedRecords pushedRecords() {
            return new PushedRecords(List.of(FeedSignal.class, RoomPresence.Refusal.class));
        }
    }

    @Test
    void writes_the_openapi_of_the_player_api() throws Exception {
        JsonNode written = OpenApiDocument.write(mockMvc, OUTPUT);

        JsonNode schemas = written.path("components").path("schemas");
        assertThat(written.path("paths").has("/api/screens/challenges")).isTrue();
        assertThat(written.path("paths").has("/api/challenges/{challengeId}/acceptance")).isTrue();
        assertThat(written.path("paths").has("/api/screens/rooms/{roomId}")).isTrue();
        assertThat(written.path("paths").has("/api/screens/matchmakings/{matchmakingId}")).isTrue();
        assertThat(written.path("paths").has("/api/screens/games/{gameId}")).isTrue();
        assertThat(written.path("paths").has("/api/screens/games/{gameId}/result")).isTrue();
        assertThat(written.path("paths").has("/api/rooms")).isTrue();
        assertThat(written.path("paths").has("/api/matchmakings/{matchmakingId}")).isTrue();
        assertThat(written.path("paths").has("/api/games/{gameId}/rounds/{round}/answer")).isTrue();
        assertThat(written.path("paths").has("/api/screens/workshop/{topicId}/questions")).isTrue();
        assertThat(written.path("paths").has("/api/questions/{questionId}/reports/closure")).isTrue();
        assertThat(written.path("paths").has("/api/screens/settings")).isTrue();
        assertThat(written.path("paths").has("/api/media")).isTrue();
        assertThat(written.path("paths").has("/api/clock")).isTrue();
        assertThat(written.path("paths").path("/api/topics").path("post").path("responses").has("201"))
                .as("une création répond 201").isTrue();
        assertThat(written.path("paths").path("/api/public/content-notices").path("post").path("parameters").isEmpty())
                .as("le joueur connecté facultatif n'est pas un paramètre").isTrue();
        assertThat(schemas.path("CreateRoomRequest").path("properties").has("difficultyOnlyForBot"))
                .as("une règle de validation n'est pas un champ").isFalse();
        assertThat(schemas.path("FeedSignal").path("properties").path("type").path("enum").toString())
                .contains("WORKSHOP");
        assertThat(schemas.path("RoomPresenceRefusal").path("required").toString()).contains("roomId", "problem");
        assertThat(schemas.path("QuestionView").path("properties").path("answers").path("properties").has("A"))
                .as("une map à clés d'enum est décrite par ses clés").isTrue();
        assertThat(written.path("paths").path("/api/me/push-devices/{installationId}").path("put").path("parameters")
                .findValuesAsText("in")).containsExactly("path");
        assertThat(OpenApiDocument.paths(written)).noneMatch(path -> path.startsWith("/api/queries")
                || path.startsWith("/api/commands") || path.startsWith("/api/admin"));
        assertThat(schemas.path("DuelRound").path("properties").path("question").path("nullable").asBoolean())
                .as("la question reste masquée avant son affichage").isTrue();
        assertThat(schemas.path("ChallengeItem").path("required").toString()).contains("challengeId", "remindableAt");
        assertThat(schemas.path("ChallengeItem").path("properties").path("remindableAt").path("nullable").asBoolean())
                .isTrue();
        assertThat(written.path("paths").path("/api/screens/shell").path("get").path("parameters").isMissingNode())
                .as("le joueur connecté n'est pas un paramètre").isTrue();
        assertThat(written.path("paths").path("/api/screens/shell").path("get").path("responses").path("default")
                .path("content").has(OpenApiContract.PROBLEM_JSON)).isTrue();
    }
}
