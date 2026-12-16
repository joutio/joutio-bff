package com.joutio.bff.room.domain.model;

import com.joutio.bff.session.domain.model.PresenceChannel;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Les canaux de présence du contexte room : l'écran d'une salle, l'écran d'une recherche d'adversaire. */
public final class RoomChannelRules {

    private static final Pattern ROOM_CHANNEL = Pattern.compile("^/topic/rooms/([^/]+)/presence$");
    private static final Pattern TICKET_CHANNEL = Pattern.compile("^/topic/matchmaking/tickets/([^/]+)/presence$");

    private RoomChannelRules() {
    }

    /** Le canal de présence de l'écran d'une salle. */
    public static PresenceChannel channelOf(RoomIdentifier roomId) {
        return new PresenceChannel("/topic/rooms/" + roomId.value() + "/presence");
    }

    /** La salle d'un canal {@code /topic/rooms/{id}/presence}. */
    public static Optional<RoomIdentifier> roomOf(PresenceChannel channel) {
        return idOf(ROOM_CHANNEL, channel).map(RoomIdentifier::new);
    }

    /** La recherche d'un canal {@code /topic/matchmaking/tickets/{id}/presence}. */
    public static Optional<MatchmakingIdentifier> ticketOf(PresenceChannel channel) {
        return idOf(TICKET_CHANNEL, channel).map(MatchmakingIdentifier::new);
    }

    private static Optional<String> idOf(Pattern pattern, PresenceChannel channel) {
        Matcher matcher = pattern.matcher(channel.destination());
        if (!matcher.matches()) {
            return Optional.empty();
        }
        return Optional.of(matcher.group(1));
    }
}
