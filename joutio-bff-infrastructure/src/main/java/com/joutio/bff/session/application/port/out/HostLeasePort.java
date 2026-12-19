package com.joutio.bff.session.application.port.out;

import com.joutio.bff.session.domain.identifier.HostIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.time.Instant;
import java.util.List;

/**
 * Le bail de vivacité des instances du BFF : une instance le renouvelle tant qu'elle porte ses sessions ; un bail non
 * renouvelé dans le délai de l'adaptateur désigne une instance morte.
 */
@SecondaryPort
public interface HostLeasePort {

    /** Renouvelle le bail de l'instance à {@code at}. */
    void renew(HostIdentifier host, Instant at);

    /** Les instances dont le bail est expiré à {@code at}. */
    List<HostIdentifier> expiredHosts(Instant at);
}
