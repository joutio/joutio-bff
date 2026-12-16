package com.joutio.bff.catalog.infrastructure.in.declaration.game.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.game.domain.identifier.PlayerIdentifier;
import com.joutio.game.domain.identifier.TopicIdentifier;
import com.joutio.game.domain.query.GameQuery;
import jakarta.validation.constraints.NotBlank;

/** Paramètres de {@code topic-completion} : le sujet dont le joueur connecté veut sa complétion. */
public record GetTopicCompletionRequest(@NotBlank String topicId) {

    public GameQuery.GetTopicCompletionQuery toQuery(SessionPlayer player) {
        return new GameQuery.GetTopicCompletionQuery(
                new PlayerIdentifier(player.userId().value()),
                new TopicIdentifier(topicId));
    }
}
