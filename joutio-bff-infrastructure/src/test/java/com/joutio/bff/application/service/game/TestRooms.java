package com.joutio.bff.application.service.game;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomParticipant;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Salles et sujet publié des tests. */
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

    /** Tout sujet lu est publié. */
    @SuppressWarnings("unchecked")
    public static void publishedTopics(QueryGateway queryGateway) {
        Topic topic = mock(Topic.class);
        when(topic.status()).thenReturn(TopicStatus.PUBLISHED);
        lenient().when(queryGateway.query(any(TopicQuery.GetTopicQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(topic));
    }
}
