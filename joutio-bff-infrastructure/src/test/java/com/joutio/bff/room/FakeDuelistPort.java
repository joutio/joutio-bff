package com.joutio.bff.room;

import com.joutio.bff.room.application.aggregate.Duelist;
import com.joutio.bff.room.application.port.out.DuelistPort;
import com.joutio.bff.room.domain.command.DuelistCommand;
import com.joutio.bff.room.domain.command.DuelistCommand.CreateChallengeCommand;
import com.joutio.bff.room.domain.model.DuelLimits;
import com.joutio.bff.room.domain.model.DuelTargets;
import com.joutio.bff.room.domain.model.OpenRoom;
import com.joutio.bff.room.domain.model.OpponentStatus;
import com.joutio.bff.room.domain.model.PlayableTopic;
import com.joutio.bff.room.domain.model.RematchSource;
import com.joutio.bff.room.domain.model.TopicCoverage;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.model.TopicStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Faux {@link DuelistPort} : le duelliste de la session (Premium compris), sans salle ni blocage, chargé avec ce que
 * vise sa commande : un adversaire actif, un sujet publié et couvert, la partie d'origine réglée par le test.
 */
public final class FakeDuelistPort implements DuelistPort {

    public static final DuelLimits LIMITS = new DuelLimits(5, 5, 20, 20, 5);

    public final List<OpenRoom> openRooms = new ArrayList<>();
    public final List<GameIdentifier> rematchReads = new ArrayList<>();
    public TopicStatus topicStatus = TopicStatus.PUBLISHED;
    public Optional<RematchSource> rematch = Optional.empty();

    @Override
    public CompletableFuture<Duelist> duelist(DuelistCommand command) {
        List<OpponentStatus> opponents = List.of();
        List<RematchSource> sourceGames = List.of();
        if (command instanceof CreateChallengeCommand challenge) {
            opponents = List.of(new OpponentStatus(challenge.opponentId(), AccountStatus.ACTIVE, null, true));
            if (challenge.sourceGameId() != null) {
                rematchReads.add(challenge.sourceGameId());
                sourceGames = rematch.stream().toList();
            }
        }
        DuelTargets targets = new DuelTargets(
                List.of(new PlayableTopic(command.topicId(), topicStatus)),
                opponents,
                sourceGames,
                List.of(new TopicCoverage(command.topicId(), TopicLanguageCoverage.empty())));
        return CompletableFuture.completedFuture(Duelist.restore(
                new PlayerIdentifier(command.duelist().userId().value()),
                command.duelist().premium(),
                LIMITS,
                openRooms,
                Set.of(),
                null,
                Language.FR,
                targets));
    }
}
