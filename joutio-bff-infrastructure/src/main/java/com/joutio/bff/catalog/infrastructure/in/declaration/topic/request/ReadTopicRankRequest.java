package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.leaderboard.domain.model.ReadTopicRankQuery;
import com.joutio.leaderboard.domain.identifier.PlayerIdentifier;
import com.joutio.leaderboard.domain.identifier.TopicIdentifier;
import jakarta.validation.constraints.NotBlank;

/** Paramètres de {@code topic-rank} : le sujet dont le lecteur veut son rang. */
public record ReadTopicRankRequest(@NotBlank String topicId) {

    public ReadTopicRankQuery toQuery(String userId) {
        return new ReadTopicRankQuery(
                new TopicIdentifier(topicId),
                new PlayerIdentifier(userId));
    }
}
