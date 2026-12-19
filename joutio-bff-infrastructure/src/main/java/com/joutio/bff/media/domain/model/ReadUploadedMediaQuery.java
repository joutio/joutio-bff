package com.joutio.bff.media.domain.model;

import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** Une image déposée, telle que rendue à son auteur. */
public record ReadUploadedMediaQuery(MediaAssetIdentifier mediaId) implements ValueObject {
}
