package com.joutio.bff.topic.domain.model;

import com.joutio.bff.account.domain.model.SessionPlayer;
import org.jmolecules.ddd.types.ValueObject;

/** Le demandeur signé du joueur connecté, qui accompagne une commande ou une lecture de theme. */
public record ReadRequesterQuery(SessionPlayer player) implements ValueObject {
}
