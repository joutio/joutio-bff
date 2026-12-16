package com.joutio.bff.media.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.types.ValueObject;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Empreinte SHA-256 (hexadécimale) du contenu normalisé : clé de déduplication d'une image. */
public record MediaDigest(String value) implements ValueObject {

    public MediaDigest {
        if (value == null || value.isBlank()) {
            throw BffError.MEDIA_INVALID_IMAGE.problem("empreinte de l'image absente");
        }
    }

    /** L'empreinte d'un contenu. */
    public static MediaDigest of(byte[] content) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(content);
            return new MediaDigest(HexFormat.of().formatHex(hash));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }
}
