package com.joutio.bff.player.application.port.out;

import com.joutio.bff.player.domain.model.AvatarStyle;
import com.joutio.player.domain.model.AvatarOptions;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.Optional;

/** Lecture des options d'un avatar, sérialisées en JSON par le client. */
@SecondaryPort
public interface AvatarStylePort {

    /**
     * Le style nommé dans les options ({@link AvatarStyle#MICAH} sans style nommé) ; vide si les options ne sont pas un
     * objet JSON ou nomment un style inconnu.
     */
    Optional<AvatarStyle> styleOf(AvatarOptions options);
}
