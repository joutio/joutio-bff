package com.joutio.bff.room.infrastructure.out.entrant;

import com.joutio.bff.room.application.port.out.RoomEntrantPort;
import com.joutio.bff.room.domain.model.RoomRules;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.PlayerName;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.TopicXp;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.progression.domain.query.TopicProgress;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Compose l'instantané du joueur qui entre, lu en parallèle chez ses propriétaires : profil et réglages (player), Elo
 * et XP du sujet (progression).
 */
@Component
@SecondaryAdapter
public class RoomEntrantAdapter implements RoomEntrantPort {

    private final QueryGateway queryGateway;

    public RoomEntrantAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<Optional<PlayerSnapshot>> entrant(PlayerIdentifier playerId, TopicIdentifier topicId) {
        com.joutio.player.domain.identifier.PlayerIdentifier player =
                new com.joutio.player.domain.identifier.PlayerIdentifier(playerId.value());
        com.joutio.progression.domain.identifier.PlayerIdentifier progressionPlayer =
                new com.joutio.progression.domain.identifier.PlayerIdentifier(playerId.value());
        com.joutio.progression.domain.identifier.TopicIdentifier progressionTopic =
                new com.joutio.progression.domain.identifier.TopicIdentifier(topicId.value());
        CompletableFuture<@Nullable PlayerProfile> profile = queryGateway.query(
                new ProfileQuery.GetProfileQuery(player),
                QueryResponseTypes.instanceOf(PlayerProfile.class));
        CompletableFuture<PlayerSettings> settings = queryGateway.query(
                new ProfileQuery.GetProfileSettingsQuery(player),
                QueryResponseTypes.instanceOf(PlayerSettings.class));
        CompletableFuture<@Nullable DuelProgress> progression = queryGateway.query(
                        new ProgressionQuery.GetDuelProgressQuery(progressionPlayer),
                        QueryResponseTypes.instanceOf(DuelProgress.class))
                .exceptionally(_ -> null);
        CompletableFuture<@Nullable TopicProgress> topicProgress = queryGateway.query(
                        new ProgressionQuery.GetTopicProgressQuery(progressionPlayer, progressionTopic),
                        QueryResponseTypes.instanceOf(TopicProgress.class))
                .exceptionally(_ -> null);
        return CompletableFuture.allOf(profile, settings, progression, topicProgress).thenApply(_ ->
                entrantOf(profile.join(), settings.join(), progression.join(), topicProgress.join()));
    }

    private static Optional<PlayerSnapshot> entrantOf(@Nullable PlayerProfile profile,
                                                       PlayerSettings settings,
                                                       @Nullable DuelProgress progression,
                                                       @Nullable TopicProgress topicProgress) {
        if (profile == null) {
            return Optional.empty();
        }
        int xp = 0;
        if (topicProgress != null) {
            xp = Math.max(0, topicProgress.xp().value());
        }
        return Optional.of(new PlayerSnapshot(
                new PlayerName(profile.pseudonym().value()),
                settings.language(),
                new TopicXp(xp),
                RoomRules.rating(progression)));
    }
}
