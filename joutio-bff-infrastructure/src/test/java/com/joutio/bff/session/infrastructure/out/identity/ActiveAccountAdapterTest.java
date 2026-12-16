package com.joutio.bff.session.infrastructure.out.identity;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.UserSuspensionReason;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.identity.domain.query.UserQuery;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.DefaultSubscriptionQueryResult;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Sinks;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ActiveAccountAdapterTest {

    private static final Instant NOW = Instant.parse("2026-11-26T10:00:00Z");

    private final QueryGateway gateway = mock(QueryGateway.class);
    private final List<Subscription> subscriptions = new CopyOnWriteArrayList<>();
    private final MutableClock clock = new MutableClock();
    private final ActiveAccountAdapter accounts;

    @SuppressWarnings("unchecked")
    ActiveAccountAdapterTest() {
        when(gateway.subscriptionQuery(any(UserQuery.GetUserQuery.class), any(ResponseType.class),
                any(ResponseType.class))).thenAnswer(invocation -> {
                    Subscription subscription = new Subscription(invocation.getArgument(0));
                    subscriptions.add(subscription);
                    return subscription.result();
                });
        accounts = new ActiveAccountAdapter(gateway, clock, Duration.ofMinutes(10));
    }

    @Test
    void waits_for_the_initial_value_then_answers_without_any_call() {
        var first = accounts.current(new UserIdentifier("u1"));
        assertThat(first).isNotDone();

        subscriptions.getFirst().initial.tryEmitValue(active(3));

        assertThat(first).isCompletedWithValue(active(3));
        assertThat(accounts.current(new UserIdentifier("u1"))).isCompletedWithValue(active(3));
        assertThat(subscriptions).hasSize(1);
    }

    @Test
    void a_pushed_account_replaces_the_older_one_only() {
        accounts.current(new UserIdentifier("u1"));
        Subscription subscription = subscriptions.getFirst();
        subscription.initial.tryEmitValue(active(4));

        subscription.updates.tryEmitNext(suspended(5));
        assertThat(accounts.current(new UserIdentifier("u1")).join().status()).isEqualTo(AccountStatus.SUSPENDED);

        subscription.updates.tryEmitNext(active(3));
        assertThat(accounts.current(new UserIdentifier("u1")).join().version()).isEqualTo(5);
    }

    @Test
    void an_unknown_account_is_null() {
        var first = accounts.current(new UserIdentifier("ghost"));
        subscriptions.getFirst().initial.tryEmitEmpty();

        assertThat(first).isCompletedWithValue(null);
    }

    @Test
    void a_failed_subscription_is_reopened_by_the_next_request() {
        var first = accounts.current(new UserIdentifier("ghost"));
        subscriptions.getFirst().initial.tryEmitError(new IllegalStateException("identity unreachable"));

        assertThat(first).isCompletedExceptionally();
        accounts.current(new UserIdentifier("ghost"));
        assertThat(subscriptions).hasSize(2);
        assertThat(subscriptions.getFirst().cancelled).isTrue();
    }

    @Test
    void closes_the_subscription_of_an_idle_player() {
        accounts.current(new UserIdentifier("u1"));
        subscriptions.getFirst().initial.tryEmitValue(active(1));

        clock.advance(Duration.ofMinutes(5));
        accounts.sweep();
        assertThat(accounts.tracked()).isEqualTo(1);

        clock.advance(Duration.ofMinutes(11));
        accounts.sweep();
        assertThat(accounts.tracked()).isZero();
        assertThat(subscriptions.getFirst().cancelled).isTrue();
    }

    private static UserAccount active(long version) {
        return account(AccountStatus.ACTIVE, null, version);
    }

    private static UserAccount suspended(long version) {
        UserAccount.Suspension suspension = new UserAccount.Suspension(
                new UserSuspensionIdentifier("s1"),
                UserSuspensionReason.SPAM,
                Instant.parse("2026-01-01T00:00:00Z"),
                null);
        return account(AccountStatus.SUSPENDED, suspension, version);
    }

    private static UserAccount account(AccountStatus status, UserAccount.Suspension suspension, long version) {
        return new UserAccount(
                new UserIdentifier("u1"),
                new EmailAddress("u1@joutio.test"),
                Set.of(),
                NOW,
                status,
                suspension,
                null,
                null,
                null,
                null,
                version);
    }

    private static final class Subscription {

        final Object query;
        final Sinks.One<Object> initial = Sinks.one();
        final Sinks.Many<Object> updates = Sinks.many().unicast().onBackpressureBuffer();
        volatile boolean cancelled;

        Subscription(Object query) {
            this.query = query;
        }

        DefaultSubscriptionQueryResult<Object, Object> result() {
            return new DefaultSubscriptionQueryResult<>(initial.asMono(), updates.asFlux(), () -> {
                cancelled = true;
                return true;
            });
        }
    }

    private static final class MutableClock extends Clock {

        private Instant now = NOW;

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
