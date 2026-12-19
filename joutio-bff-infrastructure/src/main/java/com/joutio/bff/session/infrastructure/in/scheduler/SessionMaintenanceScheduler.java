package com.joutio.bff.session.infrastructure.in.scheduler;

import com.joutio.bff.session.application.port.in.MaintainSessionsUseCase;
import com.joutio.bff.session.domain.command.AbandonExpiredHostsCommand;
import com.joutio.bff.session.domain.command.AbandonHostCommand;
import com.joutio.bff.session.domain.command.RenewHostLeaseCommand;
import com.joutio.bff.session.domain.identifier.HostIdentifier;
import jakarta.annotation.PreDestroy;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Le déclencheur de la maintenance des sessions, hors du listener STOMP : au démarrage, ferme les sessions laissées par
 * l'incarnation précédente de l'instance et pose son bail ; toutes les {@code joutio.session.renew-interval} (30 s),
 * renouvelle le bail et ferme les sessions des instances expirées ; à l'arrêt, ferme ses sessions.
 */
@Component
@PrimaryAdapter
public class SessionMaintenanceScheduler {

    private static final Logger logger = LoggerFactory.getLogger(SessionMaintenanceScheduler.class);

    private final MaintainSessionsUseCase sessions;
    private final HostIdentifier host;
    private final Clock clock = Clock.systemUTC();
    private final ScheduledExecutorService scheduler;

    public SessionMaintenanceScheduler(MaintainSessionsUseCase sessions,
                                       HostIdentifier host,
                                       @Value("${joutio.session.renew-interval:30s}") Duration renewInterval) {
        this.sessions = sessions;
        this.host = host;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "session-maintenance");
            thread.setDaemon(true);
            return thread;
        });
        long intervalMillis = renewInterval.toMillis();
        scheduler.scheduleWithFixedDelay(this::maintain, intervalMillis, intervalMillis, TimeUnit.MILLISECONDS);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        try {
            sessions.abandon(new AbandonHostCommand(host, clock.instant()));
            sessions.renew(new RenewHostLeaseCommand(host, clock.instant()));
        } catch (RuntimeException error) {
            logger.warn("Session: initialisation de la maintenance en échec", error);
        }
    }

    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
        try {
            sessions.abandon(new AbandonHostCommand(host, clock.instant()));
        } catch (RuntimeException error) {
            logger.debug("Session: fermeture des sessions à l'arrêt ignorée: {}", error.getMessage());
        }
    }

    private void maintain() {
        try {
            sessions.renew(new RenewHostLeaseCommand(host, clock.instant()));
            sessions.abandonExpired(new AbandonExpiredHostsCommand(clock.instant()));
        } catch (RuntimeException error) {
            logger.warn("Session: maintenance en échec", error);
        }
    }
}
