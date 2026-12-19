package com.joutio.bff.catalog.infrastructure.in.declaration.room;

import com.joutio.bff.catalog.domain.declaration.Access;
import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.catalog.infrastructure.in.declaration.room.request.AcceptRoomInvitationRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.room.request.CancelMatchmakingRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.room.request.CancelRoomRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.room.request.CreateBotRoomRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.room.request.CreateChallengeRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.room.request.CreateSharedRoomRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.room.request.DeclineRoomInvitationRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.room.request.EnterMatchmakingRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.room.request.RemindRoomRequest;
import com.joutio.bff.room.application.port.in.CreateBotRoomUseCase;
import com.joutio.bff.room.application.port.in.CreateChallengeUseCase;
import com.joutio.bff.room.application.port.in.CreateSharedRoomUseCase;
import com.joutio.bff.room.application.port.in.EnterMatchmakingUseCase;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.query.Matchmaking;
import com.joutio.matchmaking.domain.query.MatchmakingQuery;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomQuery;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Salles et appariement (matchmaking) : la salle, le ticket d'appariement, et leurs commandes. Les créations sont
 * préparées par leurs cas d'usage (sujet jouable, gardes, blocages) et renvoient l'id créé.
 * Les invariants (invité seul à répondre, initiateur seul à annuler, cadence des relances) vivent dans l'agrégat.
 */
@Configuration(proxyBeanMethods = false)
@PrimaryAdapter
public class RoomCatalog {

    /** La salle. Tout joueur connecté : le lien de partage ouvre la salle au premier venu. */
    @Bean
    SubscribableQueryDeclaration<Room> room() {
        return SubscribableQueryDeclaration.of("room", key -> new RoomQuery.GetRoomQuery(new RoomIdentifier(key)), Room.class)
                .access(Access.AUTHENTICATED);
    }

    /** Un ticket d'appariement. */
    @Bean
    SubscribableQueryDeclaration<Matchmaking> matchmaking() {
        return SubscribableQueryDeclaration.of("matchmaking",
                        key -> new MatchmakingQuery.GetMatchmakingQuery(new MatchmakingIdentifier(key)), Matchmaking.class)
                .access(Access.AUTHENTICATED);
    }

    @Bean
    CommandDeclaration<AcceptRoomInvitationRequest> acceptRoomInvitation() {
        return CommandDeclaration.of("accept-room-invitation", AcceptRoomInvitationRequest.class,
                (session, body) -> body.toCommand(session));
    }

    @Bean
    CommandDeclaration<DeclineRoomInvitationRequest> declineRoomInvitation() {
        return CommandDeclaration.of("decline-room-invitation", DeclineRoomInvitationRequest.class,
                (session, body) -> body.toCommand(session));
    }

    @Bean
    CommandDeclaration<CancelRoomRequest> cancelRoom() {
        return CommandDeclaration.of("cancel-room", CancelRoomRequest.class,
                (session, body) -> body.toCommand(session));
    }

    /** Invitation renvoyée (10 min), ou adversaire absent appelé (10 s). */
    @Bean
    CommandDeclaration<RemindRoomRequest> remindRoom() {
        return CommandDeclaration.of("remind-room", RemindRoomRequest.class,
                (session, body) -> body.toCommand(session));
    }

    /** Défi ou revanche : la salle naît {@code INVITED} ; l'id de la salle est renvoyé. */
    @Bean
    CommandDeclaration<CreateChallengeRequest> createChallenge(CreateChallengeUseCase challenges, Clock clock) {
        return CommandDeclaration.prepared("create-challenge",
                CreateChallengeRequest.class,
                (session, body) -> challenges.challenge(body.toCommand(session, clock.instant())));
    }

    /** Salon partagé par lien ; l'id de la salle est renvoyé. */
    @Bean
    CommandDeclaration<CreateSharedRoomRequest> createRoom(CreateSharedRoomUseCase rooms, Clock clock) {
        return CommandDeclaration.prepared("create-room",
                CreateSharedRoomRequest.class,
                (session, body) -> rooms.open(body.toCommand(session, clock.instant())));
    }

    /** Salle contre le bot ; l'id de la salle est renvoyé. */
    @Bean
    CommandDeclaration<CreateBotRoomRequest> createBotRoom(CreateBotRoomUseCase rooms, Clock clock) {
        return CommandDeclaration.prepared("create-bot-room",
                CreateBotRoomRequest.class,
                (session, body) -> rooms.open(body.toCommand(session, clock.instant())));
    }

    /** Entrée en recherche d'appariement public ; l'id du ticket est renvoyé, son flux suit. */
    @Bean
    CommandDeclaration<EnterMatchmakingRequest> enterMatchmaking(EnterMatchmakingUseCase matchmakings, Clock clock) {
        return CommandDeclaration.prepared("enter-matchmaking",
                EnterMatchmakingRequest.class,
                (session, body) -> matchmakings.enter(body.toCommand(session, clock.instant())));
    }

    /** « Annuler la recherche » : le joueur seul annule son ticket (agrégat). */
    @Bean
    CommandDeclaration<CancelMatchmakingRequest> cancelMatchmaking() {
        return CommandDeclaration.of("cancel-matchmaking", CancelMatchmakingRequest.class,
                (session, body) -> body.toCommand(session));
    }

    /** Salles non terminales du joueur connecté, invitations comprises ; chacune se suit par {@code room}. */
    @Bean
    QueryDeclaration<QueryDeclaration.NoParams> myRooms() {
        return QueryDeclaration.list("my-rooms", QueryDeclaration.NoParams.class, Room.class)
                .query((session, _) -> new RoomQuery.GetRoomsByPlayerQuery(new PlayerIdentifier(session.userId().value())));
    }
}
