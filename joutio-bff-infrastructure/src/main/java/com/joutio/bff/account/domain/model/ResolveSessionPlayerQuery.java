package com.joutio.bff.account.domain.model;

import org.jmolecules.ddd.types.ValueObject;

import java.time.Instant;

/** Le joueur connecté, résolu depuis son jeton et son compte suivi, à l'instant de la requête (suspension). */
public record ResolveSessionPlayerQuery(SessionCredentials credentials, Instant at) implements ValueObject {
}
