package com.joutio.bff.session.infrastructure.out.persistence.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/**
 * Une session STOMP d'un joueur (table {@code player_session}) : l'instance qui la porte, l'instant de sa déconnexion
 * ({@code null} tant qu'elle est connectée) et ses abonnements ({@code session_subscription}).
 */
@Entity
@Table(name = "player_session")
@Getter
@Setter
@NoArgsConstructor
public class PlayerSessionJpaEntity {

    @Id
    @Column(name = "session_id", nullable = false, length = 128)
    private String sessionId;

    @Column(name = "player_id", nullable = false, length = 64)
    private String playerId;

    @Column(name = "host", nullable = false, length = 255)
    private String host;

    @Column(name = "disconnected_at")
    private Instant disconnectedAt;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "session_subscription", joinColumns = @JoinColumn(name = "session_id"))
    private Set<SessionSubscriptionJpaEmbeddable> subscriptions = new HashSet<>();

    public PlayerSessionJpaEntity(String sessionId,
                                  String playerId,
                                  String host,
                                  Instant disconnectedAt,
                                  Set<SessionSubscriptionJpaEmbeddable> subscriptions) {
        this.sessionId = sessionId;
        this.playerId = playerId;
        this.host = host;
        this.disconnectedAt = disconnectedAt;
        this.subscriptions = new HashSet<>(subscriptions);
    }
}
