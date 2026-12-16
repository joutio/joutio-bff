package com.joutio.bff.catalog.domain.declaration;

import com.joutio.bff.session.TestSessions;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AccessTest {

    @Test
    void the_viewer_of_a_relation_is_the_first_part_of_its_key() {
        assertThat(Access.VIEWER.allows(TestSessions.player("a"), "a:b")).isTrue();
        assertThat(Access.VIEWER.allows(TestSessions.player("b"), "a:b")).isFalse();
        assertThat(Access.VIEWER.allows(TestSessions.player("a"), "ab:c")).isFalse();
        assertThat(Access.VIEWER.allows(TestSessions.player("a"), "a:")).isFalse();
    }

    @Test
    void party_is_either_side_of_the_pair() {
        assertThat(Access.PARTY.allows(TestSessions.player("a"), "a:b")).isTrue();
        assertThat(Access.PARTY.allows(TestSessions.player("b"), "a:b")).isTrue();
        assertThat(Access.PARTY.allows(TestSessions.player("c"), "a:b")).isFalse();
        assertThat(Access.PARTY.allows(TestSessions.player("b"), "a:ab")).isFalse();
        assertThat(Access.PARTY.allows(TestSessions.player("b"), ":b")).isFalse();
    }
}
