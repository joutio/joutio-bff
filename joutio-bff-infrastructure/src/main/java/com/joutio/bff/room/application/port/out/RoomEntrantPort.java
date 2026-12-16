package com.joutio.bff.room.application.port.out;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Le joueur qui entre dans une salle, tel que la commande d'entrée le porte, lu chez ses propriétaires. */
@SecondaryPort
public interface RoomEntrantPort {

    /**
     * Son instantané (pseudonyme, langue, XP du sujet, Elo), lectures faites en parallèle ; vide sans profil. Une
     * progression absente ne bloque pas l'entrée : Elo absent et XP de sujet 0.
     */
    CompletableFuture<Optional<PlayerSnapshot>> entrant(PlayerIdentifier playerId, TopicIdentifier topicId);
}
