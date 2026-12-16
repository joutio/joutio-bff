package com.joutio.bff.session.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** La propriété technique d'une session par une instance du BFF (table {@code session_owner}). */
@Entity
@Table(name = "session_owner")
@Getter
@Setter
@NoArgsConstructor
public class SessionOwnerJpaEntity {

    @Id
    @Column(name = "session_id", nullable = false, length = 128)
    private String sessionId;

    @Column(name = "player_id", nullable = false, length = 64)
    private String playerId;

    @Column(name = "pod", nullable = false, length = 255)
    private String pod;

    public SessionOwnerJpaEntity(String sessionId, String playerId, String pod) {
        this.sessionId = sessionId;
        this.playerId = playerId;
        this.pod = pod;
    }
}
