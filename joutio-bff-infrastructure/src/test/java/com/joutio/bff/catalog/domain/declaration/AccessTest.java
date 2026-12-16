package com.joutio.bff.catalog.domain.declaration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AccessTest {

    @Test
    void the_viewer_of_a_relation_is_the_first_part_of_its_key() {
        assertThat(Access.VIEWER.allows("a", "a:b")).isTrue();
        assertThat(Access.VIEWER.allows("b", "a:b")).isFalse();
        assertThat(Access.VIEWER.allows("a", "ab:c")).isFalse();
        assertThat(Access.VIEWER.allows("a", "a:")).isFalse();
        assertThat(Access.VIEWER.allows(null, "a:b")).isFalse();
    }

    @Test
    void party_is_either_side_of_the_pair() {
        assertThat(Access.PARTY.allows("a", "a:b")).isTrue();
        assertThat(Access.PARTY.allows("b", "a:b")).isTrue();
        assertThat(Access.PARTY.allows("c", "a:b")).isFalse();
        assertThat(Access.PARTY.allows("b", "a:ab")).isFalse();
        assertThat(Access.PARTY.allows("b", ":b")).isFalse();
        assertThat(Access.PARTY.allows(null, "a:b")).isFalse();
    }
}
