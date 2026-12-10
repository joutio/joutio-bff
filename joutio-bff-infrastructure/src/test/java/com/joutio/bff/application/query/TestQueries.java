package com.joutio.bff.application.query;

/** Sources de test : une ressource personnelle du catalogue. */
public final class TestQueries {

    private TestQueries() {
    }

    public record GetScoreQuery(String userId) {
    }

    /** Record du service propriétaire, versionné par la séquence de son agrégat. */
    public record ScoreResponse(String userId, int points, long version) {
    }

    /** {@code /topic/queries/score/{userId}}, réservée au joueur lui-même. */
    public static Query<ScoreResponse> score() {
        return Query.of("score", GetScoreQuery::new, ScoreResponse.class, ScoreResponse::version)
                .access(Access.SELF);
    }
}
