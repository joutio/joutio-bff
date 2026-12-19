package com.joutio.bff.catalog.infrastructure.in.websocket;

import com.joutio.bff.account.application.port.in.ReadCurrentSessionPlayerUseCase;
import com.joutio.bff.account.domain.model.ReadCurrentSessionPlayerQuery;
import com.joutio.bff.account.domain.model.SessionCredentials;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.catalog.application.port.in.ResolveQueryUseCase;
import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.domain.exception.BaseProblem;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageHandler;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.broker.AbstractBrokerMessageHandler;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.ExecutorChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.security.Principal;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Canal entrant STOMP des requêtes.
 *
 * <p>Avant le broker, le contrôle d'accès (le broker diffuse ensuite à tous les abonnés de la destination) :</p>
 * <ul>
 *   <li>{@code SUBSCRIBE} refusé (anonyme, requête inconnue sous {@code /topic/queries/}, règle de la requête) : la trame est
 *   abandonnée, aucun abonnement n'existe, et le problème est poussé au joueur sur {@code /user/queue/queries}. La
 *   connexion et ses autres abonnements restent ouverts.</li>
 *   <li>{@code SEND} vers une requête : abandonné, seul le BFF y publie.</li>
 * </ul>
 *
 * <p>Après le broker, le suivi des abonnements ({@code SUBSCRIBE}, {@code UNSUBSCRIBE}, {@code DISCONNECT}) par
 * {@link QuerySubscriptions} : l'abonné est déjà inscrit quand le pont lui envoie la valeur courante.</p>
 */
@Configuration(proxyBeanMethods = false)
@PrimaryAdapter
public class QueryChannelConfiguration implements WebSocketMessageBrokerConfigurer {

    public static final String ERROR_QUEUE = "/queue/queries";

    private final ObjectProvider<ResolveQueryUseCase> queries;
    private final ObjectProvider<ReadCurrentSessionPlayerUseCase> sessionPlayers;
    private final ObjectProvider<SimpMessagingTemplate> messagingTemplate;
    private final ObjectProvider<QuerySubscriptions> subscriptions;
    private final ObjectProvider<NotificationToasts> toasts;
    private final Clock clock;

    /** Fournisseurs paresseux : les configurers STOMP sont créés avant le bus de requêtes et le broker. */
    public QueryChannelConfiguration(ObjectProvider<ResolveQueryUseCase> queries,
                                     ObjectProvider<ReadCurrentSessionPlayerUseCase> sessionPlayers,
                                     ObjectProvider<SimpMessagingTemplate> messagingTemplate,
                                     ObjectProvider<QuerySubscriptions> subscriptions,
                                     ObjectProvider<NotificationToasts> toasts,
                                     Clock clock) {
        this.clock = clock;
        this.queries = queries;
        this.sessionPlayers = sessionPlayers;
        this.messagingTemplate = messagingTemplate;
        this.subscriptions = subscriptions;
        this.toasts = toasts;
    }

