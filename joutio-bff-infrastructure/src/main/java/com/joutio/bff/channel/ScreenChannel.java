package com.joutio.bff.channel;

import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.bff.session.domain.model.SessionRules;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;

import java.util.Optional;

/**
 * Le canal d'un écran de partie, désigné par sa destination STOMP ({@code /user/queue/…}). Ceux du salon et de la
 * recherche valent aussi présence : la session les tient ({@link SessionChannel}).
 */
public sealed interface ScreenChannel {

    String GAME_CHANNEL_PREFIX = "/user/queue/games/";
    String USER_PREFIX = "/user";

    /** La destination à laquelle le client s'abonne. */
    String destination();

    /** La destination d'envoi au joueur ({@code convertAndSendToUser}), sans le préfixe {@code /user}. */
    default String userDestination() {
        return destination().substring(USER_PREFIX.length());
    }

    /** Le canal que désigne cette destination, absent pour une autre. */
    static Optional<ScreenChannel> of(String destination) {
        return idAfter(destination, SessionRules.ROOM_CHANNEL_PREFIX)
                .<ScreenChannel>map(id -> new Room(new RoomIdentifier(id)))
                .or(() -> idAfter(destination, SessionRules.MATCHMAKING_CHANNEL_PREFIX)
                        .map(id -> new Matchmaking(new MatchmakingIdentifier(id))))
                .or(() -> idAfter(destination, GAME_CHANNEL_PREFIX).map(id -> new Duel(new GameIdentifier(id))));
    }

    /** Le canal de présence que tient cette session, absent pour un autre canal. */
    static Optional<ScreenChannel> of(SessionChannel channel) {
        return of(channel.value());
    }

    private static Optional<String> idAfter(String destination, String prefix) {
        if (!destination.startsWith(prefix)) {
            return Optional.empty();
        }
        String id = destination.substring(prefix.length());
        if (id.isEmpty() || id.indexOf('/') >= 0) {
            return Optional.empty();
        }
        return Optional.of(id);
    }

    /** Le canal du salon : s'y abonner, c'est entrer ; le quitter, c'est sortir. */
    record Room(RoomIdentifier roomId) implements ScreenChannel {

        @Override
        public String destination() {
            return SessionRules.ROOM_CHANNEL_PREFIX + roomId.value();
        }

        /** Le canal tel que la session le tient. */
        public SessionChannel sessionChannel() {
            return new SessionChannel(destination());
        }
    }

    /** Le canal de la recherche d'adversaire : le quitter, c'est l'annuler. */
    record Matchmaking(MatchmakingIdentifier matchmakingId) implements ScreenChannel {

        @Override
        public String destination() {
            return SessionRules.MATCHMAKING_CHANNEL_PREFIX + matchmakingId.value();
        }
    }

    /** Le canal de l'arène : la valeur seule, sans présence. */
    record Duel(GameIdentifier gameId) implements ScreenChannel {

        @Override
        public String destination() {
            return GAME_CHANNEL_PREFIX + gameId.value();
        }
    }
}
