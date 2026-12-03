package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.command.Caller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.joutio.bff.application.PremiumAccessPolicy;
import com.joutio.bff.application.TopicCreationLimitPolicy;
import com.joutio.bff.application.query.Access;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.model.QuestionPatch;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.model.TopicTeamRole;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

class TopicCatalogTest {

    private final TopicCatalog catalog = new TopicCatalog();
    private final PremiumAccessPolicy premium = mock(PremiumAccessPolicy.class);
    private final TopicCreationLimitPolicy limits = mock(TopicCreationLimitPolicy.class);

    @Test
    void editTopic_carriesThePatchAndThePreparedPremium() {
        when(premium.premium("u1")).thenReturn(CompletableFuture.completedFuture(true));
        when(limits.ensureEditable("t1")).thenReturn(CompletableFuture.completedFuture(null));

        Object command = catalog.editTopic(premium, limits).command(Caller.player("u1"), new TopicCatalog.EditTopicRequest("t1",
                Map.of(Language.EN, "Movies"), null, null, null, "", null, null)).toCompletableFuture().join();

        TopicCommand.EditTopicCommand edit = (TopicCommand.EditTopicCommand) command;
        assertThat(edit.requester()).isEqualTo(Requester.player("u1", true));
        assertThat(edit.patch().names()).containsEntry(Language.EN, "Movies");
        assertThat(edit.patch().bannerUrl()).isEmpty();
    }

    @Test
    void setTopicMember_preparesThePremiumOfBothPlayers() {
        when(premium.premium("owner")).thenReturn(CompletableFuture.completedFuture(true));
        when(premium.premium("member")).thenReturn(CompletableFuture.completedFuture(false));

        Object command = catalog.setTopicMember(premium).command(Caller.player("owner"),
                new TopicCatalog.TopicMemberRequest("t1", "member", TopicTeamRole.ADMIN)).toCompletableFuture().join();

        assertThat(command).isEqualTo(new TopicCommand.SetTopicMemberCommand("t1", Requester.player("owner", true),
                "member", TopicTeamRole.ADMIN, false));
    }

    @Test
    void editQuestion_isRefusedWhenTheTopicIsFrozen() {
        when(limits.ensureQuestionEditable("q1")).thenReturn(CompletableFuture.failedFuture(
                new IllegalStateException("frozen")));

        CompletableFuture<?> command = catalog.editQuestion(premium, limits).command(Caller.player("u1"),
                        new TopicCatalog.EditQuestionRequest("q1",
                                Map.of(Language.FR, new QuestionPatch.Content("Ville ?", null, null)), null, null))
                .toCompletableFuture();

        assertThat(command).isCompletedExceptionally();
    }

    @Test
    void approveQuestion_isSentAsThePlayer() {
        when(premium.premium("u1")).thenReturn(CompletableFuture.completedFuture(false));

        Object command = catalog.approveQuestion(premium).command(Caller.player("u1"), new TopicCatalog.QuestionRequest("q1", null))
                .toCompletableFuture().join();

        assertThat(command).isEqualTo(new QuestionCommand.ApproveQuestionCommand("q1", Requester.player("u1", false)));
    }

    @Test
    void questionReportThreadsAndFollows_areReadByTheirViewerOnly() {
        assertThat(catalog.questionReportThread().canSubscribe("u1", "u1:q1")).isTrue();
        assertThat(catalog.questionReportThread().canSubscribe("u2", "u1:q1")).isFalse();
        assertThat(catalog.topicFollow().canSubscribe("u1", "u1:t1")).isTrue();
        assertThat(catalog.topicFollow().canSubscribe("u2", "u1:t1")).isFalse();
        assertThat(catalog.topic().whole()).isFalse();
        assertThat(Access.AUTHENTICATED.allows("u1", "t1")).isTrue();
    }

    @Test
    void editQuestion_bypassesTheLimitsAndActsAsStaffForAnAdministrator() {
        Object command = catalog.editQuestion(premium, limits).command(new Caller("admin-1", true),
                new TopicCatalog.EditQuestionRequest("q1", null, null, null)).toCompletableFuture().join();

        assertThat(((QuestionCommand.EditQuestionCommand) command).requester()).isEqualTo(Requester.staff("admin-1"));
        org.mockito.Mockito.verifyNoInteractions(premium, limits);
    }
}
