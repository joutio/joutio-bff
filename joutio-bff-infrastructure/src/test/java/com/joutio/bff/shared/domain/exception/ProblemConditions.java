package com.joutio.bff.shared.domain.exception;

import org.assertj.core.api.Condition;

/** Conditions AssertJ sur les erreurs du catalogue. */
public final class ProblemConditions {

    private ProblemConditions() {
    }

    /** Un {@link BffProblem} de cette erreur. */
    public static Condition<Object> problem(BffError error) {
        return new Condition<>(value -> value instanceof BffProblem problem && problem.error() == error,
                "a BffProblem %s", error);
    }
}
