package com.joutio.bff.session.infrastructure.in.security;

import com.joutio.bff.account.domain.model.SessionCredentials;
import com.joutio.bff.shared.infrastructure.config.AdminRole;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.security.SecurityHelper;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/**
 * Le jeton de la requête HTTP en cours : le joueur ({@code user_id}) et son rôle {@code ROLE_ADMIN}. Seul endroit du
 * BFF qui lit le jeton ({@link SecurityHelper}) ; les autres adaptateurs reçoivent le {@code SessionPlayer}.
 */
@PrimaryAdapter
public final class SessionTokens {

    private SessionTokens() {
    }

    /** Le joueur authentifié de la requête, vide pour une requête anonyme. */
    public static Optional<SessionCredentials> find() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }
        boolean admin = AdminRole.isAdmin(authentication);
        return SecurityHelper.findUserId()
                .filter(userId -> !userId.isBlank())
                .map(userId -> new SessionCredentials(new UserIdentifier(userId), admin));
    }

    /** Le joueur authentifié de la requête ; une requête sans joueur échoue en {@code 401} (SDK). */
    public static SessionCredentials require() {
        String userId = SecurityHelper.getUserId();
        boolean admin = AdminRole.isAdmin(SecurityContextHolder.getContext().getAuthentication());
        return new SessionCredentials(new UserIdentifier(userId), admin);
    }
}
