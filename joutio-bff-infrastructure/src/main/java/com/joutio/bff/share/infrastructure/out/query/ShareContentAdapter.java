package com.joutio.bff.share.infrastructure.out.query;

import com.joutio.bff.share.application.port.out.ShareContentPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.identity.domain.query.UserStatus;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/** Les ressources d'un lien de partage, par le bus de requêtes : une requête simple chacune, sans attente. */
@Component
@SecondaryAdapter
public class ShareContentAdapter implements ShareContentPort {

    private final QueryGateway queryGateway;

    public ShareContentAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<UserStatus> userStatus(UserIdentifier userId) {
        return queryGateway.query(
                new UserQuery.GetUserStatusQuery(userId),
                QueryResponseTypes.instanceOf(UserStatus.class));
    }

    @Override
    public CompletableFuture<PlayerProfile> profile(PlayerIdentifier playerId) {
        return queryGateway.query(
                new ProfileQuery.GetProfileQuery(playerId),
                QueryResponseTypes.instanceOf(PlayerProfile.class));
    }

    @Override
    public CompletableFuture<Topic> topic(TopicIdentifier topicId) {
        return queryGateway.query(
                new TopicQuery.GetTopicQuery(topicId),
                QueryResponseTypes.instanceOf(Topic.class));
    }

    @Override
    public CompletableFuture<Room> room(RoomIdentifier roomId) {
        return queryGateway.query(
                new RoomQuery.GetRoomQuery(roomId),
                QueryResponseTypes.instanceOf(Room.class));
    }
}
