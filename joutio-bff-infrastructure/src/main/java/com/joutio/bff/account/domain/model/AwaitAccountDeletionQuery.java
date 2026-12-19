package com.joutio.bff.account.domain.model;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** Le compte dont la suppression vient d'être confirmée, attendue jusqu'à ce qu'identity la projette. */
public record AwaitAccountDeletionQuery(UserIdentifier userId) implements ValueObject {
}
