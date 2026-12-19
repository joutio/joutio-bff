package com.joutio.bff.account.application.port.in;

import com.joutio.bff.account.domain.model.ResolveSessionPlayerQuery;
import com.joutio.bff.account.domain.model.SessionPlayer;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/**
 * Résoudre le joueur connecté, construit depuis son jeton et son compte suivi en mémoire (un abonnement
 * {@code GetUserQuery} par joueur actif), dès que son compte est reçu.
 */
@PrimaryPort
public interface ResolveSessionPlayerUseCase {

    /** Immédiat si son compte est déjà suivi ; un compte illisible donne un joueur {@code UNVERIFIED}. */
    CompletableFuture<SessionPlayer> resolve(ResolveSessionPlayerQuery query);
}
