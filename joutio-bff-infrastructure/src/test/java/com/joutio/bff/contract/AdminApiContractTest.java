package com.joutio.bff.contract;

import com.fasterxml.jackson.databind.JsonNode;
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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Contrat des routes REST de la console d'exploitation ({@code /api/admin/**}, et les actions des questions et le dépôt
 * d'image qu'elle partage avec les apps) : springdoc le lit des contrôleurs et
 * l'écrit dans {@code target/openapi-admin.json}, d'où la console tire ses types.
 */
@WebMvcTest(useDefaultFilters = false, includeFilters = {
        @ComponentScan.Filter(type = FilterType.CUSTOM, classes = AdminApiControllers.class),
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = BffProblemExceptionHandler.class)})
@AutoConfigureMockMvc(addFilters = false)
@OpenApiSlice
class AdminApiContractTest {

    static final Path OUTPUT = Path.of("target", "openapi-admin.json");

    @Autowired
    private MockMvc mockMvc;

    @TestConfiguration
    static class Pushed {

        /** La console ne reçoit rien par STOMP. */
        @Bean
        PushedRecords pushedRecords() {
            return PushedRecords.none();
        }
    }

    @Test
    void writes_the_openapi_of_the_console_api() throws Exception {
        JsonNode written = OpenApiDocument.write(mockMvc, OUTPUT);

        JsonNode paths = written.path("paths");
        JsonNode schemas = written.path("components").path("schemas");
        assertThat(OpenApiDocument.paths(written)).isNotEmpty()
                .allMatch(path -> path.startsWith("/api/admin/") || path.startsWith("/api/questions/")
                        || path.equals("/api/topics/{topicId}/questions") || path.startsWith("/api/media"));
        assertThat(paths.path("/api/questions/{questionId}/reports/closure").has("put")).isTrue();
        assertThat(paths.has("/api/admin/users")).isTrue();
        assertThat(paths.has("/api/admin/users/{userId}")).isTrue();
        assertThat(paths.path("/api/admin/users/{userId}/premium").has("delete")).isTrue();
        assertThat(paths.has("/api/admin/user-report-threads/{threadId}/reports/{reportId}/resolution")).isTrue();
        assertThat(paths.has("/api/admin/questions/{questionId}")).isTrue();
        assertThat(paths.has("/api/admin/question-reports/stats")).isTrue();
        assertThat(paths.path("/api/admin/topics/{topicId}/closure").has("delete")).isTrue();
        assertThat(paths.has("/api/admin/media/stats")).isTrue();
        assertThat(paths.has("/api/admin/content-notices")).isTrue();
        assertThat(schemas.path("AdminUserRow").path("properties").path("player").path("nullable").asBoolean())
                .as("un compte sans profil n'a pas de carte").isTrue();
        assertThat(schemas.path("SuspendUserRequest").path("properties").has("durationHours")).isTrue();
        assertThat(paths.path("/api/admin/users").path("get").path("responses").path("default")
                .path("content").has(OpenApiContract.PROBLEM_JSON)).isTrue();
        assertThat(paths.path("/api/admin/users/{userId}/suspension").path("put").path("parameters")
                .findValuesAsText("name")).as("l'administrateur connecté n'est pas un paramètre")
                .containsExactly("userId");
    }
}
