package com.joutio.bff.share.application.service;

import com.joutio.bff.share.application.port.out.ShareContentPort;
import com.joutio.bff.share.domain.model.ReadRoomSharePageQuery;
import com.joutio.bff.share.domain.model.ShareDefaultImage;
import com.joutio.bff.share.domain.query.SharePage;
import com.joutio.matchmaking.domain.exception.RoomProblems;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.query.Room;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Page d'un lien de salon : invitation tant que le salon attend, « expiré ou introuvable » sinon. */
class SharePageRoomTest {

    private static final Instant AT = Instant.parse("2026-12-01T10:00:00Z");

    private static final RoomIdentifier ROOM = new RoomIdentifier("r1");

    private final ShareContentPort content = mock(ShareContentPort.class);
    private final SharePageService pages = new SharePageService(content, new ShareDefaultImage("og.png"));

    @Test
    void waitingRoom_invitesToJoin() {
        stubRoom(CompletableFuture.completedFuture(room(RoomStatus.WAITING_PLAYERS)));

        SharePage page = pages.room(new ReadRoomSharePageQuery(ROOM)).join();

        assertThat(page.title()).isEqualTo("Un défi t'attend sur Joutio");
        assertThat(page.appPath()).isEqualTo("/join/r1");
    }

    @Test
    void finishedOrPurgedRoom_saysItIsGone() {
        stubRoom(CompletableFuture.completedFuture(room(RoomStatus.EXPIRED)));
        assertThat(pages.room(new ReadRoomSharePageQuery(ROOM)).join().title()).isEqualTo("Salon expiré ou introuvable");

        stubRoom(CompletableFuture.failedFuture(new RoomProblems.RoomNotFoundProblem(new RoomIdentifier("r1"))));
        assertThat(pages.room(new ReadRoomSharePageQuery(ROOM)).join().title()).isEqualTo("Salon expiré ou introuvable");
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

    private void stubRoom(CompletableFuture<Room> room) {
        when(content.room(ROOM)).thenReturn(room);
    }
}
