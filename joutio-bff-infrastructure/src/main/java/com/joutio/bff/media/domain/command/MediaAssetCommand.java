package com.joutio.bff.media.domain.command;

import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.MediaFile;
import com.joutio.bff.media.domain.model.MediaRightsDeclaration;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Les commandes d'une image déposée. */
public sealed interface MediaAssetCommand {

    MediaAssetIdentifier mediaId();

    /**
     * Le dépôt d'une image par un joueur, avec sa déclaration de droits. Un contenu qu'il a déjà déposé garde son image
     * existante : {@code mediaId} n'est alors pas utilisé.
     */
    @Command
    record UploadMediaCommand(
            MediaAssetIdentifier mediaId,
            UserIdentifier uploadedBy,
            MediaFile file,
            @Nullable MediaRightsDeclaration rightsDeclaration,
            Instant uploadedAt) implements MediaAssetCommand {
    }

    /** La suppression d'une ligne {@code media_asset} par la console, sans toucher à l'objet du bucket. */
    @Command
    record DeleteMediaAssetCommand(MediaAssetIdentifier mediaId) implements MediaAssetCommand {
    }
}
