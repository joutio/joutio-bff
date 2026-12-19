package com.joutio.bff.account.application.port.in;

import com.joutio.bff.account.domain.command.RequestAccountDeletionCodeCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Demander à identity le code OTP de suppression, envoyé à l'e-mail du compte. */
@PrimaryPort
public interface RequestAccountDeletionCodeUseCase {

    /** Sans e-mail sur le compte, rien n'est envoyé. */
    CompletableFuture<Void> requestDeletionCode(RequestAccountDeletionCodeCommand command);
}
