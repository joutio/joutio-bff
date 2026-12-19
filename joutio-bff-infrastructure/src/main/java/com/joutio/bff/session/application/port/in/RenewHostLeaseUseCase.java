package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.command.RenewHostLeaseCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Renouveler le bail de l'instance du BFF, qui désigne ses sessions comme vivantes. */
@PrimaryPort
public interface RenewHostLeaseUseCase {

    void renew(RenewHostLeaseCommand command);
}
