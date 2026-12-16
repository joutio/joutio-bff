package com.joutio.bff.session.application.entity;

import com.joutio.bff.session.application.aggregate.PlayerSessions;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.SessionChannel;
import org.jmolecules.ddd.types.Entity;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Une connexion STOMP ouverte d'un joueur, entité interne de l'agrégat {@link PlayerSessions} : son identité est
 * l'identifiant attribué par le broker, et elle tient les canaux auxquels elle est actuellement abonnée. Une session
 * n'existe pas hors de son joueur ; son identité ne dépend pas de ses canaux.
 */
public final class SessionEntity implements Entity<PlayerSessions, SessionIdentifier> {

    private final SessionIdentifier id;
    private final Set<SessionChannel> channels;

    public SessionEntity(SessionIdentifier id, Set<SessionChannel> channels) {
        this.id = Objects.requireNonNull(id, "id");
        this.channels = new HashSet<>(Objects.requireNonNull(channels, "channels"));
    }

    public SessionEntity(SessionIdentifier id) {
        this(id, Set.of());
    }

    @Override
    public SessionIdentifier getId() {
        return id;
    }

    /** Les canaux tenus par cette session, en lecture seule. */
    public Set<SessionChannel> channels() {
        return Set.copyOf(channels);
    }

    /** Cette session tient-elle ce canal ? */
    public boolean holds(SessionChannel channel) {
        return channels.contains(Objects.requireNonNull(channel, "channel"));
    }

    /** Abonne la session au canal ; sans effet si elle le tient déjà. */
    public void subscribe(SessionChannel channel) {
        channels.add(Objects.requireNonNull(channel, "channel"));
    }

    /**
     * Retire le canal de la session ; rend {@code true} si la session le tenait, {@code false} sinon.
     */
    public boolean unsubscribe(SessionChannel channel) {
        return channels.remove(Objects.requireNonNull(channel, "channel"));
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof SessionEntity session && id.equals(session.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
