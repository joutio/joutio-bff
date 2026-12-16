package com.joutio.bff.share.domain.query;

import com.joutio.bff.share.domain.model.SharePageKind;
import org.jmolecules.architecture.cqrs.QueryModel;

/**
 * Contenu public d'un lien de partage : titre, description et image d'aperçu (Open Graph).
 *
 * @param appPath chemin de l'écran dans l'app (web et lien universel), sans origine
 */
@QueryModel
public record SharePage(SharePageKind kind, String title, String description, String image, String appPath) {
}
