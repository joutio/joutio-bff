package com.joutio.bff.feed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.util.retry.Retry;

import java.time.Duration;

/**
 * Une requête d'abonnement qui perd ses fournisseurs se rouvre seule, à délais croissants (1 s, puis jusqu'à 30 s).
 */
final class Reopening {

    private static final Logger logger = LoggerFactory.getLogger(Reopening.class);
    private static final Duration FIRST_REOPEN = Duration.ofSeconds(1);
    private static final Duration MAX_REOPEN = Duration.ofSeconds(30);

    private Reopening() {
    }

    static <T> Flux<T> of(String name, Flux<T> source) {
        return source.retryWhen(Retry.backoff(Long.MAX_VALUE, FIRST_REOPEN)
                .maxBackoff(MAX_REOPEN)
                .doBeforeRetry(retry -> logger.warn("Subscription source {} lost its providers, reopening: {}", name,
                        retry.failure().toString())));
    }
}
