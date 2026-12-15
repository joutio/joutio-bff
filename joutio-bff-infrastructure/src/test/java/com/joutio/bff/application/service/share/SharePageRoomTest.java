package com.joutio.bff.application.service.share;

import com.joutio.bff.application.config.ShareProperties;

import com.joutio.matchmaking.domain.exception.RoomProblems;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomQuery;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Page d'un lien de salon : invitation tant que le salon attend, « expiré ou introuvable » sinon. */
class SharePageRoomTest {

    private static final Instant AT = Instant.parse("2026-12-01T10:00:00Z");

    private final QueryGateway queryGateway = mock(QueryGateway.class);
    private final SharePageService pages = new SharePageService(queryGateway,
            new ShareProperties("https://app.joutio.com", "store", "com.joutio.app", List.of(), List.of(), "og.png"));

    @Test
    void waitingRoom_invitesToJoin() {
        stubRoom(CompletableFuture.completedFuture(room(RoomStatus.WAITING_PLAYERS)));

        SharePageService.SharePage page = pages.room("r1").join();

        assertThat(page.title()).isEqualTo("Un défi t'attend sur Joutio");
        assertThat(page.appPath()).isEqualTo("/join/r1");
    }

    @Test
    void finishedOrPurgedRoom_saysItIsGone() {
        stubRoom(CompletableFuture.completedFuture(room(RoomStatus.EXPIRED)));
        assertThat(pages.room("r1").join().title()).isEqualTo("Salon expiré ou introuvable");

        stubRoom(CompletableFuture.failedFuture(new RoomProblems.RoomNotFoundProblem(new RoomIdentifier("r1"))));
        assertThat(pages.room("r1").join().title()).isEqualTo("Salon expiré ou introuvable");
    }

    private static Room room(RoomStatus status) {
        return new Room(
                new RoomIdentifier("r1"),
                new TopicIdentifier("topic-1"),
                RoomOrigin.SHARED,
                null,
                null,
                status,
                List.of(),
                null,
                AT,
                AT.plusSeconds(600),
                null,
                null,
                AT,
                1);
    }

    @SuppressWarnings("unchecked")
    private void stubRoom(CompletableFuture<Room> room) {
        when(queryGateway.query(any(RoomQuery.GetRoomQuery.class), any(ResponseType.class))).thenReturn(room);
    }
}
