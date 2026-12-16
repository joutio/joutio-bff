package com.joutio.bff.player.application.port.out;

import com.joutio.bff.player.application.aggregate.ProfileCustomization;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** La personnalisation du profil d'un joueur, lue chez progression. */
@SecondaryPort
public interface ProfileCustomizationPort {

    /** Ses lectures faites en parallèle ; une progression absente ne débloque rien. */
    CompletableFuture<ProfileCustomization> customization(PlayerIdentifier playerId);
}
