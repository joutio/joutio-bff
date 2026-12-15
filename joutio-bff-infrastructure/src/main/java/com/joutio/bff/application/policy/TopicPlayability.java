package com.joutio.bff.application.policy;

import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.theme.domain.exception.TopicProblems;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;

import java.util.concurrent.CompletableFuture;

/** Un nouveau départ (salle, défi, appariement) n'est permis que sur un sujet publié. */
public final class TopicPlayability {

    private TopicPlayability() {
    }

    public static CompletableFuture<Void> requirePlayable(QueryGateway queries, String topicId) {
        TopicIdentifier id = new TopicIdentifier(topicId);
        return queries.query(new TopicQuery.GetTopicQuery(id), QueryResponseTypes.instanceOf(Topic.class))
                .thenAccept(topic -> {
                    if (topic == null || topic.status() != TopicStatus.PUBLISHED) {
                        throw new TopicProblems.TopicUnavailableProblem(topicId);
                    }
                });
    }
}
