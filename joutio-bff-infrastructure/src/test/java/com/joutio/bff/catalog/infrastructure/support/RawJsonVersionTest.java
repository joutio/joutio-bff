package com.joutio.bff.catalog.infrastructure.support;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** La version d'une ressource est lue dans son JSON brut, sans lier le reste du record. */
class RawJsonVersionTest {

    @Test
    void reads_the_version_field_among_nested_fields() {
        String json = "{\"user\":{\"id\":\"u1\",\"points\":120},\"items\":[1,2],\"version\":7}";

        assertThat(RawJsonVersion.of(json)).isEqualTo(7);
    }

    @Test
    void refuses_a_json_without_version() {
        assertThatThrownBy(() -> RawJsonVersion.of("{\"userId\":\"u1\"}"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> RawJsonVersion.of(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
