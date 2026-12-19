package com.joutio.bff.topic.domain.model;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** Le Premium effectif d'un membre d'équipe d'un sujet, tel qu'identity le juge. */
public record ReadMemberPremiumQuery(UserIdentifier memberId) implements ValueObject {
}
