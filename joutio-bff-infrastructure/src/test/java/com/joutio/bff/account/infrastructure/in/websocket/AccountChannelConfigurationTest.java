package com.joutio.bff.account.infrastructure.in.websocket;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.account.application.port.in.ResolveSessionPlayerUseCase;
import com.joutio.bff.account.domain.model.SessionCredentials;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.account.domain.model.SessionStanding;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

import java.security.Principal;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Un compte non autorisé ne s'abonne à rien ; un compte autorisé, et toute autre trame, passent. */
class AccountChannelConfigurationTest {

    private final MessageChannel channel = mock(MessageChannel.class);

    @Test
    void the_subscription_of_an_allowed_account_passes() {
        Message<byte[]> subscribe = frame(StompCommand.SUBSCRIBE, () -> "u1");

        assertThat(interceptor(TestSessions.player("u1")).preSend(subscribe, channel)).isSameAs(subscribe);
    }

    @Test
    void the_subscription_of_a_suspended_account_is_dropped() {
        SessionPlayer suspended = new SessionPlayer(new UserIdentifier("u1"), false, SessionStanding.SUSPENDED, null,
                false);

        assertThat(interceptor(suspended).preSend(frame(StompCommand.SUBSCRIBE, () -> "u1"), channel)).isNull();
    }

    @Test
    void other_frames_pass() {
        SessionPlayer suspended = new SessionPlayer(new UserIdentifier("u1"), false, SessionStanding.SUSPENDED, null,
                false);
        Message<byte[]> send = frame(StompCommand.SEND, () -> "u1");

        assertThat(interceptor(suspended).preSend(send, channel)).isSameAs(send);
    }

    @SuppressWarnings("unchecked")
    private static AccountChannelConfiguration.AccountChannelInterceptor interceptor(SessionPlayer player) {
        ObjectProvider<ResolveSessionPlayerUseCase> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(new ResolveSessionPlayerUseCase() {
            @Override
            public CompletableFuture<SessionPlayer> resolve(SessionCredentials credentials) {
                return CompletableFuture.completedFuture(player);
            }

            @Override
            public SessionPlayer current(SessionCredentials credentials) {
                return player;
            }
        });
        return new AccountChannelConfiguration.AccountChannelInterceptor(provider);
    }

    private static Message<byte[]> frame(StompCommand command, Principal user) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setSessionId("s1");
        accessor.setDestination("/topic/rooms/r1/presence");
        accessor.setUser(user);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
