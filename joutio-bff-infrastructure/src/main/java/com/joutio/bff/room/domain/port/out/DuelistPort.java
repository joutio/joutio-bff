package com.joutio.bff.room.domain.port.out;

import com.joutio.bff.room.domain.model.DuelistSnapshot;
import com.joutio.bff.room.domain.model.OpponentStatus;
import com.joutio.bff.room.domain.model.PlayableTopic;
import com.joutio.bff.room.domain.model.RematchSource;
import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Ce qu'une création de duel lit chez les propriétaires : le duelliste, son adversaire, le sujet, la partie d'origine. */
@SecondaryPort
public interface DuelistPort {

    /** L'état du duelliste (le joueur connecté, avec son Premium), ses lectures faites en parallèle. */
    CompletableFuture<DuelistSnapshot> duelist(SessionPlayer player);

    /** Le compte et le profil de l'adversaire d'un défi. */
    CompletableFuture<OpponentStatus> opponent(PlayerIdentifier opponentId);

    CompletableFuture<PlayableTopic> topic(TopicIdentifier topicId);

    /** Les questions approuvées du sujet par combinaison de langues. */
    CompletableFuture<TopicLanguageCoverage> coverage(TopicIdentifier topicId);

    /** La partie d'origine d'une revanche ; vide tant que game ne l'a pas projetée. */
    CompletableFuture<Optional<RematchSource>> rematchSource(GameIdentifier gameId);
}
