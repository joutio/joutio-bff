package com.joutio.bff.application.query;

import com.joutio.bff.application.command.Caller;
import com.joutio.bff.application.problem.BffError;
import com.joutio.bff.application.problem.BffProblem;
import jakarta.validation.Validation;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class ReadsTest {

    enum Sort {
        RECENT,
        SCORE
    }

    record Params(@NotBlank String userId,
                  @Nullable Sort sort,
                  @Nullable @Max(100) Integer size,
                  @Nullable List<String> ids,
                  @Nullable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from) {

        Params {
            size = Objects.requireNonNullElse(size, 20);
        }
    }

    private static final Caller PLAYER = new Caller("me", false);

    private final Reads reads = new Reads(
            List.of(
                    Read.one("echo", Params.class, Params.class)
                            .prepared((_, params) -> CompletableFuture.completedFuture(params)),
                    Read.one("staff", Read.NoParams.class, String.class)
                            .prepared((user, _) -> CompletableFuture.completedFuture(user))
                            .admin()),
            mock(QueryGateway.class),
            Validation.buildDefaultValidatorFactory().getValidator());

    @Test
    void binds_typed_parameters_and_their_defaults() {
        Object params = read("echo", Map.of("userId", List.of("u1"), "sort", List.of("SCORE")));

        assertThat(params).isEqualTo(new Params("u1", Sort.SCORE, 20, null, null));
    }

    @Test
    void binds_a_list_written_with_commas_or_repeated_and_an_iso_date() {
        Object commas = read("echo", Map.of("userId", List.of("u1"), "ids", List.of("a,b")));
        Object repeated = read("echo", Map.of(
                "userId", List.of("u1"),
                "ids", List.of("a", "b"),
                "from", List.of("2026-12-10")));

        assertThat(((Params) commas).ids()).containsExactly("a", "b");
        assertThat(((Params) repeated).ids()).containsExactly("a", "b");
        assertThat(((Params) repeated).from()).isEqualTo(LocalDate.of(2026, 12, 10));
    }

    @Test
    void refuses_a_missing_unreadable_or_out_of_range_parameter() {
        assertRefused(Map.of(), "userId");
        assertRefused(Map.of("userId", List.of("u1"), "sort", List.of("OLDEST")), "sort");
        assertRefused(Map.of("userId", List.of("u1"), "size", List.of("101")), "size");
    }

    @Test
    void keeps_an_admin_read_to_administrators() {
        assertThatThrownBy(() -> read("staff", Map.of()))
                .isInstanceOf(CompletionException.class)
                .cause()
                .extracting(cause -> ((BffProblem) cause).error())
                .isEqualTo(BffError.QUERY_FORBIDDEN);
        assertThat(reads.read("staff", new Caller("admin", true), Map.of()).join()).isEqualTo("admin");
    }

    private Object read(String name, Map<String, List<String>> params) {
        return reads.read(name, PLAYER, params).join();
    }

    private void assertRefused(Map<String, List<String>> params, String parameter) {
        assertThatThrownBy(() -> read("echo", params))
                .isInstanceOf(CompletionException.class)
                .cause()
                .isInstanceOfSatisfying(BffProblem.class, problem -> {
                    assertThat(problem.error()).isEqualTo(BffError.INVALID_REQUEST_PARAMETER);
                    assertThat(problem.getContext()).containsEntry("parameter", parameter);
                });
    }
}
