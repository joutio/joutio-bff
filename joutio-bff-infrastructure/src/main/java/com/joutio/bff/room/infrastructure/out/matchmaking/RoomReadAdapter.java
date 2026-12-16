package com.joutio.bff.room.infrastructure.out.matchmaking;

import com.joutio.bff.room.application.port.out.RoomReadPort;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.query.Matchmaking;
import com.joutio.matchmaking.domain.query.MatchmakingQuery;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/** Salles et tickets par le bus de requêtes de matchmaking. */
@Component
@SecondaryAdapter
public class RoomReadAdapter implements RoomReadPort {

    private final QueryGateway queryGateway;

    public RoomReadAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<Room> room(RoomIdentifier roomId) {
        return queryGateway.query(
                new RoomQuery.GetRoomQuery(roomId),
                QueryResponseTypes.instanceOf(Room.class));
    }

    @Override
    public CompletableFuture<Matchmaking> matchmaking(MatchmakingIdentifier ticketId) {
        return queryGateway.query(
                new MatchmakingQuery.GetMatchmakingQuery(ticketId),
                QueryResponseTypes.instanceOf(Matchmaking.class));
    }
}