    /**
     * Trames d'une même session traitées dans leur ordre d'arrivée : sans cela, le pool du canal entrant peut traiter un
     * {@code UNSUBSCRIBE} avant le {@code SUBSCRIBE} qui le précède, et le relais reste tenu jusqu'à la déconnexion.
     */
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.setPreserveReceiveOrder(true);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new QueryChannelInterceptor(queries, sessionPlayers, messagingTemplate, clock),
                new QueryBrokerTracker(subscriptions, toasts));
    }

    /** Suit les abonnements une fois traités par le broker, dans l'ordre où il les a vus. */
    static final class QueryBrokerTracker implements ExecutorChannelInterceptor {

        private final ObjectProvider<QuerySubscriptions> subscriptions;
        private final ObjectProvider<NotificationToasts> toasts;

        QueryBrokerTracker(ObjectProvider<QuerySubscriptions> subscriptions, ObjectProvider<NotificationToasts> toasts) {
            this.subscriptions = subscriptions;
            this.toasts = toasts;
        }

        @Override
        public void afterMessageHandled(Message<?> message, MessageChannel channel, MessageHandler handler,
                                        Exception failure) {
            if (failure != null || !(handler instanceof AbstractBrokerMessageHandler)) {
                return;
            }
            MessageHeaders headers = message.getHeaders();
            SimpMessageType type = SimpMessageHeaderAccessor.getMessageType(headers);
            String sessionId = SimpMessageHeaderAccessor.getSessionId(headers);
            String subscriptionId = SimpMessageHeaderAccessor.getSubscriptionId(headers);
            String destination = SimpMessageHeaderAccessor.getDestination(headers);
            if (type == null || sessionId == null) {
                return;
            }
            switch (type) {
                case SUBSCRIBE -> {
                    if (subscriptionId != null && destination != null) {
                        subscriptions.getObject().subscribed(sessionId, subscriptionId, destination);
                        toasts.getObject().subscribed(sessionId, subscriptionId, destination);
                    }
                }
                case UNSUBSCRIBE -> {
                    if (subscriptionId != null) {
                        subscriptions.getObject().unsubscribed(sessionId, subscriptionId);
                        toasts.getObject().unsubscribed(sessionId, subscriptionId);
                    }
                }
                case DISCONNECT -> {
                    subscriptions.getObject().disconnected(sessionId);
                    toasts.getObject().disconnected(sessionId);
                }
                default -> {
                }
            }
        }
    }

    static final class QueryChannelInterceptor implements ChannelInterceptor {

        private static final Logger logger = LoggerFactory.getLogger(QueryChannelInterceptor.class);

        private final ObjectProvider<ResolveQueryUseCase> queries;
        private final ObjectProvider<ReadCurrentSessionPlayerUseCase> sessionPlayers;
        private final ObjectProvider<SimpMessagingTemplate> messagingTemplate;
        private final Clock clock;

        QueryChannelInterceptor(ObjectProvider<ResolveQueryUseCase> queries,
                                ObjectProvider<ReadCurrentSessionPlayerUseCase> sessionPlayers,
                                ObjectProvider<SimpMessagingTemplate> messagingTemplate,
                                Clock clock) {
            this.clock = clock;
            this.queries = queries;
            this.sessionPlayers = sessionPlayers;
            this.messagingTemplate = messagingTemplate;
        }

        @Override
        public Message<?> preSend(Message<?> message, MessageChannel channel) {
            StompHeaderAccessor frame = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
            if (frame == null || frame.getDestination() == null) {
                return message;
            }
            String destination = frame.getDestination();
            BaseProblem refusal;
            var toastRecipient = NotificationToasts.recipientOf(destination);
            if (toastRecipient.isPresent()) {
                if (!StompCommand.SUBSCRIBE.equals(frame.getCommand())) {
                    return message;
                }
                Principal user = frame.getUser();
                SessionPlayer sessionPlayer = user == null ? null : player(user);
                if (sessionPlayer != null && sessionPlayer.allowed()
                        && toastRecipient.get().equals(sessionPlayer.userId().value())) {
                    return message;
                }
                refusal = BffError.QUERY_FORBIDDEN.problem().with("query", destination);
                logger.info("Notification subscription refused: destination={}, userId={}, type={}",
                        destination, user == null ? null : user.getName(), refusal.getType());
                if (user != null) {
                    Map<String, Object> problem = new LinkedHashMap<>();
                    problem.put("type", refusal.getType());
                    problem.put("title", refusal.getTitle());
                    problem.put("detail", refusal.getDetail());
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("destination", destination);
                    payload.put("problem", problem);
                    messagingTemplate.getObject().convertAndSendToUser(user.getName(), ERROR_QUEUE, payload);
                }
                return null;
            }
            var target = queries.getObject().resolve(destination);
            boolean served = target.isPresent() || destination.startsWith(SubscribableQueryDeclaration.DESTINATION_PREFIX);
            if (!served) {
                return message;
            }
            if (StompCommand.SEND.equals(frame.getCommand())) {
                return null;
            }
            if (!StompCommand.SUBSCRIBE.equals(frame.getCommand())) {
                return message;
            }
            Principal user = frame.getUser();
            SessionPlayer sessionPlayer = user == null ? null : player(user);
            if (target.isEmpty()) {
                refusal = BffError.UNKNOWN_QUERY.problem().with("query", destination);
            } else if (sessionPlayer == null || !sessionPlayer.allowed()
                    || !target.get().source().canSubscribe(sessionPlayer, target.get().key())) {
                refusal = BffError.QUERY_FORBIDDEN.problem()
                        .with("query", destination)
                        .with("key", (target.get().key()));
            } else {
                return message;
            }
            logger.info("SubscribableQueryDeclaration subscription refused: destination={}, userId={}, type={}",
                    destination, user == null ? null : user.getName(), refusal.getType());
            if (user != null) {
                Map<String, Object> problem = new LinkedHashMap<>();
                problem.put("type", refusal.getType());
                problem.put("title", refusal.getTitle());
                problem.put("detail", refusal.getDetail());
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("destination", destination);
                payload.put("problem", problem);
                messagingTemplate.getObject().convertAndSendToUser(user.getName(), ERROR_QUEUE, payload);
            }
            return null;
        }

        /** Le joueur de la session STOMP ({@code Principal} posé par le SDK au {@code CONNECT}). */
        private SessionPlayer player(Principal user) {
            SessionCredentials credentials = SessionCredentials.player(new UserIdentifier(user.getName()));
            return sessionPlayers.getObject().current(new ReadCurrentSessionPlayerQuery(credentials, clock.instant()));
        }
    }
}
