package com.joutio.bff.media.application.port.in;

import com.joutio.bff.media.domain.query.AdminMediaOrphans;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Trouver les orphelins : objets déposés sans ligne {@code media_asset}, lignes sans objet. */
@PrimaryPort
public interface FindMediaOrphansUseCase {

    AdminMediaOrphans orphans();
}
