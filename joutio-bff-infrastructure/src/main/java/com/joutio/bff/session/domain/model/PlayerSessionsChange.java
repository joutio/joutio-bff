package com.joutio.bff.session.domain.model;

import org.jmolecules.ddd.types.ValueObject;

import java.util.List;
import java.util.Objects;

/** Le nouvel état des sessions d'un joueur, et les signaux de présence que ce changement décide. */
public record PlayerSessionsChange(PlayerSessionsSnapshot sessions, List<PresenceSignal> signals) implements ValueObject {

    public PlayerSessionsChange {
        Objects.requireNonNull(sessions, "sessions");
        signals = List.copyOf(signals);
    }
}
