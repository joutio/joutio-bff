package com.joutio.bff.leaderboard.domain.model;

import com.joutio.leaderboard.domain.identifier.PlayerIdentifier;
import com.joutio.leaderboard.domain.identifier.TopicIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Objects;

/** Le rang du lecteur dans le classement mondial depuis toujours d'un sujet ({@code topic-rank}). */
public record ReadTopicRankQuery(TopicIdentifier topicId, PlayerIdentifier readerId) implements ValueObject {

    public ReadTopicRankQuery {
        Objects.requireNonNull(topicId);
        Objects.requireNonNull(readerId);
    }
}
