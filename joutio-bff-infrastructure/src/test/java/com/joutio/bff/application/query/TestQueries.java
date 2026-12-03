package com.joutio.bff.application.query;

/** Sources de test : une ressource personnelle du catalogue. */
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

    /** {@code /topic/queries/score/{userId}}, réservée au joueur lui-même. */
    public static Query<ScoreResponse, ScoreEventResponse> score() {
        return Query.events("score", GetScoreQuery::new, ScoreResponse.class, ScoreResponse::version,
                        ScoreEventResponse.class)
                .access(Access.SELF);
    }
}
