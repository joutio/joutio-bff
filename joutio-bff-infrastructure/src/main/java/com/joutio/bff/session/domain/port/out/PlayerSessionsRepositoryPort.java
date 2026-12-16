package com.joutio.bff.session.domain.port.out;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.PlayerSessionsChange;
import com.joutio.bff.session.domain.model.PlayerSessionsSnapshot;
import com.joutio.bff.session.domain.model.PresenceSignal;
import com.joutio.bff.session.domain.model.SessionInstance;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.time.Instant;
import java.util.List;
import java.util.function.Function;

/**
 * Les sessions des joueurs, partagées par les pods. Le changement des sessions d'un joueur est atomique : deux pods qui
 * ouvrent ou ferment des sessions du même joueur en même temps décident l'un après l'autre.
 */
@SecondaryPort
public interface PlayerSessionsRepositoryPort {

    /**
     * Lit les sessions du joueur, applique le changement et l'enregistre, d'un bloc ; rend les signaux qu'il décide.
     */
    List<PresenceSignal> update(PlayerIdentifier playerId, Function<PlayerSessionsSnapshot, PlayerSessionsChange> change);

    /** Les joueurs d'une session STOMP (un seul, en pratique). */
    List<PlayerIdentifier> playersOf(SessionIdentifier sessionId);

    /** Renouvelle les sessions du pod. */
    void renew(SessionInstance instance, Instant at);

    /** Les joueurs dont une session n'est plus renouvelée depuis {@code before} : un pod mort. */
    List<PlayerIdentifier> staleSince(Instant before);

    /** Les joueurs d'une session laissée par une incarnation précédente du pod, non renouvelée depuis {@code before}. */
    List<PlayerIdentifier> leftBy(SessionInstance instance, Instant before);
}
