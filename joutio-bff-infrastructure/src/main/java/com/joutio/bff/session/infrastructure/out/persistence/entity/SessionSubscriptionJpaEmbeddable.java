package com.joutio.bff.session.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Un abonnement STOMP d'une session tel que stocké dans {@code session_subscription}. */
@Embeddable
@Getter
@EqualsAndHashCode
@NoArgsConstructor
@AllArgsConstructor
public class SessionSubscriptionJpaEmbeddable {

    @Column(name = "subscription_id", nullable = false, length = 128)
    private String subscriptionId;

    @Column(name = "channel", nullable = false, length = 255)
    private String channel;
}
