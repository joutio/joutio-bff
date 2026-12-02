package com.joutio.bff.application;

import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.theme.domain.exception.TopicProblems;
import com.joutio.theme.domain.model.Topic;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;

import java.util.concurrent.CompletableFuture;

/** Un nouveau départ (salle, défi, appariement) n'est permis que sur un sujet publié. */
public final class TopicPlayability {

    private TopicPlayability() {
    }

    public static CompletableFuture<Void> requirePlayable(QueryGateway queries, String topicId) {
        return queries.query(new TopicQuery.GetTopicByIdQuery(topicId), QueryResponseTypes.instanceOf(Topic.class))
                .thenAccept(topic -> {
                    if (topic.status() != TopicStatus.PUBLISHED) {
                        throw new TopicProblems.TopicUnavailableProblem(topicId);
                    }
                });
    }
}
