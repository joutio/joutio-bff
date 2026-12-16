package com.joutio.bff.session.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** La racine des sessions d'un joueur (table {@code player_sessions}) : verrou optimiste par joueur. */
@Entity
@Table(name = "player_sessions")
@Getter
@Setter
@NoArgsConstructor
public class PlayerSessionsJpaEntity {

    @Id
    @Column(name = "player_id", nullable = false, length = 64)
    private String playerId;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public PlayerSessionsJpaEntity(String playerId, Instant updatedAt) {
        this.playerId = playerId;
        this.updatedAt = updatedAt;
    }
}
