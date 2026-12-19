package com.joutio.bff.share.domain.model;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.time.Instant;

/** La page de partage du profil d'un joueur, jugée à l'instant de la lecture (suspension). */
public record ReadProfileSharePageQuery(UserIdentifier userId, Instant at) implements ValueObject {
}
