package com.joutio.bff.session.application.service;

import com.joutio.bff.session.application.aggregate.PlayerSessions;
import com.joutio.bff.session.application.port.out.SessionEventPort;
import com.joutio.bff.session.application.port.out.Sessions;
import com.joutio.bff.session.domain.command.CloseSessionCommand;
import com.joutio.bff.session.domain.command.OpenSessionCommand;
import com.joutio.bff.session.domain.command.SubscribeChannelCommand;
import com.joutio.bff.session.domain.command.UnsubscribeChannelCommand;
import com.joutio.bff.session.domain.event.ChannelSubscribed;
import com.joutio.bff.session.domain.event.ChannelUnsubscribed;
import com.joutio.bff.session.domain.event.SessionClosed;
import com.joutio.bff.session.domain.event.SessionOpened;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.MatchmakingChannel;
import com.joutio.bff.session.domain.model.RoomChannel;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/** Le service publie les faits de l'agrégat, sans calculer de conséquence inter-contextes. */
class SessionServiceTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final SessionIdentifier S1 = new SessionIdentifier("s1");
    private static final SessionIdentifier S2 = new SessionIdentifier("s2");
    private static final SessionChannel ROOM = new RoomChannel(new RoomIdentifier("r1"));
    private static final SessionChannel TICKET = new MatchmakingChannel(new MatchmakingIdentifier("k1"));

    private final InMemorySessions sessions = new InMemorySessions();
    private final List<DomainEvent> facts = new ArrayList<>();
    private final SessionService service = new SessionService(sessions, facts::add);

    @Test
    void opening_a_session_publishes_the_fact() {
        service.open(new OpenSessionCommand(PLAYER, S1));

        assertThat(facts).containsExactly(new SessionOpened(PLAYER, S1));
        assertThat(service.hasSessions(PLAYER)).isTrue();
    }

    @Test
    void opening_a_second_session_publishes_each_fact() {
        service.open(new OpenSessionCommand(PLAYER, S1));
        service.open(new OpenSessionCommand(PLAYER, S2));

        assertThat(facts).containsExactly(
                new SessionOpened(PLAYER, S1),
                new SessionOpened(PLAYER, S2));
    }

    @Test
    void subscribing_a_channel_publishes_the_fact() {
        service.open(new OpenSessionCommand(PLAYER, S1));
        facts.clear();

        service.subscribe(new SubscribeChannelCommand(PLAYER, S1, ROOM));

        assertThat(facts).containsExactly(new ChannelSubscribed(PLAYER, S1, ROOM));
        assertThat(service.isSubscribed(PLAYER, ROOM)).isTrue();
    }

    @Test
    void subscribing_the_same_channel_twice_in_a_session_publishes_once() {
        service.open(new OpenSessionCommand(PLAYER, S1));
        service.subscribe(new SubscribeChannelCommand(PLAYER, S1, ROOM));
        facts.clear();

        service.subscribe(new SubscribeChannelCommand(PLAYER, S1, ROOM));

        assertThat(facts).isEmpty();
    }

    @Test
    void two_sessions_can_subscribe_the_same_channel() {
        service.open(new OpenSessionCommand(PLAYER, S1));
        service.open(new OpenSessionCommand(PLAYER, S2));
        service.subscribe(new SubscribeChannelCommand(PLAYER, S1, ROOM));
        facts.clear();

        service.subscribe(new SubscribeChannelCommand(PLAYER, S2, ROOM));

        assertThat(facts).containsExactly(new ChannelSubscribed(PLAYER, S2, ROOM));
        assertThat(service.isSubscribed(PLAYER, ROOM)).isTrue();
    }

    @Test
    void unsubscribing_publishes_the_fact_of_that_session() {
        service.open(new OpenSessionCommand(PLAYER, S1));
        service.subscribe(new SubscribeChannelCommand(PLAYER, S1, ROOM));
        facts.clear();

        service.unsubscribe(new UnsubscribeChannelCommand(PLAYER, S1, ROOM));

        assertThat(facts).containsExactly(new ChannelUnsubscribed(PLAYER, S1, ROOM));
        assertThat(service.isSubscribed(PLAYER, ROOM)).isFalse();
    }

    @Test
    void closing_a_session_publishes_its_channels() {
        service.open(new OpenSessionCommand(PLAYER, S1));
        service.subscribe(new SubscribeChannelCommand(PLAYER, S1, ROOM));
        service.subscribe(new SubscribeChannelCommand(PLAYER, S1, TICKET));
        facts.clear();

        service.close(new CloseSessionCommand(PLAYER, S1));

        assertThat(facts).containsExactly(new SessionClosed(PLAYER, S1, Set.of(ROOM, TICKET)));
        assertThat(service.hasSessions(PLAYER)).isFalse();
    }

    @Test
    void unknown_session_or_channel_operations_are_silent() {
        service.subscribe(new SubscribeChannelCommand(PLAYER, S1, ROOM));
        service.unsubscribe(new UnsubscribeChannelCommand(PLAYER, S1, ROOM));
        service.close(new CloseSessionCommand(PLAYER, S1));

        assertThat(facts).isEmpty();
        assertThat(service.hasSessions(PLAYER)).isFalse();
    }

    private static final class InMemorySessions implements Sessions {

        private final Map<PlayerIdentifier, PlayerSessions> stored = new HashMap<>();

        @Override
        public <T> T update(PlayerIdentifier playerId, Function<PlayerSessions, T> change) {
            PlayerSessions current = stored.getOrDefault(playerId, PlayerSessions.empty(playerId));
            T result = change.apply(current);
            stored.put(playerId, current);
            return result;
        }

        @Override
        public boolean isSubscribed(PlayerIdentifier playerId, SessionChannel channel) {
            PlayerSessions current = stored.get(playerId);
            return current != null && current.holds(channel);
        }

        @Override
        public boolean hasSessions(PlayerIdentifier playerId) {
            PlayerSessions current = stored.get(playerId);
            return current != null && current.hasSessions();
        }
    }
}
