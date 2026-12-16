package com.joutio.bff.report.domain.model;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/**
 * L'état d'un signalant : son identité seule. Les règles d'un signalement portent sur sa cible (question, joueur) et la
 * partie d'où il part, lues à chaque signalement ; rien d'autre n'est lu sur le signalant.
 */
public record ReporterSnapshot(UserIdentifier reporterId) implements ValueObject {
}
