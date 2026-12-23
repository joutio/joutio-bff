package com.joutio.bff.session.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.types.ValueObject;

/**
 * Un canal de présence tenu par une session : l'écran d'un salon ou d'une recherche d'adversaire qu'un joueur a ouvert,
 * désigné par sa destination STOMP ({@link SessionRules#isPresenceChannel}). Le contexte session ne l'interprète pas :
 * la présence y reconnaît sa salle ou sa recherche.
 */
public record SessionChannel(String value) implements ValueObject {

    public SessionChannel {
        if (!SessionRules.isPresenceChannel(value)) {
            throw BffError.INVALID_SESSION_CHANNEL.problem().with("channel", value);
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
