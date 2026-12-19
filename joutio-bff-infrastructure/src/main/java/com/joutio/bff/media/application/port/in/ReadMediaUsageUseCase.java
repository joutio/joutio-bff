package com.joutio.bff.media.application.port.in;

import com.joutio.bff.media.domain.model.ReadMediaUsageQuery;
import com.joutio.bff.media.domain.query.AdminMediaUsagePage;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Lire l'usage du stockage par joueur (volumétrie du quota). */
@PrimaryPort
public interface ReadMediaUsageUseCase {

    /** L'usage par joueur, trié par octets décroissants. */
    AdminMediaUsagePage usage(ReadMediaUsageQuery query);
}
