package com.joutio.bff.shared.application.support;

import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.shared.domain.exception.BffProblem;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Identifier;
import org.jmolecules.event.types.DomainEvent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** La boucle commune : charger, décider, enregistrer, publier ; rejouer un conflit de version, borné. */
class AggregateCommandLoopTest {

    private static final Counter.Id ID = new Counter.Id("c1");

    private final List<Counter.Incremented> published = new ArrayList<>();
    private int loads;
    private int saves;
    private int conflicts;

    private final AggregateCommandLoop<Counter, Counter.Id, Counter.Incremented> loop = new AggregateCommandLoop<>(
            id -> {
                loads++;
                return new Counter(id);
            },
            counter -> {
                if (conflicts > 0) {
                    conflicts--;
                    throw BffError.AGGREGATE_VERSION_CONFLICT.problem();
                }
                saves++;
            },
            Counter::pendingEvents,
            published::add);

    @Test
    void the_events_are_published_once_saved_and_the_identifier_returned() {
        assertThat(loop.execute(ID, Counter::increment)).isEqualTo(ID);

        assertThat(saves).isEqualTo(1);
        assertThat(published).containsExactly(new Counter.Incremented());
    }

    @Test
    void a_decision_without_event_saves_nothing() {
        loop.execute(ID, counter -> {
        });

        assertThat(saves).isZero();
        assertThat(published).isEmpty();
    }

    @Test
    void a_conflict_replays_from_the_load_at_most_three_times() {
        conflicts = 2;

        loop.execute(ID, Counter::increment);

        assertThat(loads).isEqualTo(3);
        assertThat(published).hasSize(1);

        conflicts = 3;
        assertThatThrownBy(() -> loop.execute(ID, Counter::increment))
                .isInstanceOfSatisfying(BffProblem.class,
                        problem -> assertThat(problem.error()).isEqualTo(BffError.AGGREGATE_VERSION_CONFLICT));
    }

    @Test
    void another_problem_is_not_replayed() {
        AggregateCommandLoop<Counter, Counter.Id, Counter.Incremented> failing = new AggregateCommandLoop<>(
                Counter::new,
                counter -> {
                    throw BffError.PLAYER_NOT_FOUND.problem();
                },
                Counter::pendingEvents,
                published::add);

        assertThatThrownBy(() -> failing.execute(ID, Counter::increment)).isInstanceOf(BffProblem.class);
        assertThat(published).isEmpty();
    }

    private static final class Counter implements AggregateRoot<Counter, Counter.Id> {

        private final Id id;
        private final List<Incremented> pending = new ArrayList<>();

        Counter(Id id) {
            this.id = id;
        }

        void increment() {
            pending.add(new Incremented());
        }

        List<Incremented> pendingEvents() {
            return List.copyOf(pending);
        }

        @Override
        public Id getId() {
            return id;
        }

        record Id(String value) implements Identifier {
        }

        record Incremented() implements DomainEvent {
        }
    }
}
