package com.joutio.bff.catalog.infrastructure.in.websocket;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.account.domain.model.SessionCredentials;
import com.joutio.bff.account.application.port.in.ResolveSessionPlayerUseCase;
import com.joutio.axon.grpc.BusSerializer;
import com.joutio.bff.catalog.application.service.QueryService;
import com.joutio.bff.catalog.application.service.TestQueries;
import com.joutio.bff.catalog.application.port.in.ResolveQueryUseCase;
import org.axonframework.queryhandling.QueryBus;
import org.axonframework.serialization.json.JacksonSerializer;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageHandler;
import org.springframework.messaging.SubscribableChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.broker.SimpleBrokerMessageHandler;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class QueryChannelConfigurationTest {

    private final SimpMessagingTemplate messaging = mock(SimpMessagingTemplate.class);
    private final QueryChannelConfiguration.QueryChannelInterceptor interceptor;

    @SuppressWarnings("unchecked")
    QueryChannelConfigurationTest() {
        ObjectProvider<SimpMessagingTemplate> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(messaging);
        ObjectProvider<ResolveQueryUseCase> queries = mock(ObjectProvider.class);
        when(queries.getObject()).thenReturn(new QueryService(List.of(TestQueries.score()),
                TestQueries.bus(mock(QueryBus.class), new BusSerializer(JacksonSerializer.defaultSerializer()))));
        ResolveSessionPlayerUseCase resolver = mock(ResolveSessionPlayerUseCase.class);
        when(resolver.current(any())).thenAnswer(invocation -> {
            SessionCredentials credentials = invocation.getArgument(0);
            return TestSessions.player(credentials.userId().value());
        });
        ObjectProvider<ResolveSessionPlayerUseCase> sessionPlayers = mock(ObjectProvider.class);
        when(sessionPlayers.getObject()).thenReturn(resolver);
        interceptor = new QueryChannelConfiguration.QueryChannelInterceptor(queries, sessionPlayers, provider);
    }

    @Test
    void lets_through_allowed_subscriptions_and_other_destinations() {
        var own = frame(StompCommand.SUBSCRIBE, "/topic/queries/score/u1", "u1");
        var other = frame(StompCommand.SUBSCRIBE, "/topic/games/g1", "u1");
        var unsubscribe = frame(StompCommand.UNSUBSCRIBE, "/topic/queries/score/u2", "u1");

        assertThat(interceptor.preSend(own, null)).isSameAs(own);
        assertThat(interceptor.preSend(other, null)).isSameAs(other);
        assertThat(interceptor.preSend(unsubscribe, null)).isSameAs(unsubscribe);
        verify(messaging, never()).convertAndSendToUser(anyString(), anyString(), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void drops_a_forbidden_subscription_and_tells_the_player() {
        assertThat(interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/topic/queries/score/u2", "u1"), null)).isNull();

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(messaging).convertAndSendToUser(eq("u1"), eq("/queue/queries"), payload.capture());
        Map<String, Object> body = (Map<String, Object>) payload.getValue();
        assertThat(body).containsEntry("destination", "/topic/queries/score/u2");
        assertThat((Map<String, Object>) body.get("problem")).containsEntry("type", "urn:joutio:bff:query:forbidden");
    }

    @Test
    @SuppressWarnings("unchecked")
    void drops_an_unknown_query() {
        assertThat(interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/topic/queries/nope/u1", "u1"), null)).isNull();

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(messaging).convertAndSendToUser(eq("u1"), eq("/queue/queries"), payload.capture());
        assertThat((Map<String, Object>) ((Map<String, Object>) payload.getValue()).get("problem"))
                .containsEntry("type", "urn:joutio:bff:query:unknown");
    }

    @Test
    void drops_anonymous_subscriptions_and_client_publication_silently() {
        assertThat(interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/topic/queries/score/u1", null), null)).isNull();
        assertThat(interceptor.preSend(frame(StompCommand.SEND, "/topic/queries/score/u1", "u1"), null)).isNull();
        verify(messaging, never()).convertAndSendToUser(anyString(), anyString(), any());
    }

    @Test
    void lets_a_player_subscribe_to_its_own_notification_toasts() {
        var own = frame(StompCommand.SUBSCRIBE, "/topic/notifications/u1", "u1");

        assertThat(interceptor.preSend(own, null)).isSameAs(own);
        verify(messaging, never()).convertAndSendToUser(anyString(), anyString(), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void drops_another_players_toast_subscription_and_tells_the_player() {
        assertThat(interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/topic/notifications/u2", "u1"), null))
                .isNull();

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(messaging).convertAndSendToUser(eq("u1"), eq("/queue/queries"), payload.capture());
        Map<String, Object> body = (Map<String, Object>) payload.getValue();
        assertThat(body).containsEntry("destination", "/topic/notifications/u2");
        assertThat((Map<String, Object>) body.get("problem")).containsEntry("type", "urn:joutio:bff:query:forbidden");
    }

    @Test
    @SuppressWarnings("unchecked")
    void tracks_subscriptions_once_the_broker_handled_them() {
        QuerySubscriptions subscriptions = mock(QuerySubscriptions.class);
        NotificationToasts toasts = mock(NotificationToasts.class);
        var tracker = tracker(subscriptions, toasts);

        tracker.afterMessageHandled(simp(SimpMessageType.SUBSCRIBE, "s1", "sub-1", "/topic/queries/score/u1"), null,
                broker(), null);
        tracker.afterMessageHandled(simp(SimpMessageType.SUBSCRIBE, "s1", "sub-2", "/topic/notifications/u1"), null,
                broker(), null);
        tracker.afterMessageHandled(simp(SimpMessageType.UNSUBSCRIBE, "s1", "sub-1", null), null, broker(), null);
        tracker.afterMessageHandled(simp(SimpMessageType.DISCONNECT, "s1", null, null), null, broker(), null);

        verify(subscriptions).subscribed("s1", "sub-1", "/topic/queries/score/u1");
        verify(subscriptions).subscribed("s1", "sub-2", "/topic/notifications/u1");
        verify(toasts).subscribed("s1", "sub-2", "/topic/notifications/u1");
        verify(subscriptions).unsubscribed("s1", "sub-1");
        verify(toasts).unsubscribed("s1", "sub-1");
        verify(subscriptions).disconnected("s1");
        verify(toasts).disconnected("s1");
    }

    @Test
    void ignores_other_handlers_and_failures() {
        QuerySubscriptions subscriptions = mock(QuerySubscriptions.class);
        NotificationToasts toasts = mock(NotificationToasts.class);
        var tracker = tracker(subscriptions, toasts);
        var subscribe = simp(SimpMessageType.SUBSCRIBE, "s1", "sub-1", "/topic/queries/score/u1");

        tracker.afterMessageHandled(subscribe, null, mock(MessageHandler.class), null);
        tracker.afterMessageHandled(subscribe, null, broker(), new IllegalStateException("boom"));

        verifyNoInteractions(subscriptions, toasts);
    }

    @SuppressWarnings("unchecked")
    private static QueryChannelConfiguration.QueryBrokerTracker tracker(QuerySubscriptions subscriptions,
                                                                        NotificationToasts toasts) {
        ObjectProvider<QuerySubscriptions> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(subscriptions);
        ObjectProvider<NotificationToasts> toastProvider = mock(ObjectProvider.class);
        when(toastProvider.getObject()).thenReturn(toasts);
        return new QueryChannelConfiguration.QueryBrokerTracker(provider, toastProvider);
    }

    private static MessageHandler broker() {
        return new SimpleBrokerMessageHandler(mock(SubscribableChannel.class), mock(MessageChannel.class),
                mock(SubscribableChannel.class), List.of("/topic"));
    }

    private static Message<byte[]> simp(SimpMessageType type, String session, String subscription,
                                        String destination) {
        SimpMessageHeaderAccessor headers = SimpMessageHeaderAccessor.create(type);
        headers.setSessionId(session);
        if (subscription != null) headers.setSubscriptionId(subscription);
        if (destination != null) headers.setDestination(destination);
        return MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders());
    }

    private static Message<byte[]> frame(StompCommand command, String destination, String userId) {
        var accessor = StompHeaderAccessor.create(command);
        accessor.setDestination(destination);
        if (userId != null) accessor.setUser(() -> userId);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
