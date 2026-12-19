package com.joutio.bff.player.application.port.out;

import com.joutio.bff.player.application.aggregate.ProfileCustomization;
import com.joutio.bff.player.domain.command.ProfileCustomizationCommand;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** La personnalisation du profil d'un joueur, chargée chez les propriétaires de ses données pour juger une commande. */
@SecondaryPort
public interface ProfileCustomizationPort {

    /**
     * La personnalisation du joueur de la commande : son Premium, sa récompense Micah et ses titres (progression, lus
     * en parallèle ; une progression absente ne débloque rien) et le style nommé dans les options d'avatar.
     */
    CompletableFuture<ProfileCustomization> customization(ProfileCustomizationCommand command);
}
