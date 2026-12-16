package com.joutio.bff.media.domain.command;

import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import org.jmolecules.architecture.cqrs.Command;

/** Suppression d'administration d'une ligne {@code media_asset} orpheline (objet déjà absent du bucket). */
@Command
public record DeleteMediaAssetCommand(MediaAssetIdentifier mediaId) {
}
