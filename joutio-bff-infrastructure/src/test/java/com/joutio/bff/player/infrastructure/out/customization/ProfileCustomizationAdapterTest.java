package com.joutio.bff.player.infrastructure.out.customization;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.joutio.bff.account.TestSessions;
import com.joutio.bff.player.application.aggregate.ProfileCustomization;
import com.joutio.bff.player.domain.command.ProfileCustomizationCommand.UpdateAvatarCommand;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.player.domain.model.AvatarOptions;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Le style d'avatar est lu dans les options JSON de la commande ({@code micah} sans style nommé) ; des options
 * illisibles ou un style inconnu ne nomment aucun style. Un joueur gratuit sans récompense ni titre.
 */
class ProfileCustomizationAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private final QueryGateway gateway = mock(QueryGateway.class);
    private final ProfileCustomizationAdapter adapter = new ProfileCustomizationAdapter(gateway, new ObjectMapper());

    @Test
    void the_named_style_is_read() {
        noRewardNorTitle();

        assertThatNoException().isThrownBy(() -> customization("{\"style\":\"base\",\"backgroundColor\":\"#e4e4e7\"}")
                .handle(update("{\"style\":\"base\",\"backgroundColor\":\"#e4e4e7\"}")));
        assertThatThrownBy(() -> customization("{\"style\":\"notionists\"}").handle(update("{\"style\":\"notionists\"}")))
                .is(problem(BffError.PREMIUM_REQUIRED));
    }

    @Test
    void micah_is_the_style_without_a_name() {
        noRewardNorTitle();

        assertThatThrownBy(() -> customization("{\"seed\":\"abc\"}").handle(update("{\"seed\":\"abc\"}")))
                .is(problem(BffError.MICAH_LOCKED));
    }

    @Test
    void malformed_options_or_an_unknown_style_name_no_style() {
        noRewardNorTitle();

        for (String options : new String[]{"not-json", "[1]", "{\"style\":\"pixel-art\"}"}) {
            assertThatThrownBy(() -> customization(options).handle(update(options)))
                    .is(problem(BffError.INVALID_AVATAR_OPTIONS));
        }
    }

    @SuppressWarnings("unchecked")
    private void noRewardNorTitle() {
        when(gateway.query(any(), any(ResponseType.class))).thenReturn(CompletableFuture.completedFuture(null));
    }

    private ProfileCustomization customization(String options) {
        return adapter.customization(update(options)).join();
    }

    private static UpdateAvatarCommand update(String options) {
        return new UpdateAvatarCommand(TestSessions.player("u1"), new AvatarOptions(options), NOW);
    }
}
