package com.joutio.bff.screen.shared;

import com.joutio.microservice.core.infrastructure.in.api.request.PageRequest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ScreenPagesTest {

    @Test
    void without_parameters_the_first_page_of_twenty_is_asked() {
        assertThat(ScreenPages.of(null, null)).isEqualTo(new PageRequest(0, ScreenPages.DEFAULT_SIZE));
    }

    @Test
    void an_empty_page_keeps_the_page_asked() {
        assertThat(ScreenPages.empty(new PageRequest(2, 10)))
                .satisfies(page -> {
                    assertThat(page.pageNumber()).isEqualTo(2);
                    assertThat(page.pageSize()).isEqualTo(10);
                    assertThat(page.totalElements()).isZero();
                    assertThat(page.empty()).isTrue();
                });
    }
}
