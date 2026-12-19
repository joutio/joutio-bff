package com.joutio.bff.account.domain.model;

import org.jmolecules.ddd.types.ValueObject;

import java.time.Instant;

/** Le joueur connecté tel que son compte déjà reçu le décrit, à l'instant de la requête (suspension). */
public record ReadCurrentSessionPlayerQuery(SessionCredentials credentials, Instant at) implements ValueObject {
}
