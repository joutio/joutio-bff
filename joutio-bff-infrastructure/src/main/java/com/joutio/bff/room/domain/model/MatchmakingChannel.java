package com.joutio.bff.room.domain.model;

import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Le canal de présence d'une recherche d'adversaire, {@code /topic/matchmaking/tickets/{ticketId}/presence} : l'écran
 * d'attente d'un ticket.
 */
public record MatchmakingChannel(MatchmakingIdentifier ticketId) implements PresenceChannel {

    private static final Pattern NAME = Pattern.compile("^/topic/matchmaking/tickets/([^/]+)/presence$");

    /** Le ticket que désigne ce canal de session, absent pour un autre canal. */
    public static Optional<MatchmakingChannel> of(SessionChannel channel) {
        Matcher matcher = NAME.matcher(channel.value());
        return matcher.matches()
                ? Optional.of(new MatchmakingChannel(new MatchmakingIdentifier(matcher.group(1))))
                : Optional.empty();
    }

    @Override
    public SessionChannel channel() {
        return new SessionChannel("/topic/matchmaking/tickets/" + ticketId.value() + "/presence");
    }
}
