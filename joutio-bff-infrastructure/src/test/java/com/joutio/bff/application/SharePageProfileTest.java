package com.joutio.bff.application;

import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.User;
import com.joutio.identity.domain.model.UserSuspension;
import com.joutio.identity.domain.model.UserSuspensionReason;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.player.domain.model.PlayerProfile;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.Topic;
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
        stub(account(AccountStatus.ACTIVE, null),
                profile("Nadia", "Quiz addict"));

        SharePageService.SharePage page = pages.profile("u1").join();

        assertThat(page.title()).isEqualTo("Nadia te défie sur Joutio");
        assertThat(page.description()).isEqualTo("Quiz addict");
        assertThat(page.appPath()).isEqualTo("/players/u1");
    }

    @Test
    void suspendedPlayer_givesTheGenericPage() {
        stub(account(AccountStatus.SUSPENDED, Instant.now().plusSeconds(3600)),
                profile("Nadia", null));

        assertThat(pages.profile("u1").join().title()).isEqualTo("Joutio");
    }

    @Test
    void unknownPlayer_givesTheGenericPage() {
        stub(account(AccountStatus.ACTIVE, null), null);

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

    private static User account(AccountStatus status, Instant until) {
        UserSuspension suspension = status == AccountStatus.SUSPENDED ? new UserSuspension("s1", UserSuspensionReason.SPAM, null, "admin", Instant.parse("2026-01-01T00:00:00Z"), until, null, null, null, null) : null;
        return new User("u1", "u1@joutio.test", java.util.Set.of(), Instant.parse("2026-01-01T00:00:00Z"), status,
                suspension, null, null, null, null, 1);
    }

    private void stub(User status, PlayerProfile profile) {
        when(queryGateway.query(any(UserQuery.GetUserQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(status));
        when(queryGateway.query(any(ProfileQuery.GetProfileQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(profile));
    }

    private static PlayerProfile profile(String pseudonym, String bio) {
        return new PlayerProfile("u1", pseudonym, null, bio, null, null, null, 3);
    }

    private static Topic topic(TopicStatus status) {
        return Topic.builder().topicId("t1").names(Map.of(Language.FR, "Histoire")).category(TopicCategory.values()[0])
                .status(status).creatorId("creator").version(1).build();
    }
}
