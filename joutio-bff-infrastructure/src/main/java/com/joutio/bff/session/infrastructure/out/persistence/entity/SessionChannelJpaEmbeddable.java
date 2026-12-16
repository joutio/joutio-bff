package com.joutio.bff.session.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Un canal typé tel que stocké dans {@code session_channel} : nature du canal et identifiant de sa ressource. */
@Embeddable
@Getter
@EqualsAndHashCode
@NoArgsConstructor
@AllArgsConstructor
public class SessionChannelJpaEmbeddable {

    @Column(name = "channel_type", nullable = false, length = 32)
    private String channelType;

    @Column(name = "resource_id", nullable = false, length = 255)
    private String resourceId;
}
