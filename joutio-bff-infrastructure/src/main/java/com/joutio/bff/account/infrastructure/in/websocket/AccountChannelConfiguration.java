package com.joutio.bff.account.infrastructure.in.websocket;

import com.joutio.bff.account.application.port.in.ReadCurrentSessionPlayerUseCase;
import com.joutio.bff.account.domain.model.ReadCurrentSessionPlayerQuery;
import com.joutio.bff.account.domain.model.SessionCredentials;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.security.Principal;
import java.time.Clock;

/**
 * Un compte non autorisé (suspendu, inconnu, supprimé) ne s'abonne à rien en STOMP : son {@code SUBSCRIBE} est
 * abandonné avant le broker, aucun abonnement n'existe et aucun événement d'abonnement ne part. Le joueur vient du
 * {@code Principal} posé par le SDK au {@code CONNECT} et de son compte suivi ({@link ReadCurrentSessionPlayerUseCase}),
 * sans attente.
 */
@Configuration(proxyBeanMethods = false)
@PrimaryAdapter
public class AccountChannelConfiguration implements WebSocketMessageBrokerConfigurer {

    private final ObjectProvider<ReadCurrentSessionPlayerUseCase> sessionPlayers;
    private final Clock clock;

    /** Fournisseur paresseux : les configurers STOMP sont créés avant les services. */
    public AccountChannelConfiguration(ObjectProvider<ReadCurrentSessionPlayerUseCase> sessionPlayers, Clock clock) {
        this.sessionPlayers = sessionPlayers;
        this.clock = clock;
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new AccountChannelInterceptor(sessionPlayers, clock));
    }

    /** Abandonne le {@code SUBSCRIBE} d'un compte non autorisé. */
    static final class AccountChannelInterceptor implements ChannelInterceptor {

        private static final Logger logger = LoggerFactory.getLogger(AccountChannelInterceptor.class);

        private final ObjectProvider<ReadCurrentSessionPlayerUseCase> sessionPlayers;
        private final Clock clock;

        AccountChannelInterceptor(ObjectProvider<ReadCurrentSessionPlayerUseCase> sessionPlayers, Clock clock) {
            this.sessionPlayers = sessionPlayers;
            this.clock = clock;
        }

        @Override
        public Message<?> preSend(Message<?> message, MessageChannel channel) {
            StompHeaderAccessor frame = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
            if (frame == null || !StompCommand.SUBSCRIBE.equals(frame.getCommand())) {
                return message;
            }
            Principal user = frame.getUser();
            if (user == null) {
                return message;
            }
            SessionCredentials credentials = SessionCredentials.player(new UserIdentifier(user.getName()));
            SessionPlayer player = sessionPlayers.getObject().current(new ReadCurrentSessionPlayerQuery(credentials, clock.instant()));
            if (player.allowed()) {
                return message;
            }
            logger.warn("STOMP subscription refused for a disallowed account: userId={}, destination={}",
                    user.getName(), frame.getDestination());
            return null;
        }
    }
}
