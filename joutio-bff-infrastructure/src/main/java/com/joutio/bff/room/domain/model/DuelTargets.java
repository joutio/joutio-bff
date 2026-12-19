package com.joutio.bff.room.domain.model;

import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.List;
import java.util.Optional;

/**
 * Ce que vise une commande du duelliste, lu chez ses propriétaires avec le duelliste : le sujet, l'adversaire d'un
 * défi, la partie d'origine d'une revanche, la couverture du sujet d'une recherche. Une cible absente est une cible
 * inconnue de son propriétaire.
 */
public record DuelTargets(List<PlayableTopic> topics,
                          List<OpponentStatus> opponents,
                          List<RematchSource> sourceGames,
                          List<TopicCoverage> coverages) implements ValueObject {

    public DuelTargets {
        topics = List.copyOf(topics);
        opponents = List.copyOf(opponents);
        sourceGames = List.copyOf(sourceGames);
        coverages = List.copyOf(coverages);
    }

    /** Le sujet ; inconnu, il n'est pas jouable. */
    public PlayableTopic topic(TopicIdentifier topicId) {
        return topics.stream()
                .filter(topic -> topic.topicId().equals(topicId))
                .findFirst()
                .orElseGet(() -> new PlayableTopic(topicId, null));
    }

    public Optional<OpponentStatus> opponent(PlayerIdentifier opponentId) {
        return opponents.stream().filter(opponent -> opponent.opponentId().equals(opponentId)).findFirst();
    }

    public Optional<RematchSource> sourceGame(GameIdentifier gameId) {
        return sourceGames.stream().filter(game -> game.gameId().equals(gameId)).findFirst();
    }

    public Optional<TopicCoverage> coverage(TopicIdentifier topicId) {
        return coverages.stream().filter(coverage -> coverage.topicId().equals(topicId)).findFirst();
    }
}
