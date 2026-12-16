package com.joutio.bff.catalog.infrastructure.in.api;

import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.shared.domain.exception.BffProblem;
import jakarta.validation.Validation;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReadParamsBinderTest {

    enum Sort {
        RECENT,
        SCORE
    }

    record EchoRequest(@NotBlank String userId,
                  @Nullable Sort sort,
                  @Nullable @Max(100) Integer size,
                  @Nullable List<String> ids,
                  @Nullable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from) {

        EchoRequest {
            size = Objects.requireNonNullElse(size, 20);
        }
    }

    private final ReadParamsBinder binder = new ReadParamsBinder(Validation.buildDefaultValidatorFactory().getValidator());
    private final QueryDeclaration<EchoRequest> echo = QueryDeclaration.one("echo", EchoRequest.class, EchoRequest.class)
            .prepared((_, params) -> CompletableFuture.completedFuture(params));

    @Test
    void binds_typed_parameters_and_their_defaults() {
        EchoRequest params = binder.bind(echo, Map.of("userId", List.of("u1"), "sort", List.of("SCORE")));

        assertThat(params).isEqualTo(new EchoRequest("u1", Sort.SCORE, 20, null, null));
    }

    @Test
    void binds_a_list_written_with_commas_or_repeated_and_an_iso_date() {
        EchoRequest commas = binder.bind(echo, Map.of("userId", List.of("u1"), "ids", List.of("a,b")));
        EchoRequest repeated = binder.bind(echo, Map.of(
                "userId", List.of("u1"),
                "ids", List.of("a", "b"),
                "from", List.of("2026-12-10")));

        assertThat(commas.ids()).containsExactly("a", "b");
        assertThat(repeated.ids()).containsExactly("a", "b");
        assertThat(repeated.from()).isEqualTo(LocalDate.of(2026, 12, 10));
    }

    @Test
    void refuses_a_missing_unreadable_or_out_of_range_parameter() {
        assertRefused(Map.of(), "userId");
        assertRefused(Map.of("userId", List.of("u1"), "sort", List.of("OLDEST")), "sort");
        assertRefused(Map.of("userId", List.of("u1"), "size", List.of("101")), "size");
    }

    private void assertRefused(Map<String, List<String>> params, String parameter) {
        assertThatThrownBy(() -> binder.bind(echo, params))
                .isInstanceOfSatisfying(BffProblem.class, problem -> {
                    assertThat(problem.error()).isEqualTo(BffError.INVALID_REQUEST_PARAMETER);
                    assertThat(problem.getContext()).containsEntry("parameter", parameter);
                });
    }
}
