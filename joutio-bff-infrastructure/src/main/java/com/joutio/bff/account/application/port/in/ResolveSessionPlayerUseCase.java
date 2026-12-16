package com.joutio.bff.account.application.port.in;

import com.joutio.bff.account.domain.model.SessionCredentials;
import com.joutio.bff.account.domain.model.SessionPlayer;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/**
 * Le joueur connecté, construit depuis son jeton et son compte suivi en mémoire (un abonnement {@code GetUserQuery} par
 * joueur actif) : le même en HTTP et en STOMP.
 */
@PrimaryPort
public interface ResolveSessionPlayerUseCase {

    /**
     * Dès que son compte est reçu (immédiat s'il est déjà suivi) ; un compte illisible donne un joueur
     * {@code UNVERIFIED}.
     */
    CompletableFuture<SessionPlayer> resolve(SessionCredentials credentials);

    /** Tout de suite, sans attente : {@code UNVERIFIED} tant que son compte n'est pas reçu. */
    SessionPlayer current(SessionCredentials credentials);
}
