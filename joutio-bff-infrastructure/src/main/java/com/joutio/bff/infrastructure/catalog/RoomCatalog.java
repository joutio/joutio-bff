package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.Matchmakings;
import com.joutio.bff.application.RoomService;
import com.joutio.bff.application.command.Command;
import com.joutio.bff.application.query.Access;
import com.joutio.bff.application.query.Query;
import com.joutio.bff.application.query.Read;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.RoomCancelReason;
import com.joutio.matchmaking.domain.query.Matchmaking;
import com.joutio.matchmaking.domain.query.MatchmakingQuery;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomQuery;
import jakarta.validation.constraints.NotBlank;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;

/**
 * Salles et appariement (matchmaking) : la salle, le ticket d'appariement, et leurs commandes. Les créations sont
 * préparées par {@link RoomService} et {@link Matchmakings} (sujet jouable, gardes, blocages) et renvoient l'id créé.
 * Les invariants (invité seul à répondre, initiateur seul à annuler, cadence des relances) vivent dans l'agrégat.
 */
@Configuration(proxyBeanMethods = false)
public class RoomCatalog {

    /** Corps des commandes d'une salle. */
    public record RoomCommandRequest(@NotBlank String roomId) {
    }

    /** Corps de {@code enter-matchmaking}. */
    public record MatchmakingRequest(@NotBlank String topicId) {
    }

    /** Corps de {@code cancel-matchmaking}. */
    public record TicketRequest(@NotBlank String ticketId) {
    }

    /** La salle. Tout joueur connecté : le lien de partage ouvre la salle au premier venu. */
    @Bean
    Query<Room> room() {
        return Query.of("room", key -> new RoomQuery.GetRoomQuery(new RoomIdentifier(key)), Room.class, Room::version)
                .access(Access.AUTHENTICATED);
    }

    /** Un ticket d'appariement. */
    @Bean
    Query<Matchmaking> matchmaking() {
        return Query.of("matchmaking",
                        key -> new MatchmakingQuery.GetMatchmakingQuery(new MatchmakingIdentifier(key)), Matchmaking.class,
                        Matchmaking::version)
                .access(Access.AUTHENTICATED);
    }

    @Bean
    Command<RoomCommandRequest> acceptRoomInvitation() {
        return Command.of("accept-room-invitation", RoomCommandRequest.class,
                (user, body) -> new RoomCommand.AcceptRoomInvitationCommand(
                        new RoomIdentifier(body.roomId()),
                        new PlayerIdentifier(user),
                        Instant.now()));
    }

    @Bean
    Command<RoomCommandRequest> declineRoomInvitation() {
        return Command.of("decline-room-invitation", RoomCommandRequest.class,
                (user, body) -> new RoomCommand.DeclineRoomInvitationCommand(
                        new RoomIdentifier(body.roomId()),
                        new PlayerIdentifier(user),
                        Instant.now()));
    }

    @Bean
    Command<RoomCommandRequest> cancelRoom() {
        return Command.of("cancel-room", RoomCommandRequest.class,
                (user, body) -> new RoomCommand.CancelRoomCommand(
                        new RoomIdentifier(body.roomId()),
                        new PlayerIdentifier(user),
                        RoomCancelReason.PLAYER_CANCELLED,
                        Instant.now()));
    }

    /** Invitation renvoyée (10 min), ou adversaire absent appelé (10 s). */
    @Bean
    Command<RoomCommandRequest> remindRoom() {
        return Command.of("remind-room", RoomCommandRequest.class,
                (user, body) -> new RoomCommand.RemindRoomCommand(
                        new RoomIdentifier(body.roomId()),
                        new PlayerIdentifier(user),
                        Instant.now()));
    }

    /** Défi ou revanche : la salle naît {@code INVITED} ; l'id de la salle est renvoyé. */
    @Bean
    Command<RoomService.ChallengeRequest> createChallenge(RoomService rooms) {
        return Command.prepared("create-challenge", RoomService.ChallengeRequest.class, rooms::challenge);
    }

    /** Salon partagé par lien ; l'id de la salle est renvoyé. */
    @Bean
    Command<RoomService.RoomRequest> createRoom(RoomService rooms) {
        return Command.prepared("create-room", RoomService.RoomRequest.class, rooms::room);
    }

    /** Salle contre le bot ; l'id de la salle est renvoyé. */
    @Bean
    Command<RoomService.BotRoomRequest> createBotRoom(RoomService rooms) {
        return Command.prepared("create-bot-room", RoomService.BotRoomRequest.class, rooms::botRoom);
    }

    /** Entrée en recherche d'appariement public ; l'id du ticket est renvoyé, son flux suit. */
    @Bean
    Command<MatchmakingRequest> enterMatchmaking(Matchmakings matchmakings) {
        return Command.prepared("enter-matchmaking", MatchmakingRequest.class,
                (user, body) -> matchmakings.enter(user, body.topicId()));
    }

    /** « Annuler la recherche » : le joueur seul annule son ticket (agrégat). */
    @Bean
    Command<TicketRequest> cancelMatchmaking() {
        return Command.of("cancel-matchmaking", TicketRequest.class,
                (user, body) -> new MatchmakingCommand.CancelMatchmakingCommand(
                        new MatchmakingIdentifier(body.ticketId()),
                        new PlayerIdentifier(user),
                        MatchmakingCancelReason.PLAYER_CANCELLED,
                        Instant.now()));
    }

    /** Salles non terminales du joueur connecté, invitations comprises ; chacune se suit par {@code room}. */
    @Bean
    Read<Read.NoParams> myRooms() {
        return Read.list("my-rooms", Read.NoParams.class, Room.class)
                .query((user, _) -> new RoomQuery.GetRoomsByPlayerQuery(new PlayerIdentifier(user)));
    }
}
