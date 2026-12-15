package com.joutio.bff.application.service.topic;

import org.jmolecules.ddd.annotation.Service;
import com.joutio.bff.application.policy.PremiumAccessPolicy;

import com.joutio.bff.application.command.Caller;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.model.Requester;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/**
 * Le {@link Requester} des commandes de theme : le joueur connecté, avec son Premium lu sans bloquer ; un
 * administrateur ({@code ROLE_ADMIN}) agit en staff (avenant du 2026-12-02 de l'ADR 0002). Theme juge les droits.
 */
@Component
@Service
public class Requesters {

    private final PremiumAccessPolicy premium;

    public Requesters(PremiumAccessPolicy premium) {
        this.premium = premium;
    }

    public CompletableFuture<Requester> of(Caller caller) {
        if (caller.admin()) {
            Requester staff = Requester.staff(new PlayerIdentifier(caller.userId()));
            return CompletableFuture.completedFuture(staff);
        }
        return player(caller.userId());
    }

    public CompletableFuture<Requester> player(String userId) {
        PlayerIdentifier playerId = new PlayerIdentifier(userId);
        return premium.premium(userId).thenApply(isPremium -> Requester.player(playerId, isPremium));
    }
}
