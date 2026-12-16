package com.joutio.bff.session.application.port.out;

import com.joutio.bff.session.application.aggregate.PlayerSessions;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.jmolecules.ddd.types.Repository;

import java.util.function.Function;

/**
 * Les sessions ouvertes des joueurs. Une mise à jour porte sur l'agrégat entier d'un joueur et s'applique atomiquement :
 * l'adaptateur peut rejouer la fonction après une collision de version, elle doit donc être pure.
 */
@SecondaryPort
public interface Sessions extends Repository<PlayerSessions, PlayerIdentifier> {

    /**
     * Applique {@code change} à l'état du joueur, l'enregistre et rend son résultat une fois le commit fait.
     */
    <T> T update(PlayerIdentifier playerId, Function<PlayerSessions, T> change);

    /** Le joueur tient-il ce canal dans au moins une de ses sessions ? */
    boolean isSubscribed(PlayerIdentifier playerId, SessionChannel channel);

    /** Le joueur a-t-il au moins une session ouverte ? */
    boolean hasSessions(PlayerIdentifier playerId);
}
