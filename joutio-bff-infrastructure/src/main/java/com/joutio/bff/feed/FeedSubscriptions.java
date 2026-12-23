package com.joutio.bff.feed;

import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.SessionUnsubscribeEvent;

import java.time.Duration;

/**
 * Le fil personnel {@code /user/queue/feed} ({@link PersonalQueue}) : les signaux du joueur ({@link FeedSources}),
 * ouverts sur chaque pod où une de ses sessions s'abonne, fermés 5 s après le dernier départ. Le fil ne rejoue rien :
 * l'écran vient d'être lu.
 */
@Component
public class FeedSubscriptions {

    public static final String DESTINATION = "/user/queue/feed";

    private static final Duration LINGER = Duration.ofSeconds(5);

    private final PersonalQueue feed;

    @Autowired
    public FeedSubscriptions(FeedSources sources, SimpMessageSendingOperations messaging) {
        this(sources, messaging, LINGER);
    }

    FeedSubscriptions(FeedSources sources, SimpMessageSendingOperations messaging, Duration linger) {
        this.feed = new PersonalQueue("feed", sources::signals, messaging, linger);
    }

    @EventListener
    public void onSubscribe(SessionSubscribeEvent event) {
        feed.subscribed(event);
    }

    @EventListener
    public void onUnsubscribe(SessionUnsubscribeEvent event) {
        feed.unsubscribed(event);
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        feed.disconnected(event);
    }

    @PreDestroy
    public void shutdown() {
        feed.close();
    }

    int openFeeds() {
        return feed.openStreams();
    }
}
