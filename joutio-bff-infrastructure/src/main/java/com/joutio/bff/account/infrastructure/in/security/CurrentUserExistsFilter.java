package com.joutio.bff.account.infrastructure.in.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.joutio.bff.account.application.port.in.ResolveSessionPlayerUseCase;
import com.joutio.bff.account.domain.model.ResolveSessionPlayerQuery;
import com.joutio.bff.account.domain.model.SessionCredentials;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.account.domain.model.SessionStanding;
import com.joutio.bff.account.infrastructure.in.security.response.AccountSuspendedProblem;
import com.joutio.bff.account.infrastructure.in.security.response.UnknownUserProblem;
import com.joutio.microservice.MicroserviceProperties;
import jakarta.servlet.AsyncContext;
import jakarta.servlet.AsyncEvent;
import jakarta.servlet.AsyncListener;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Rejette les JWT encore valides dont le compte n'existe plus ou est suspendu, <b>sans bloquer de thread</b>.
 *
 * <p>Le joueur vient de {@link ResolveSessionPlayerUseCase} : son jeton ({@link SessionTokens}) et son compte, suivi par
 * un abonnement par joueur actif à {@code GetUserQuery}, tenu à jour par les événements de suspension, réintégration et
 * suppression émis par identity.</p>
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

    private final ResolveSessionPlayerUseCase sessionPlayers;
    private final ObjectMapper objectMapper;
    private final CorsConfiguration corsConfiguration;
    private final Clock clock;

    public CurrentUserExistsFilter(ResolveSessionPlayerUseCase sessionPlayers,
                                   ObjectMapper objectMapper,
                                   MicroserviceProperties properties,
                                   Clock clock) {
        this.sessionPlayers = sessionPlayers;
        this.clock = clock;
        this.objectMapper = objectMapper;
        this.corsConfiguration = corsConfiguration(properties);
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
        Optional<SessionCredentials> credentials = SessionTokens.find();
        if (credentials.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }
        CompletableFuture<SessionPlayer> player = sessionPlayers.resolve(new ResolveSessionPlayerQuery(credentials.get(), clock.instant()));
        if (player.isDone()) {
            SessionPlayer resolved = player.join();
            if (resolved.allowed()) {
                filterChain.doFilter(request, response);
            } else {
                SecurityContextHolder.clearContext();
                reject(resolved, request, response);
            }
            return;
        }
        awaitThenDispatch(credentials.get(), player, request, response);
    }

    /** Suspend la requête jusqu'à la valeur initiale du compte, puis la relance ou la refuse. */
    private void awaitThenDispatch(SessionCredentials credentials,
                                   CompletableFuture<SessionPlayer> player,
                                   HttpServletRequest request,
                                   HttpServletResponse response) {
        String userId = credentials.userId().value();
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
        player.thenAccept(resolved -> {
            if (!settled.compareAndSet(false, true)) {
                return;
            }
            if (resolved.allowed()) {
                async.dispatch();
                return;
            }
            try {
                reject(resolved, request, (HttpServletResponse) async.getResponse());
            } catch (IOException unwritable) {
                logger.warn("Could not reject the session of {}: {}", userId, unwritable.toString());
            } finally {
                async.complete();
            }
        });
    }

    private void reject(SessionPlayer player, HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        if (player.standing() == SessionStanding.SUSPENDED) {
            logger.warn("Suspended session rejected: user {}", player.userId().value());
            writeForbidden(request, response, player);
        } else {
            logger.warn("Stale session rejected: user {} no longer exists in identity", player.userId().value());
            writeUnauthorized(request, response);
        }
    }

    private void writeUnauthorized(HttpServletRequest request, HttpServletResponse response) throws IOException {
        applyCorsHeaders(request, response);
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\", error_description=\"unknown user\"");

        objectMapper.writeValue(response.getWriter(), UnknownUserProblem.at(request.getRequestURI()));
    }

    private void writeForbidden(HttpServletRequest request, HttpServletResponse response, SessionPlayer player)
            throws IOException {
        applyCorsHeaders(request, response);
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);

        AccountSuspendedProblem body = AccountSuspendedProblem.of(request.getRequestURI(), player.suspension());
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
