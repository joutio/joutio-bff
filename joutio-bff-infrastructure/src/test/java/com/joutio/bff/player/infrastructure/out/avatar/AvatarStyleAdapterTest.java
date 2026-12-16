package com.joutio.bff.player.infrastructure.out.avatar;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.joutio.bff.player.domain.model.AvatarStyle;
import com.joutio.player.domain.model.AvatarOptions;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AvatarStyleAdapterTest {

    private final AvatarStyleAdapter styles = new AvatarStyleAdapter(new ObjectMapper());

    @Test
    void reads_the_named_style() {
        assertThat(styles.styleOf(new AvatarOptions("{\"style\":\"base\",\"backgroundColor\":\"#e4e4e7\"}")))
                .contains(AvatarStyle.BASE);
        assertThat(styles.styleOf(new AvatarOptions("{\"style\":\"notionists\"}"))).contains(AvatarStyle.NOTIONISTS);
    }

    @Test
    void defaults_to_micah_without_style() {
        assertThat(styles.styleOf(new AvatarOptions("{\"seed\":\"abc\"}"))).contains(AvatarStyle.MICAH);
    }

    @Test
    void finds_nothing_in_malformed_options_or_an_unknown_style() {
        assertThat(styles.styleOf(new AvatarOptions("not-json"))).isEmpty();
        assertThat(styles.styleOf(new AvatarOptions("[1]"))).isEmpty();
        assertThat(styles.styleOf(new AvatarOptions("{\"style\":\"pixel-art\"}"))).isEmpty();
    }
}
