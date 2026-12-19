package com.joutio.bff.room.domain.model;

import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Le canal de présence d'une salle, {@code /topic/rooms/{roomId}/presence} : l'écran du salon d'une partie. */
public record RoomChannel(RoomIdentifier roomId) implements PresenceChannel {

    private static final Pattern NAME = Pattern.compile("^/topic/rooms/([^/]+)/presence$");

    /** La salle que désigne ce canal de session, absente pour un autre canal. */
    public static Optional<RoomChannel> of(SessionChannel channel) {
        Matcher matcher = NAME.matcher(channel.value());
        return matcher.matches() ? Optional.of(new RoomChannel(new RoomIdentifier(matcher.group(1)))) : Optional.empty();
    }

    @Override
    public SessionChannel channel() {
        return new SessionChannel("/topic/rooms/" + roomId.value() + "/presence");
    }
}
