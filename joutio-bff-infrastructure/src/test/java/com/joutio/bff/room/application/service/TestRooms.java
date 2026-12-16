package com.joutio.bff.room.application.service;

import com.joutio.bff.room.application.port.out.DuelistPort;
import com.joutio.bff.room.application.port.out.RoomRefusalPort;
import com.joutio.bff.session.application.port.in.CheckChannelSubscriptionUseCase;
import com.joutio.bff.room.infrastructure.out.entrant.RoomEntrantAdapter;
import com.joutio.bff.room.infrastructure.out.matchmaking.MatchmakingCommandAdapter;
import com.joutio.bff.room.infrastructure.out.matchmaking.RoomReadAdapter;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomParticipant;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Salles et service de présence des tests. */
public final class TestRooms {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private TestRooms() {
    }

    public static Room room(String id,
                     String initiator,
                     @Nullable String invitee,
                     String topic,
                     RoomOrigin origin,
                     RoomStatus status) {
        List<RoomParticipant> participants = new ArrayList<>();
        participants.add(new RoomParticipant(new PlayerIdentifier(initiator), RoomParticipantRole.INITIATOR, false, null));
        if (invitee != null) {
            participants.add(new RoomParticipant(new PlayerIdentifier(invitee), RoomParticipantRole.INVITEE, false, null));
        }
        return new Room(
                new RoomIdentifier(id),
                new TopicIdentifier(topic),
                origin,
                null,
                null,
                status,
                participants,
                null,
                NOW,
                NOW.plusSeconds(60),
                null,
                null,
                NOW,
                1);
    }

    /**
     * Le service de présence : le duelliste par le faux port, le reste à travers les adaptateurs réels, sans blocage.
     */
    public static RoomPresenceService presence(QueryGateway queryGateway,
                                               CommandGateway commandGateway,
                                               DuelistPort duelists,
                                               CheckChannelSubscriptionUseCase subscriptions,
                                               RoomRefusalPort refusals,
                                               Duration notFoundGrace) {
        return new RoomPresenceService(
                duelists,
                new RoomEntrantAdapter(queryGateway),
                new RoomReadAdapter(queryGateway),
                new MatchmakingCommandAdapter(commandGateway),
                TestUserBlocks.none(),
                subscriptions,
                refusals,
                notFoundGrace,
                Clock.systemUTC());
    }
}
