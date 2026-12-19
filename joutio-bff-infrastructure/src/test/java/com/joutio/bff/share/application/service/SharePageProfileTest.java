package com.joutio.bff.share.application.service;

import com.joutio.bff.share.application.port.out.ShareContentPort;
import com.joutio.bff.share.domain.model.ReadProfileSharePageQuery;
import com.joutio.bff.share.domain.model.ReadTopicSharePageQuery;
import com.joutio.bff.share.domain.model.ShareDefaultImage;
import com.joutio.bff.share.domain.query.SharePage;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.query.UserStatus;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.PlayerBio;
import com.joutio.player.domain.model.Pseudonym;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.TopicDescriptions;
import com.joutio.theme.domain.model.TopicName;
import com.joutio.theme.domain.model.TopicNames;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.Topic;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Pages de partage d'un joueur et d'un sujet, lues sur leurs ressources. */
class SharePageProfileTest {

    private static final UserIdentifier USER = new UserIdentifier("u1");
    private static final TopicIdentifier TOPIC = new TopicIdentifier("t1");
    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    private static final ReadProfileSharePageQuery PROFILE = new ReadProfileSharePageQuery(USER, NOW);

    private final ShareContentPort content = mock(ShareContentPort.class);
    private final SharePageService pages = new SharePageService(content, new ShareDefaultImage("og.png"));

    @Test
    void activePlayer_isShownWithPseudonymAndBio() {
        stub(status(AccountStatus.ACTIVE, null), profile("Nadia", "Quiz addict"));

        SharePage page = pages.profile(PROFILE).join();

        assertThat(page.title()).isEqualTo("Nadia te défie sur Joutio");
        assertThat(page.description()).isEqualTo("Quiz addict");
        assertThat(page.appPath()).isEqualTo("/players/u1");
    }

    @Test
    void suspendedPlayer_givesTheGenericPage() {
        stub(status(AccountStatus.SUSPENDED, NOW.plusSeconds(3600)), profile("Nadia", null));

        assertThat(pages.profile(PROFILE).join().title()).isEqualTo("Joutio");
    }

    @Test
    void anExpiredSuspension_showsThePlayerAgain() {
        stub(status(AccountStatus.SUSPENDED, NOW.minusSeconds(1)), profile("Nadia", null));

        assertThat(pages.profile(PROFILE).join().title()).isEqualTo("Nadia te défie sur Joutio");
    }

    @Test
    void unknownPlayer_givesTheGenericPage() {
        stub(status(AccountStatus.ACTIVE, null), null);

        assertThat(pages.profile(PROFILE).join().title()).isEqualTo("Joutio");
    }

    @Test
    void draftTopic_givesTheGenericPage() {
        Topic draft = topic(TopicStatus.DRAFT);
        Topic published = topic(TopicStatus.PUBLISHED);
        when(content.topic(TOPIC))
                .thenReturn(CompletableFuture.completedFuture(draft));
        assertThat(pages.topic(new ReadTopicSharePageQuery(TOPIC)).join().appPath()).isEqualTo("/topics");

        when(content.topic(TOPIC))
                .thenReturn(CompletableFuture.completedFuture(published));
        assertThat(pages.topic(new ReadTopicSharePageQuery(TOPIC)).join().title()).isEqualTo("Histoire sur Joutio : viens me défier !");
    }

    private static UserStatus status(AccountStatus status, @Nullable Instant suspendedUntil) {
        return new UserStatus(new UserIdentifier("u1"), status, suspendedUntil, false, null, 1);
    }

    private void stub(UserStatus status, @Nullable PlayerProfile profile) {
        when(content.userStatus(USER))
                .thenReturn(CompletableFuture.completedFuture(status));
        when(content.profile(new PlayerIdentifier("u1")))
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
