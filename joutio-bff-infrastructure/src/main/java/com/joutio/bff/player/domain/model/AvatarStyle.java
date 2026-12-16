package com.joutio.bff.player.domain.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * Style d'un avatar DiceBear : l'avatar de base (icône + fond) est gratuit, Micah s'obtient par récompense ou Premium,
 * Lorelei et Notionists sont réservés au Premium.
 */
public enum AvatarStyle {
    BASE("base"),
    MICAH("micah"),
    LORELEI("lorelei"),
    NOTIONISTS("notionists");

    private final String key;

    AvatarStyle(String key) {
        this.key = key;
    }

    /** Le nom du style dans les options de l'avatar. */
    public String key() {
        return key;
    }

    /** Le style de ce nom, vide s'il est inconnu. */
    public static Optional<AvatarStyle> of(String key) {
        return Arrays.stream(values())
                .filter(style -> style.key.equals(key))
                .findFirst();
    }
}
