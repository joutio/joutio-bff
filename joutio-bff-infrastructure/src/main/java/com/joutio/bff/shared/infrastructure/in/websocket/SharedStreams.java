package com.joutio.bff.shared.infrastructure.in.websocket;

import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.jspecify.annotations.Nullable;
import reactor.core.Disposable;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * Des flux partagés par clé sur ce pod, comptés par références : le premier abonné ouvre le flux, le dernier parti le
 * ferme après {@code linger} (aussitôt s'il est nul). Un abonné revenu pendant ce délai garde le flux ouvert. Le
 * compteur et la fermeture différée sont gardés par {@code ConcurrentHashMap.compute}.
 */
@PrimaryAdapter
public final class SharedStreams<K> {

    private final Function<K, Disposable> opener;
    private final Duration linger;
    private final ScheduledExecutorService scheduler;
    private final Map<K, Stream> streams = new ConcurrentHashMap<>();

    /**
     * @param opener ouvre le flux d'une clé ; le {@link Disposable} rendu le ferme
     */
    public SharedStreams(Function<K, Disposable> opener, Duration linger, ScheduledExecutorService scheduler) {
        this.opener = opener;
        this.linger = linger;
        this.scheduler = scheduler;
    }

    /** Un abonné de plus : ouvre le flux s'il n'est pas déjà ouvert. */
    public void acquire(K key) {
        AtomicReference<@Nullable Stream> created = new AtomicReference<>();
        streams.compute(key, (_, existing) -> {
            Stream current = existing;
            if (current == null) {
                current = new Stream(key);
                created.set(current);
            }
            current.subscribers++;
            current.keep();
            return current;
        });
        Stream opening = created.get();
        if (opening != null) {
            opening.open();
        }
    }

    /** Un abonné de moins : le dernier parti ferme le flux, après {@code linger}. */
    public void release(K key) {
        AtomicReference<@Nullable Stream> closing = new AtomicReference<>();
        streams.computeIfPresent(key, (_, stream) -> {
            if (--stream.subscribers > 0) {
                return stream;
            }
            if (linger.isZero()) {
                closing.set(stream);
                return null;
            }
            stream.expireLater();
            return stream;
        });
        Stream closed = closing.get();
        if (closed != null) {
            closed.close();
        }
    }

    /** Ferme tous les flux (arrêt du pod). */
    public void closeAll() {
        streams.values().forEach(Stream::close);
        streams.clear();
    }

    /** Flux ouverts, fermetures différées comprises. */
    public int open() {
        return streams.size();
    }

    private void expire(K key, Stream expiring) {
        AtomicReference<@Nullable Stream> closing = new AtomicReference<>();
        streams.computeIfPresent(key, (_, stream) -> {
            if (stream != expiring || stream.subscribers > 0) {
                return stream;
            }
            closing.set(stream);
            return null;
        });
        Stream closed = closing.get();
        if (closed != null) {
            closed.close();
        }
    }

    /** Le flux d'une clé : ses abonnés, sa fermeture différée et son abonnement amont. */
    private final class Stream {

        private final K key;
        private int subscribers;
        private ScheduledFuture<?> expiry;
        private Disposable upstream;
        private boolean closed;

        Stream(K key) {
            this.key = key;
        }

        void keep() {
            if (expiry != null) {
                expiry.cancel(false);
                expiry = null;
            }
        }

        void expireLater() {
            try {
                expiry = scheduler.schedule(() -> expire(key, this), linger.toMillis(), TimeUnit.MILLISECONDS);
            } catch (RejectedExecutionException stopped) {
                // Pod en arrêt : tout est fermé par closeAll().
            }
        }

        synchronized void open() {
            if (!closed) {
                upstream = opener.apply(key);
            }
        }

        synchronized void close() {
            closed = true;
            if (upstream != null) {
                upstream.dispose();
                upstream = null;
            }
        }
    }
}
