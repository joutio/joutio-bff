package com.joutio.bff.telemetry.domain.command;

import com.joutio.bff.telemetry.domain.model.ProductEventName;
import com.joutio.bff.telemetry.domain.model.ProductEventProperties;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.cqrs.Command;

/** Un événement produit émis par l'app du joueur connecté. */
@Command
public record RecordProductEventCommand(
        UserIdentifier player,
        ProductEventName name,
        ProductEventProperties properties) {
}
