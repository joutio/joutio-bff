package com.joutio.bff.application;

import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.PlayerStatusResponse;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.player.domain.model.ProfileResponse;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicResponse;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.TopicQuery;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Pages de partage d'un joueur et d'un sujet, lues sur leurs ressources. */
@SuppressWarnings("unchecked")
class SharePageProfileTest {

    private final QueryGateway queryGateway = mock(QueryGateway.class);
    private final SharePageService pages = new SharePageService(queryGateway,
            new ShareProperties("https://app.joutio.com", "store", "com.joutio.app", List.of(), List.of(), "og.png"));

    @Test
    void activePlayer_isShownWithPseudonymAndBio() {
        stub(new PlayerStatusResponse("u1", AccountStatus.ACTIVE, null, false, null, 1),
                profile("Nadia", "Quiz addict"));

        SharePageService.SharePage page = pages.profile("u1").join();

        assertThat(page.title()).isEqualTo("Nadia te défie sur Joutio");
        assertThat(page.description()).isEqualTo("Quiz addict");
        assertThat(page.appPath()).isEqualTo("/players/u1");
    }

    @Test
    void suspendedPlayer_givesTheGenericPage() {
        stub(new PlayerStatusResponse("u1", AccountStatus.SUSPENDED, Instant.now().plusSeconds(3600), false, null, 1),
                profile("Nadia", null));

        assertThat(pages.profile("u1").join().title()).isEqualTo("Joutio");
    }

    @Test
    void unknownPlayer_givesTheGenericPage() {
        stub(new PlayerStatusResponse("u1", AccountStatus.ACTIVE, null, false, null, 1), null);

        assertThat(pages.profile("u1").join().title()).isEqualTo("Joutio");
    }

    @Test
    void draftTopic_givesTheGenericPage() {
        when(queryGateway.query(any(TopicQuery.GetTopicQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(topic(TopicStatus.DRAFT)));
        assertThat(pages.topic("t1").join().appPath()).isEqualTo("/topics");

        when(queryGateway.query(any(TopicQuery.GetTopicQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(topic(TopicStatus.PUBLISHED)));
        assertThat(pages.topic("t1").join().title()).isEqualTo("Histoire sur Joutio : viens me défier !");
    }

    private void stub(PlayerStatusResponse status, ProfileResponse profile) {
        when(queryGateway.query(any(UserQuery.GetPlayerStatusQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(status));
        when(queryGateway.query(any(ProfileQuery.GetProfileQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(profile));
    }

    private static ProfileResponse profile(String pseudonym, String bio) {
        return new ProfileResponse("u1", pseudonym, null, null, bio, null, null, 3);
    }

    private static TopicResponse topic(TopicStatus status) {
        return new TopicResponse("t1", Map.of(Language.FR, "Histoire"), Map.of(), TopicCategory.values()[0], null, null,
                null, Map.of(), status, false, false, null, "creator", 1);
    }
}
