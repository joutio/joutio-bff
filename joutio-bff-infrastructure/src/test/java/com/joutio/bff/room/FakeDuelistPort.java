package com.joutio.bff.room;

import com.joutio.bff.room.domain.model.DuelLimits;
import com.joutio.bff.room.domain.model.DuelistSnapshot;
import com.joutio.bff.room.domain.model.OpenRoom;
import com.joutio.bff.room.domain.model.OpponentStatus;
import com.joutio.bff.room.domain.model.PlayableTopic;
import com.joutio.bff.room.domain.model.RematchSource;
import com.joutio.bff.room.domain.port.out.DuelistPort;
import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.model.TopicStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Faux {@link DuelistPort} : le duelliste de la session (Premium compris), sans salle, un adversaire actif, des sujets publiés. */
public final class FakeDuelistPort implements DuelistPort {

    public static final DuelLimits LIMITS = new DuelLimits(5, 5, 20, 20, 5);

    public final List<OpenRoom> openRooms = new ArrayList<>();
    public final List<GameIdentifier> rematchReads = new ArrayList<>();
    public TopicStatus topicStatus = TopicStatus.PUBLISHED;
    public Optional<RematchSource> rematch = Optional.empty();

    @Override
    public CompletableFuture<DuelistSnapshot> duelist(SessionPlayer player) {
        return CompletableFuture.completedFuture(new DuelistSnapshot(
                new PlayerIdentifier(player.userId().value()),
                player.premium(),
                LIMITS,
                openRooms,
                Set.of(),
                null,
                Language.FR));
    }

    @Override
    public CompletableFuture<OpponentStatus> opponent(PlayerIdentifier opponentId) {
        return CompletableFuture.completedFuture(new OpponentStatus(opponentId, AccountStatus.ACTIVE, null, true));
    }

    @Override
    public CompletableFuture<PlayableTopic> topic(TopicIdentifier topicId) {
        return CompletableFuture.completedFuture(new PlayableTopic(topicId, topicStatus));
    }

    @Override
    public CompletableFuture<TopicLanguageCoverage> coverage(TopicIdentifier topicId) {
        return CompletableFuture.completedFuture(TopicLanguageCoverage.empty());
    }

    @Override
    public CompletableFuture<Optional<RematchSource>> rematchSource(GameIdentifier gameId) {
        rematchReads.add(gameId);
        return CompletableFuture.completedFuture(rematch);
    }
}
