package com.joutio.bff.action.notification;

import com.joutio.notification.domain.identifier.InstallationIdentifier;
import jakarta.validation.constraints.Pattern;

/**
 * L'installation de l'app mobile du chemin {@code /api/me/push-devices/{installationId}}, tirée au premier lancement.
 * Liée comme les paramètres d'un écran, pour que sa forme se refuse en {@code 400}.
 */
public record PushInstallation(@Pattern(regexp = "[a-zA-Z0-9-]{16,64}") String installationId) {

    public InstallationIdentifier toIdentifier() {
        return new InstallationIdentifier(installationId);
    }
}
