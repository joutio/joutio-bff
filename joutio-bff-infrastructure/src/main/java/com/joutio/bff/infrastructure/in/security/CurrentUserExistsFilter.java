package com.joutio.bff.infrastructure.in.security;

import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.joutio.bff.application.service.account.Accounts;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.AccountStatusRules;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.microservice.MicroserviceProperties;
import jakarta.servlet.AsyncContext;
import jakarta.servlet.AsyncEvent;
import jakarta.servlet.AsyncListener;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.filter.OncePerRequestFilter;

import java.time.Instant;
import java.io.IOException;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Rejette les JWT encore valides dont le compte n'existe plus ou est suspendu, <b>sans bloquer de thread</b>.
 *
 * <p>Le compte vient de {@link Accounts} : un abonnement par joueur actif à {@code GetUserQuery}, tenu à jour par les
 * événements de suspension, réintégration et suppression émis par identity.</p>
 * <ul>
 *   <li>compte déjà suivi : contrôle immédiat, sans appel ;</li>
 *   <li>première requête du joueur sur ce pod : la requête est suspendue (servlet async) jusqu'à la valeur initiale,
 *   puis contrôlée et relancée ; aucun thread n'attend ;</li>
 *   <li>compte inconnu ou supprimé ⇒ {@code 401 urn:joutio:authentification:unknownUser} ;</li>
 *   <li>compte suspendu ⇒ {@code 403 urn:joutio:authorization:accountSuspended}, avec {@code suspendedUntil} et
 *   {@code suspensionReason} ;</li>
 *   <li>identity injoignable ou trop lent ({@value #LOOKUP_TIMEOUT_MS} ms) ⇒ fail-open (la disponibilité prime).</li>
 * </ul>
 *
 * <p>La réponse porte les en-têtes CORS de la configuration du service : le filtre court-circuite
 * <b>avant</b> le {@code CorsFilter} servlet, sans eux le navigateur masque la réponse.</p>
 */
@Component
@PrimaryAdapter
public class CurrentUserExistsFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(CurrentUserExistsFilter.class);

    static final long LOOKUP_TIMEOUT_MS = 3_000;
    private static final String USER_ID_CLAIM = "user_id";

    private final Accounts accounts;
    private final ObjectMapper objectMapper;
    private final CorsConfiguration corsConfiguration;
    private final Clock clock;

    @Autowired
    public CurrentUserExistsFilter(Accounts accounts, ObjectMapper objectMapper, MicroserviceProperties properties) {
        this(accounts, objectMapper, properties, Clock.systemUTC());
    }

    CurrentUserExistsFilter(Accounts accounts, ObjectMapper objectMapper, MicroserviceProperties properties,
                            Clock clock) {
        this.accounts = accounts;
        this.objectMapper = objectMapper;
        this.corsConfiguration = corsConfiguration(properties);
        this.clock = clock;
    }

    /** Mêmes origines/credentials que {@code CorsAutoConfiguration} du SDK (source des headers). */
    private static CorsConfiguration corsConfiguration(MicroserviceProperties properties) {
        MicroserviceProperties.Cors cors = properties.cors();
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowCredentials(cors.allowCredentials());
        if (cors.allowCredentials() && cors.allowedOrigins().contains("*")) {
            configuration.addAllowedOriginPattern("*");
        } else {
            cors.allowedOrigins().forEach(configuration::addAllowedOrigin);
        }
        return configuration;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/")
                || "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication) || !authentication.isAuthenticated()) {
            filterChain.doFilter(request, response);
            return;
        }
        String userId = jwtAuthentication.getToken().getClaimAsString(USER_ID_CLAIM);
        if (userId == null || userId.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }

        CompletableFuture<UserAccount> account = accounts.current(userId);
        if (account.isDone()) {
            Verdict verdict = verdict(userId, account);
            if (verdict == Verdict.PASS) {
                filterChain.doFilter(request, response);
            } else {
                SecurityContextHolder.clearContext();
                reject(verdict, account.isCompletedExceptionally() ? null : account.getNow(null), request, response);
            }
            return;
        }
        awaitThenDispatch(userId, account, request, response);
    }

    /** Suspend la requête jusqu'à la valeur initiale du compte, puis la relance ou la refuse. */
    private void awaitThenDispatch(String userId, CompletableFuture<UserAccount> account,
                                   HttpServletRequest request, HttpServletResponse response) {
        AsyncContext async = request.startAsync(request, response);
        async.setTimeout(LOOKUP_TIMEOUT_MS);
        AtomicBoolean settled = new AtomicBoolean();
        async.addListener(new AsyncListener() {
            @Override
            public void onTimeout(AsyncEvent event) {
                if (settled.compareAndSet(false, true)) {
                    logger.warn("Account of {} not received within {} ms (fail-open)", userId, LOOKUP_TIMEOUT_MS);
                    async.dispatch();
                }
            }

            @Override
            public void onComplete(AsyncEvent event) {
            }

            @Override
            public void onError(AsyncEvent event) {
            }

            @Override
            public void onStartAsync(AsyncEvent event) {
            }
        });
        account.whenComplete((value, failure) -> {
            if (!settled.compareAndSet(false, true)) {
                return;
            }
            Verdict verdict = verdict(userId, account);
            if (verdict == Verdict.PASS) {
                async.dispatch();
                return;
            }
            try {
                reject(verdict, value, request, (HttpServletResponse) async.getResponse());
            } catch (IOException unwritable) {
                logger.warn("Could not reject the session of {}: {}", userId, unwritable.toString());
            } finally {
                async.complete();
            }
        });
    }

    private enum Verdict { PASS, UNKNOWN, SUSPENDED }

    private Verdict verdict(String userId, CompletableFuture<UserAccount> account) {
        UserAccount value;
        try {
            value = account.getNow(null);
        } catch (CompletionException | CancellationException failure) {
            logger.warn("Account lookup failed for {} (fail-open): {}", userId, failure.toString());
            return Verdict.PASS;
        }
        if (value == null) {
            logger.warn("Stale session rejected: user {} no longer exists in identity", userId);
            return Verdict.UNKNOWN;
        }
        if (value.status() == AccountStatus.DELETED) {
            logger.warn("Deleted session rejected: user {}", userId);
            return Verdict.UNKNOWN;
        }
        UserAccount.Suspension suspension = value.suspension();
        Instant suspendedUntil = null;
        if (suspension != null) {
            suspendedUntil = suspension.suspendedUntil();
        }
        if (AccountStatusRules.isSuspended(value.status(), suspendedUntil, clock.instant())) {
            logger.warn("Suspended session rejected: user {}", userId);
            return Verdict.SUSPENDED;
        }
        return Verdict.PASS;
    }

    private void reject(Verdict verdict, UserAccount account, HttpServletRequest request,
                        HttpServletResponse response) throws IOException {
        if (verdict == Verdict.SUSPENDED) {
            writeForbidden(request, response, account);
        } else {
            writeUnauthorized(request, response);
        }
    }


    private void writeUnauthorized(HttpServletRequest request, HttpServletResponse response) throws IOException {
        applyCorsHeaders(request, response);
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\", error_description=\"unknown user\"");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "urn:joutio:authentification:unknownUser");
        body.put("title", "Session invalide");
        body.put("status", HttpServletResponse.SC_UNAUTHORIZED);
        body.put("detail", "L'utilisateur associé à ce jeton n'existe plus. Veuillez vous reconnecter.");
        body.put("instance", request.getRequestURI());
        objectMapper.writeValue(response.getWriter(), body);
    }

    private void writeForbidden(HttpServletRequest request, HttpServletResponse response, UserAccount account)
            throws IOException {
        applyCorsHeaders(request, response);
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "urn:joutio:authorization:accountSuspended");
        body.put("title", "Compte suspendu");
        body.put("status", HttpServletResponse.SC_FORBIDDEN);
        body.put("detail", "Ce compte est suspendu. Consulte l'email reçu pour connaître le motif et l'échéance.");
        body.put("instance", request.getRequestURI());
        UserAccount.Suspension suspension = account.suspension();
        if (suspension != null && suspension.suspendedUntil() != null) {
            body.put("suspendedUntil", suspension.suspendedUntil().toString());
        }
        if (suspension != null) {
            body.put("suspensionReason", suspension.reason().name());
        }
        objectMapper.writeValue(response.getWriter(), body);
    }

    /** Sans ces en-têtes, le navigateur masque la 401/403 (CORS) et le web ne purge pas sa session. */
    private void applyCorsHeaders(HttpServletRequest request, HttpServletResponse response) {
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin == null) {
            return;
        }
        String resolved = corsConfiguration.checkOrigin(origin);
        if (resolved == null) {
            return;
        }
        response.setHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, resolved);
        response.addHeader(HttpHeaders.VARY, HttpHeaders.ORIGIN);
        if (Boolean.TRUE.equals(corsConfiguration.getAllowCredentials())) {
            response.setHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true");
        }
    }
}
