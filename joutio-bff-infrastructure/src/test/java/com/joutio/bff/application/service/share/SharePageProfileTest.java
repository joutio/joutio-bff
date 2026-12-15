package com.joutio.bff.application.service.share;

import com.joutio.bff.application.config.ShareProperties;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.identity.domain.query.UserStatus;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.PlayerBio;
import com.joutio.player.domain.model.Pseudonym;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.theme.domain.model.TopicDescriptions;
import com.joutio.theme.domain.model.TopicName;
import com.joutio.theme.domain.model.TopicNames;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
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
        stub(status(AccountStatus.ACTIVE, null), profile("Nadia", "Quiz addict"));

        SharePageService.SharePage page = pages.profile("u1").join();

        assertThat(page.title()).isEqualTo("Nadia te défie sur Joutio");
        assertThat(page.description()).isEqualTo("Quiz addict");
        assertThat(page.appPath()).isEqualTo("/players/u1");
    }

    @Test
    void suspendedPlayer_givesTheGenericPage() {
        stub(status(AccountStatus.SUSPENDED, Instant.now().plusSeconds(3600)), profile("Nadia", null));

        assertThat(pages.profile("u1").join().title()).isEqualTo("Joutio");
    }

    @Test
    void unknownPlayer_givesTheGenericPage() {
        stub(status(AccountStatus.ACTIVE, null), null);

        assertThat(pages.profile("u1").join().title()).isEqualTo("Joutio");
    }

    @Test
    void draftTopic_givesTheGenericPage() {
        Topic draft = topic(TopicStatus.DRAFT);
        Topic published = topic(TopicStatus.PUBLISHED);
        when(queryGateway.query(any(TopicQuery.GetTopicQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(draft));
        assertThat(pages.topic("t1").join().appPath()).isEqualTo("/topics");

        when(queryGateway.query(any(TopicQuery.GetTopicQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(published));
        assertThat(pages.topic("t1").join().title()).isEqualTo("Histoire sur Joutio : viens me défier !");
    }

    private static UserStatus status(AccountStatus status, @Nullable Instant suspendedUntil) {
        return new UserStatus(new UserIdentifier("u1"), status, suspendedUntil, false, null, 1);
    }

    private void stub(UserStatus status, @Nullable PlayerProfile profile) {
        when(queryGateway.query(any(UserQuery.GetUserStatusQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(status));
        when(queryGateway.query(any(ProfileQuery.GetProfileQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(profile));
    }

    private static PlayerProfile profile(String pseudonym, @Nullable String bio) {
        PlayerBio playerBio = null;
        if (bio != null) {
            playerBio = new PlayerBio(bio);
        }
        return new PlayerProfile(
                new PlayerIdentifier("u1"),
                new Pseudonym(pseudonym),
                null,
                playerBio,
                null,
                null,
                null,
                3);
    }

    private static Topic topic(TopicStatus status) {
        Topic topic = mock(Topic.class);
        when(topic.status()).thenReturn(status);
        when(topic.names()).thenReturn(new TopicNames(Map.of(Language.FR, new TopicName("Histoire"))));
        when(topic.descriptions()).thenReturn(TopicDescriptions.NONE);
        return topic;
    }
}
