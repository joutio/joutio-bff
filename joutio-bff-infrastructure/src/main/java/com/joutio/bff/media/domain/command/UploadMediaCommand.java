package com.joutio.bff.media.domain.command;

import com.joutio.bff.media.domain.model.MediaFile;
import com.joutio.bff.media.domain.model.MediaRightsDeclaration;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

/** Dépôt d'une image par un joueur, avec sa déclaration de droits ({@code null} : envoi sans déclaration, admis seulement
 * quand {@code joutio.media.require-rights-declaration} est désactivé). */
@Command
public record UploadMediaCommand(
        UserIdentifier uploadedBy,
        MediaFile file,
        @Nullable MediaRightsDeclaration rightsDeclaration) {
}
