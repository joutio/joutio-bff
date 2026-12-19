package com.joutio.bff.catalog.infrastructure.in.declaration.topic;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.catalog.domain.declaration.Access;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.AddTopicMemberRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.ApproveQuestionRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.QuestionAnswerInput;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.QuestionContentInput;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.UpdateQuestionContentRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.UpdateTopicNameRequest;
import com.joutio.bff.topic.FakeAuthorPort;
import com.joutio.bff.topic.application.service.AuthorService;
import com.joutio.bff.topic.application.service.MemberPremiumService;
import com.joutio.bff.topic.domain.model.TopicPlan;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.model.TopicName;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.model.TopicTeamRole;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;

class TopicCatalogTest {

    private final TopicCatalog catalog = new TopicCatalog();
    private final FakeAuthorPort authors = new FakeAuthorPort();
    private final AuthorService requesters = new AuthorService(authors);
    private final AuthorService quotas = requesters;
    private final MemberPremiumService memberPremium =
            new MemberPremiumService(_ -> CompletableFuture.completedFuture(false));

    @Test
    void updateTopicName_carriesTheNameAndThePreparedPremium() {
        Object command = catalog.updateTopicName(quotas)
                .command(TestSessions.premium("u1"), new UpdateTopicNameRequest("t1", Language.EN, "Movies"))
                .toCompletableFuture()
                .join();

        TopicCommand.UpdateTopicNameCommand update = (TopicCommand.UpdateTopicNameCommand) command;
        assertThat(update.requester()).isEqualTo(Requester.player(new PlayerIdentifier("u1"), true));
        assertThat(update.name()).isEqualTo(new TopicName("Movies"));
    }

    @Test
    void addTopicMember_preparesThePremiumOfBothPlayers() {
        Object command = catalog.addTopicMember(requesters, memberPremium)
                .command(TestSessions.premium("owner"), new AddTopicMemberRequest("t1", "member", TopicTeamRole.ADMIN))
                .toCompletableFuture()
                .join();

        TopicCommand.AddTopicMemberCommand add = (TopicCommand.AddTopicMemberCommand) command;
        assertThat(add.requester()).isEqualTo(Requester.player(new PlayerIdentifier("owner"), true));
        assertThat(add.memberPremium()).isFalse();
    }

    @Test
    void updateQuestionContent_isRefusedWhenTheTopicIsFrozen() {
        authors.plan = frozenTopic();

        CompletableFuture<?> command = catalog.updateQuestionContent(quotas)
                .command(TestSessions.player("u1"), new UpdateQuestionContentRequest("q1", content()))
                .toCompletableFuture();

        assertThat(command).isCompletedExceptionally();
    }

    @Test
    void approveQuestion_isSentAsThePlayer() {
        Object command = catalog.approveQuestion(requesters)
                .command(TestSessions.player("u1"), new ApproveQuestionRequest("q1"))
                .toCompletableFuture()
                .join();

        QuestionCommand.ApproveQuestionCommand approve = (QuestionCommand.ApproveQuestionCommand) command;
        assertThat(approve.requester()).isEqualTo(Requester.player(new PlayerIdentifier("u1"), false));
    }

    @Test
    void questionReportThreadsAndFollows_areReadByTheirViewerOnly() {
        SessionPlayer u1 = TestSessions.player("u1");
        SessionPlayer u2 = TestSessions.player("u2");

        assertThat(catalog.questionReportThread().canSubscribe(u1, "u1:q1")).isTrue();
        assertThat(catalog.questionReportThread().canSubscribe(u2, "u1:q1")).isFalse();
        assertThat(catalog.topicFollow().canSubscribe(u1, "u1:t1")).isTrue();
        assertThat(catalog.topicFollow().canSubscribe(u2, "u1:t1")).isFalse();
        assertThat(Access.AUTHENTICATED.allows(u1, "t1")).isTrue();
    }

    @Test
    void updateQuestionContent_bypassesTheLimitsAndActsAsStaffForAnAdministrator() {
        authors.plan = frozenTopic();

        Object command = catalog.updateQuestionContent(quotas)
                .command(TestSessions.admin("admin-1"), new UpdateQuestionContentRequest("q1", content()))
                .toCompletableFuture()
                .join();

        QuestionCommand.UpdateQuestionContentCommand update = (QuestionCommand.UpdateQuestionContentCommand) command;
        assertThat(update.requester()).isEqualTo(Requester.staff(new PlayerIdentifier("admin-1")));
    }

    /** Un sujet publié d'un créateur gratuit au-delà du plafond gratuit : gelé. */
    private static Optional<TopicPlan> frozenTopic() {
        return Optional.of(new TopicPlan(
                new TopicIdentifier("t1"),
                new PlayerIdentifier("creator"),
                TopicStatus.PUBLISHED,
                false,
                2));
    }

    private static QuestionContentInput content() {
        return new QuestionContentInput(Language.FR, "Ville ?", List.of(
                new QuestionAnswerInput(QuestionChoice.A, "Paris"),
                new QuestionAnswerInput(QuestionChoice.B, "Lyon"),
                new QuestionAnswerInput(QuestionChoice.C, "Nice"),
                new QuestionAnswerInput(QuestionChoice.D, "Lille")), null);
    }
}
