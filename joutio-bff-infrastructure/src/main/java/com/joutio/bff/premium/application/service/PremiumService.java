package com.joutio.bff.premium.application.service;

import com.joutio.bff.premium.domain.port.in.ReadPremiumUseCase;
import com.joutio.bff.premium.domain.port.out.PremiumEntitlementPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.annotation.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Droit Premium effectif d'un joueur, lu sans bloquer chez identity, qui le juge (accordé, non échu, compte actif) :
 * un achat ou un retrait compte dès la commande suivante, sans attendre le renouvellement du jeton
 * (premium/specs/entitlements.md § 3).
 */
@Service
public class PremiumService implements ReadPremiumUseCase {

    private final PremiumEntitlementPort entitlements;

    public PremiumService(PremiumEntitlementPort entitlements) {
        this.entitlements = entitlements;
    }

    @Override
    public CompletableFuture<Boolean> premium(UserIdentifier userId) {
        return entitlements.premium(userId);
    }
}
