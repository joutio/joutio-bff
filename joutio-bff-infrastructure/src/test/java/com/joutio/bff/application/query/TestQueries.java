package com.joutio.bff.application.query;

import com.joutio.microservice.core.domain.model.event.EventEnvelope;

import java.util.concurrent.CompletableFuture;

/** Sources de test : une ressource personnelle du catalogue et un flux d'agrégat public. */
public final class TestQueries {

    private TestQueries() {
    }

    public record GetScoreQuery(String userId) {
    }

    /** {@code *Response} du service propriétaire, versionné par la séquence de son agrégat. */
    public record ScoreResponse(String userId, int points, long version) {
    }

    /** {@code *EventResponse} du service propriétaire. */
    public sealed interface ScoreEventResponse {

        record PointsScored(int points) implements ScoreEventResponse {
        }

        record ScoreReset() implements ScoreEventResponse {
        }
    }

    public record GetMatchEventsQuery(String matchId) {
    }

    /** {@code /topic/queries/score/{userId}}, réservée au joueur lui-même. */
    public static Query<ScoreResponse, ScoreEventResponse> score() {
        return Query.events("score", GetScoreQuery::new, ScoreResponse.class, ScoreResponse::version,
                        ScoreEventResponse.class)
                .access(Access.SELF);
    }

    /** {@code /topic/matches/{matchId}}, publique ; message = type de l'événement. */
    public static final class MatchStream extends AggregateStream {

        public MatchStream() {
            super("/topic/matches/");
        }

        @Override
        public boolean canSubscribe(String userId, String key) {
            return true;
        }

        @Override
        public Object query(String key) {
            return new GetMatchEventsQuery(key);
        }

        @Override
        protected CompletableFuture<String> message(String key, EventEnvelope event) {
            return CompletableFuture.completedFuture(event.eventType());
        }
    }
}
