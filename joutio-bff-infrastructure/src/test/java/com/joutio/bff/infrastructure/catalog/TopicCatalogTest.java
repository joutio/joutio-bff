package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.policy.PremiumAccessPolicy;
import com.joutio.bff.application.service.topic.Requesters;
import com.joutio.bff.application.policy.TopicCreationLimitPolicy;
import com.joutio.bff.application.command.Caller;
import com.joutio.bff.application.query.Access;
import com.joutio.bff.application.request.QuestionContentRequest;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.model.TopicName;
import com.joutio.theme.domain.model.TopicTeamRole;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TopicCatalogTest {

    private final TopicCatalog catalog = new TopicCatalog();
    private final PremiumAccessPolicy premium = mock(PremiumAccessPolicy.class);
    private final Requesters requesters = new Requesters(premium);
    private final TopicCreationLimitPolicy limits = mock(TopicCreationLimitPolicy.class);

    @Test
    void updateTopicName_carriesTheNameAndThePreparedPremium() {
        when(premium.premium("u1")).thenReturn(CompletableFuture.completedFuture(true));
        when(limits.ensureEditable("t1")).thenReturn(CompletableFuture.completedFuture(null));

        Object command = catalog.updateTopicName(requesters, limits)
                .command(Caller.player("u1"), new TopicCatalog.TopicNameRequest("t1", Language.EN, "Movies"))
                .toCompletableFuture()
                .join();

        TopicCommand.UpdateTopicNameCommand update = (TopicCommand.UpdateTopicNameCommand) command;
        assertThat(update.requester()).isEqualTo(Requester.player(new PlayerIdentifier("u1"), true));
        assertThat(update.name()).isEqualTo(new TopicName("Movies"));
    }

    @Test
    void addTopicMember_preparesThePremiumOfBothPlayers() {
        when(premium.premium("owner")).thenReturn(CompletableFuture.completedFuture(true));
        when(premium.premium("member")).thenReturn(CompletableFuture.completedFuture(false));

        Object command = catalog.addTopicMember(requesters, premium)
                .command(Caller.player("owner"), new TopicCatalog.TopicMemberRequest("t1", "member", TopicTeamRole.ADMIN))
                .toCompletableFuture()
                .join();

        TopicCommand.AddTopicMemberCommand add = (TopicCommand.AddTopicMemberCommand) command;
        assertThat(add.requester()).isEqualTo(Requester.player(new PlayerIdentifier("owner"), true));
        assertThat(add.memberPremium()).isFalse();
    }

    @Test
    void updateQuestionContent_isRefusedWhenTheTopicIsFrozen() {
        when(limits.ensureQuestionEditable("q1")).thenReturn(CompletableFuture.failedFuture(
                new IllegalStateException("frozen")));

        CompletableFuture<?> command = catalog.updateQuestionContent(requesters, limits)
                .command(Caller.player("u1"), new TopicCatalog.QuestionContentUpdateRequest("q1", content()))
                .toCompletableFuture();

        assertThat(command).isCompletedExceptionally();
    }

    @Test
    void approveQuestion_isSentAsThePlayer() {
        when(premium.premium("u1")).thenReturn(CompletableFuture.completedFuture(false));

        Object command = catalog.approveQuestion(requesters)
                .command(Caller.player("u1"), new TopicCatalog.QuestionRequest("q1", null))
                .toCompletableFuture()
                .join();

        QuestionCommand.ApproveQuestionCommand approve = (QuestionCommand.ApproveQuestionCommand) command;
        assertThat(approve.requester()).isEqualTo(Requester.player(new PlayerIdentifier("u1"), false));
    }

    @Test
    void questionReportThreadsAndFollows_areReadByTheirViewerOnly() {
        assertThat(catalog.questionReportThread().canSubscribe("u1", "u1:q1")).isTrue();
        assertThat(catalog.questionReportThread().canSubscribe("u2", "u1:q1")).isFalse();
        assertThat(catalog.topicFollow().canSubscribe("u1", "u1:t1")).isTrue();
        assertThat(catalog.topicFollow().canSubscribe("u2", "u1:t1")).isFalse();
        assertThat(Access.AUTHENTICATED.allows("u1", "t1")).isTrue();
    }

    @Test
    void updateQuestionContent_bypassesTheLimitsAndActsAsStaffForAnAdministrator() {
        Object command = catalog.updateQuestionContent(requesters, limits)
                .command(new Caller("admin-1", true), new TopicCatalog.QuestionContentUpdateRequest("q1", content()))
                .toCompletableFuture()
                .join();

        QuestionCommand.UpdateQuestionContentCommand update = (QuestionCommand.UpdateQuestionContentCommand) command;
        assertThat(update.requester()).isEqualTo(Requester.staff(new PlayerIdentifier("admin-1")));
        verifyNoInteractions(premium, limits);
    }

    private static QuestionContentRequest content() {
        return new QuestionContentRequest(Language.FR, "Ville ?", List.of(
                new QuestionContentRequest.AnswerRequest(QuestionChoice.A, "Paris"),
                new QuestionContentRequest.AnswerRequest(QuestionChoice.B, "Lyon"),
                new QuestionContentRequest.AnswerRequest(QuestionChoice.C, "Nice"),
                new QuestionContentRequest.AnswerRequest(QuestionChoice.D, "Lille")), null);
    }
}
