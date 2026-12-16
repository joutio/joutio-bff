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

import java.util.HashSet;
import java.util.Set;

/** Une session STOMP d'un joueur (table {@code player_session}) et les canaux qu'elle tient ({@code session_channel}). */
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

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "session_channel", joinColumns = @JoinColumn(name = "session_id"))
    private Set<SessionChannelJpaEmbeddable> channels = new HashSet<>();

    public PlayerSessionJpaEntity(String sessionId, String playerId, Set<SessionChannelJpaEmbeddable> channels) {
        this.sessionId = sessionId;
        this.playerId = playerId;
        this.channels = new HashSet<>(channels);
    }
}
