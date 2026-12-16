package com.joutio.bff.media.domain.command;

import com.joutio.bff.media.domain.model.MediaObjectKey;
import org.jmolecules.architecture.cqrs.Command;

/** Suppression d'administration d'un objet du bucket et de ses lignes ; {@code force} passe outre les références métier. */
@Command
public record DeleteMediaObjectCommand(MediaObjectKey objectKey, boolean force) {
}
