package com.joutio.bff.topic.domain.model;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/**
 * L'état d'un auteur de l'atelier : son Premium (identity), s'il agit en staff (rôle {@code ROLE_ADMIN} du jeton) et
 * les plafonds de création du BFF.
 */
public record AuthorSnapshot(UserIdentifier authorId,
                             boolean premium,
                             boolean staff,
                             CreationLimits limits) implements ValueObject {
}
