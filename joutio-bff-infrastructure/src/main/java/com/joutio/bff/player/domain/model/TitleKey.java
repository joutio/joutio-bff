package com.joutio.bff.player.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.progression.domain.model.PlayerTitle;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** La clé d'un titre de maîtrise, {@code sujet:PALIER} ; une clé mal formée est refusée ({@code 400}). */
public record TitleKey(String value) implements ValueObject {

    public TitleKey {
        if (PlayerTitle.parse(value).isEmpty()) {
            throw BffError.INVALID_EQUIPPED_TITLE.problem().with("titleKey", value);
        }
    }

    /** La clé reçue, ou {@code null} si elle est absente ou vide : aucun titre. */
    public static @Nullable TitleKey of(@Nullable String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return new TitleKey(value);
    }

    /** Le titre de progression que la clé désigne. */
    public PlayerTitle toPlayerTitle() {
        return PlayerTitle.parse(value).orElseThrow();
    }
}
