package com.joutio.bff.session.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.types.ValueObject;

/**
 * Un canal de présence tenu par une session : l'écran qu'un joueur a ouvert, désigné par son nom publié (terminé par
 * {@value SessionRules#PRESENCE_SUFFIX}). Le contexte session ne l'interprète pas : le contexte qui publie le canal
 * (room pour une salle ou une recherche d'adversaire) y reconnaît sa ressource.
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
