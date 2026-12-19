package com.joutio.bff.report.infrastructure.out.reporter;

import com.joutio.bff.report.application.aggregate.Reporter;
import com.joutio.bff.report.application.port.out.ReporterPort;
import com.joutio.bff.report.domain.command.ReporterCommand.ReportPlayerCommand;
import com.joutio.bff.report.domain.command.ReporterCommand.ReportQuestionCommand;
import com.joutio.bff.report.domain.command.ReporterCommand;
import com.joutio.bff.report.domain.model.PlayedGame;
import com.joutio.bff.report.domain.model.PlayedRound;
import com.joutio.bff.report.domain.model.ReportTargets;
import com.joutio.bff.report.domain.model.ReportedPlayer;
import com.joutio.bff.report.domain.model.ReportedQuestion;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameParticipant;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.game.domain.query.GameRound;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.UserReportSnapshot;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.ImageAlt;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.QuestionAnswers;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.QuestionContent;
import com.joutio.theme.domain.model.QuestionContents;
import com.joutio.theme.domain.model.QuestionReportSnapshot;
import com.joutio.theme.domain.model.QuestionText;
import com.joutio.theme.domain.query.Question;
import com.joutio.theme.domain.query.QuestionQuery;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Compose ce que lit un signalement, par le bus de requêtes : question et sujet (theme), compte (identity) et profil
 * (player) du joueur visé, partie (game). Traduit les records servis en value objects du contexte report.
 */
@Component
@SecondaryAdapter
public class ReporterAdapter implements ReporterPort {

    private final QueryGateway queryGateway;

    public ReporterAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<Reporter> reporter(ReporterCommand command) {
        CompletableFuture<List<ReportedQuestion>> questions = CompletableFuture.completedFuture(List.of());
        CompletableFuture<List<ReportedPlayer>> players = CompletableFuture.completedFuture(List.of());
        CompletableFuture<List<PlayedGame>> games = CompletableFuture.completedFuture(List.of());
        switch (command) {
            case ReportQuestionCommand question -> {
                questions = question(question.questionId());
                games = game(question.gameId());
            }
            case ReportPlayerCommand player -> {
                players = player(player.targetId());
                if (player.gameId() != null) {
                    games = game(player.gameId());
                }
            }
        }
        CompletableFuture<List<ReportedQuestion>> questionsRead = questions;
        CompletableFuture<List<ReportedPlayer>> playersRead = players;
        CompletableFuture<List<PlayedGame>> gamesRead = games;
        return CompletableFuture.allOf(questionsRead, playersRead, gamesRead).thenApply(_ -> Reporter.restore(
                command.reporterId(),
                new ReportTargets(questionsRead.join(), playersRead.join(), gamesRead.join())));
    }

    /** Le sujet n'est lu que pour une question trouvée ; un sujet introuvable laisse le créateur absent. */
    private CompletableFuture<List<ReportedQuestion>> question(QuestionIdentifier questionId) {
        return queryGateway.query(
                        new QuestionQuery.GetQuestionQuery(questionId),
                        QueryResponseTypes.instanceOf(Question.class))
                .thenCompose(question -> {
                    if (question == null) {
                        return CompletableFuture.completedFuture(List.<ReportedQuestion>of());
                    }
                    return topic(question.topicId()).thenApply(topic -> List.of(reportedQuestion(question, topic)));
                });
    }

    /** Un profil absent ou illisible ne bloque pas le signalement : il part sans instantané. */
    private CompletableFuture<List<ReportedPlayer>> player(UserIdentifier targetId) {
        CompletableFuture<@Nullable UserAccount> account = queryGateway.query(
                new UserQuery.GetUserQuery(targetId),
                QueryResponseTypes.instanceOf(UserAccount.class));
        CompletableFuture<@Nullable PlayerProfile> profile = queryGateway.query(
                        new ProfileQuery.GetProfileQuery(new PlayerIdentifier(targetId.value())),
                        QueryResponseTypes.instanceOf(PlayerProfile.class))
                .exceptionally(_ -> null);
        return account.thenCombine(profile, (found, publicProfile) -> {
            if (found == null) {
                return List.<ReportedPlayer>of();
            }
            return List.of(new ReportedPlayer(targetId, found.status(), profileSnapshot(publicProfile)));
        });
    }

    /** La partie ; aucune tant que game ne l'a pas projetée. */
    private CompletableFuture<List<PlayedGame>> game(GameIdentifier gameId) {
        return queryGateway.query(
                        new GameQuery.GetGameQuery(gameId),
                        QueryResponseTypes.instanceOf(Game.class))
                .thenApply(game -> Optional.ofNullable(game).map(ReporterAdapter::playedGame).stream().toList());
    }

    private CompletableFuture<@Nullable Topic> topic(TopicIdentifier topicId) {
        return queryGateway.query(
                new TopicQuery.GetTopicQuery(topicId),
                QueryResponseTypes.instanceOf(Topic.class));
    }

    private static ReportedQuestion reportedQuestion(Question question, @Nullable Topic topic) {
        com.joutio.theme.domain.identifier.PlayerIdentifier topicCreatorId = null;
        if (topic != null) {
            topicCreatorId = topic.creatorId();
        }
        return new ReportedQuestion(question.questionId(), question.topicId(), topicCreatorId);
    }

    private static @Nullable UserReportSnapshot profileSnapshot(@Nullable PlayerProfile profile) {
        if (profile == null) {
            return null;
        }
        String avatarOptions = null;
        if (profile.avatarOptions() != null) {
            avatarOptions = profile.avatarOptions().value();
        }
        return new UserReportSnapshot(profile.pseudonym().value(), avatarOptions);
    }

    private static PlayedGame playedGame(Game game) {
        Set<UserIdentifier> participants = game.participants()
                .stream()
                .map(ReporterAdapter::userOf)
                .collect(Collectors.toSet());
        List<PlayedRound> rounds = game.rounds()
                .stream()
                .map(ReporterAdapter::playedRound)
                .toList();
        return new PlayedGame(
                game.gameId(),
                game.status(),
                participants,
                new TopicIdentifier(game.topicId().value()),
                rounds);
    }

    private static UserIdentifier userOf(GameParticipant participant) {
        return new UserIdentifier(participant.playerId().value());
    }

    private static PlayedRound playedRound(GameRound round) {
        QuestionIdentifier questionId = new QuestionIdentifier(round.questionId().value());
        return new PlayedRound(questionId, questionSnapshot(round));
    }

    /** La question telle qu'elle a été jouée : le contenu figé dans sa manche. */
    private static QuestionReportSnapshot questionSnapshot(GameRound round) {
        Map<Language, QuestionContent> contents = new EnumMap<>(Language.class);
        round.translations().values().forEach((language, played) -> {
            Map<QuestionChoice, String> answers = new EnumMap<>(QuestionChoice.class);
            played.answers().values().forEach((choice, text) -> answers.put(QuestionChoice.valueOf(choice.name()), text));
            ImageAlt imageAlt = null;
            if (played.imageAlt() != null) {
                imageAlt = new ImageAlt(played.imageAlt().value());
            }
            QuestionContent content = new QuestionContent(
                    language,
                    new QuestionText(played.text().value()),
                    new QuestionAnswers(answers),
                    imageAlt);
            contents.put(language, content);
        });
        MediaUrl imageUrl = null;
        if (round.imageUrl() != null) {
            imageUrl = new MediaUrl(round.imageUrl().value());
        }
        QuestionChoice correctAnswer = QuestionChoice.valueOf(round.correctAnswer().name());
        return new QuestionReportSnapshot(new QuestionContents(contents), correctAnswer, imageUrl);
    }
}
