package com.joutio.bff.shared.domain.model;

import org.jmolecules.ddd.types.ValueObject;

/** L'auteur d'une commande du catalogue : le joueur connecté, et s'il a le rôle {@code ROLE_ADMIN} du jeton. */
public record Caller(String userId, boolean admin) implements ValueObject {

    public static Caller player(String userId) {
        return new Caller(userId, false);
    }
}
