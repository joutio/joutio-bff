package com.joutio.bff.media.application.port.in;

import com.joutio.bff.media.domain.query.AdminMediaStats;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Lire les statistiques du bucket et du catalogue média, orphelins compris. */
@PrimaryPort
public interface ReadMediaStatisticsUseCase {

    AdminMediaStats stats();
}
