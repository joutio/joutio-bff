package com.joutio.bff.session.infrastructure.out.persistence.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** Une session STOMP (table {@code player_session}) et ses canaux de présence (table {@code session_channel}). */
@Entity
@Table(name = "player_session")
@Getter
@Setter
@NoArgsConstructor
public class SessionJpaEntity {

    @Id
    @Column(name = "session_id", nullable = false, length = 128)
    private String sessionId;
    @Column(name = "player_id", nullable = false, length = 64)
    private String playerId;
    @Column(name = "pod", nullable = false)
    private String pod;
    @Column(name = "renewed_at", nullable = false)
    private Instant renewedAt;
    /** Abonnement → canal de présence. */
    @ElementCollection
    @CollectionTable(name = "session_channel", joinColumns = @JoinColumn(name = "session_id"))
    @MapKeyColumn(name = "subscription_id", length = 128)
    @Column(name = "channel", nullable = false)
    private Map<String, String> channels = new HashMap<>();
}
