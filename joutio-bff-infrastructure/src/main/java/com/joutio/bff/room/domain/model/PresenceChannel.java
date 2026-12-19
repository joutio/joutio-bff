package com.joutio.bff.room.domain.model;

import com.joutio.bff.session.domain.model.SessionChannel;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Optional;

/**
 * Un canal de présence publié par room : l'écran d'une salle ou celui d'une recherche d'adversaire. Le contexte session
 * ne tient que son nom ({@link SessionChannel}) ; room y reconnaît sa ressource.
 */
public sealed interface PresenceChannel extends ValueObject permits RoomChannel, MatchmakingChannel {

    /** Le nom du canal tel que les sessions le tiennent. */
    SessionChannel channel();

    /** Le canal de room que désigne ce canal de session, absent pour un canal qui n'est pas à room. */
    static Optional<PresenceChannel> of(SessionChannel channel) {
        return RoomChannel.of(channel).<PresenceChannel>map(room -> room)
                .or(() -> MatchmakingChannel.of(channel));
    }
}
