package com.joutio.bff.room.infrastructure.out.entrant;

import com.joutio.bff.room.application.aggregate.RoomEntrant;
import com.joutio.bff.room.application.port.out.RoomEntrantPort;
import com.joutio.bff.room.domain.command.EnterRoomCommand;
import com.joutio.bff.room.domain.model.EnteredRoom;
import com.joutio.bff.room.domain.model.PlayableTopic;
import com.joutio.bff.room.domain.model.RoomRules;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.PlayerName;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.TopicXp;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.query.RelationQuery;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.progression.domain.query.TopicProgress;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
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
    public CompletableFuture<RoomEntrant> entrant(EnterRoomCommand command) {
        PlayerIdentifier playerId = command.playerId();
        return queryGateway.query(new RoomQuery.GetRoomQuery(command.roomId()), QueryResponseTypes.instanceOf(Room.class))
                .thenCompose(room -> {
                    if (room == null) {
                        return CompletableFuture.completedFuture(
                                RoomEntrant.restore(playerId, Optional.empty(), Set.of(), Optional.empty()));
                    }
                    return entrantIn(playerId, room);
                });
    }

    /** Le sujet de la salle, les relations de blocage et l'instantané du joueur, lus en parallèle. */
    private CompletableFuture<RoomEntrant> entrantIn(PlayerIdentifier playerId, Room room) {
        com.joutio.player.domain.identifier.PlayerIdentifier player =
                new com.joutio.player.domain.identifier.PlayerIdentifier(playerId.value());
        com.joutio.progression.domain.identifier.PlayerIdentifier progressionPlayer =
                new com.joutio.progression.domain.identifier.PlayerIdentifier(playerId.value());
        com.joutio.progression.domain.identifier.TopicIdentifier progressionTopic =
                new com.joutio.progression.domain.identifier.TopicIdentifier(room.topicId().value());
        CompletableFuture<@Nullable Topic> topic = queryGateway.query(
                new TopicQuery.GetTopicQuery(new com.joutio.theme.domain.identifier.TopicIdentifier(room.topicId().value())),
                QueryResponseTypes.instanceOf(Topic.class));
        CompletableFuture<List<com.joutio.player.domain.identifier.PlayerIdentifier>> blocked = queryGateway.query(
                new RelationQuery.GetBlockRelationsQuery(player),
                QueryResponseTypes.multipleInstancesOf(com.joutio.player.domain.identifier.PlayerIdentifier.class));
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
        return CompletableFuture.allOf(topic, blocked, profile, settings, progression, topicProgress).thenApply(_ ->
                RoomEntrant.restore(
                        playerId,
                        Optional.of(EnteredRoom.of(room, playableTopic(room, topic.join()))),
                        blockRelations(blocked.join()),
                        entrantOf(profile.join(), settings.join(), progression.join(), topicProgress.join())));
    }

    private static PlayableTopic playableTopic(Room room, @Nullable Topic topic) {
        TopicStatus status = null;
        if (topic != null) {
            status = topic.status();
        }
        return new PlayableTopic(room.topicId(), status);
    }

    private static Set<PlayerIdentifier> blockRelations(List<com.joutio.player.domain.identifier.PlayerIdentifier> players) {
        Set<PlayerIdentifier> values = new HashSet<>();
        for (com.joutio.player.domain.identifier.PlayerIdentifier player : players) {
            values.add(new PlayerIdentifier(player.value()));
        }
        return values;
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
