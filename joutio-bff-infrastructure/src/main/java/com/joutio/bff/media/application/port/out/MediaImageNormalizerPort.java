package com.joutio.bff.media.application.port.out;

import com.joutio.bff.media.domain.model.MediaFile;
import com.joutio.bff.media.domain.model.MediaImage;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Validation et normalisation d'une image envoyée : JPEG ou PNG seulement, dimensions bornées, ré-encodée. */
@SecondaryPort
public interface MediaImageNormalizerPort {

    /** L'image normalisée ; un format non pris en charge ou une image illisible est refusé ({@code 400}). */
    MediaImage normalize(MediaFile file);
}
