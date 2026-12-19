package com.joutio.bff.media.application.port.in;

import com.joutio.bff.media.domain.model.ReadUploadedMediaQuery;
import com.joutio.bff.media.domain.query.UploadedMedia;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Lire une image déposée, telle que rendue à son auteur. */
@PrimaryPort
public interface ReadUploadedMediaUseCase {

    /** L'image ; absente : {@code 404}. */
    UploadedMedia uploaded(ReadUploadedMediaQuery query);
}
