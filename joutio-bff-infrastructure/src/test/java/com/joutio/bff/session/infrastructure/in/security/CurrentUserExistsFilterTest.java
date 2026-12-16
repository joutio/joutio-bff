package com.joutio.bff.session.infrastructure.in.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.joutio.bff.session.application.service.SessionPlayerService;
import com.joutio.bff.session.application.port.out.ActiveAccountPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.model.UserSuspensionReason;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.microservice.MicroserviceProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockAsyncContext;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CurrentUserExistsFilterTest {

    @Mock
    private ActiveAccountPort accounts;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private CurrentUserExistsFilter filter() {
        return new CurrentUserExistsFilter(new SessionPlayerService(accounts, Clock.systemUTC()), objectMapper, corsProperties());
    }

    private static MicroserviceProperties corsProperties() {
        return new MicroserviceProperties(
                new MicroserviceProperties.Cors(
                        true, List.of("*"),
                        List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"),
                        List.of("*"), List.of(), true, 3600L),
                null, null, null, null, null);
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void passesThroughWhenUnauthenticated() throws Exception {
        MockHttpServletRequest request = request("/api/me");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter().doFilter(request, response, chain);

        assertNotNull(chain.getRequest());
        assertEquals(200, response.getStatus());
    }

    @Test
    void passesThroughForActiveUser() throws Exception {
        authenticate("user-1");
        when(accounts.current(new UserIdentifier("user-1"))).thenReturn(CompletableFuture.completedFuture(active("user-1")));
        MockHttpServletRequest request = request("/api/me");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter().doFilter(request, response, chain);

        assertNotNull(chain.getRequest());
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void rejectsWith401WhenUserNoLongerExists() throws Exception {
        authenticate("ghost");
        when(accounts.current(new UserIdentifier("ghost"))).thenReturn(
                CompletableFuture.completedFuture(null));
        MockHttpServletRequest request = request("/api/matchmaking/tickets");
        request.addHeader(HttpHeaders.ORIGIN, "https://app.joutio.com");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter().doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertTrue(response.getContentType().startsWith("application/problem+json"));
        assertEquals("""
                {"type":"urn:joutio:authentification:unknownUser","title":"Session invalide","status":401,\
                "detail":"L'utilisateur associé à ce jeton n'existe plus. Veuillez vous reconnecter.",\
                "instance":"/api/matchmaking/tickets"}""", response.getContentAsString());
        assertEquals("https://app.joutio.com",
                response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        assertEquals("true", response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
        assertNull(chain.getRequest());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void rejectsWith401WhenUserIsDeleted() throws Exception {
        authenticate("deleted");
        when(accounts.current(new UserIdentifier("deleted"))).thenReturn(CompletableFuture.completedFuture(
                account("deleted", AccountStatus.DELETED, null)));
        MockHttpServletRequest request = request("/api/me");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter().doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("urn:joutio:authentification:unknownUser"));
        assertNull(chain.getRequest());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void rejectsWith403WhenUserIsSuspended() throws Exception {
        authenticate("suspended");
        Instant until = Instant.parse("2030-02-01T00:00:00Z");
        when(accounts.current(new UserIdentifier("suspended"))).thenReturn(CompletableFuture.completedFuture(
                account("suspended", AccountStatus.SUSPENDED, until)));
        MockHttpServletRequest request = request("/api/me");
        request.addHeader(HttpHeaders.ORIGIN, "https://app.joutio.com");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter().doFilter(request, response, chain);

        assertEquals(403, response.getStatus());
        assertEquals("""
                {"type":"urn:joutio:authorization:accountSuspended","title":"Compte suspendu","status":403,\
                "detail":"Ce compte est suspendu. Consulte l'email reçu pour connaître le motif et l'échéance.",\
                "instance":"/api/me","suspendedUntil":"2030-02-01T00:00:00Z","suspensionReason":"SPAM"}""",
                response.getContentAsString());
        assertNull(chain.getRequest());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void passesThroughWhenSuspensionExpired() throws Exception {
        authenticate("user-1");
        when(accounts.current(new UserIdentifier("user-1"))).thenReturn(CompletableFuture.completedFuture(
                account("user-1", AccountStatus.SUSPENDED, Instant.parse("2020-01-01T00:00:00Z"))));
        MockHttpServletRequest request = request("/api/me");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter().doFilter(request, response, chain);

        assertNotNull(chain.getRequest());
        assertEquals(200, response.getStatus());
    }

    @Test
    void rejectsWithoutCorsHeadersWhenNotACorsRequest() throws Exception {
        authenticate("ghost");
        when(accounts.current(new UserIdentifier("ghost"))).thenReturn(
                CompletableFuture.completedFuture(null));
        MockHttpServletRequest request = request("/api/me");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter().doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        assertNull(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void failsOpenWhenIdentityLookupFails() throws Exception {
        authenticate("user-1");
        when(accounts.current(new UserIdentifier("user-1")))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("identity down")));
        MockHttpServletRequest request = request("/api/me");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter().doFilter(request, response, chain);

        assertNotNull(chain.getRequest());
        assertEquals(200, response.getStatus());
    }

    @Test
    void skipsNonApiPaths() throws Exception {
        authenticate("ghost");
        MockHttpServletRequest request = request("/actuator/health");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter().doFilter(request, response, chain);

        assertNotNull(chain.getRequest());
        assertEquals(200, response.getStatus());
    }

    @Test
    void firstRequestWaitsForTheAccountWithoutBlockingThenGoesOn() throws Exception {
        authenticate("user-1");
        CompletableFuture<UserAccount> account = new CompletableFuture<>();
        when(accounts.current(new UserIdentifier("user-1"))).thenReturn(account);
        MockHttpServletRequest request = request("/api/me");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter().doFilter(request, response, chain);
        assertTrue(request.isAsyncStarted());
        assertNull(chain.getRequest());

        account.complete(active("user-1"));
        assertEquals("/api/me", ((MockAsyncContext) request.getAsyncContext()).getDispatchedPath());
    }

    @Test
    void firstRequestOfASuspendedAccountIsRejectedOnceTheAccountArrives() throws Exception {
        authenticate("suspended");
        CompletableFuture<UserAccount> account = new CompletableFuture<>();
        when(accounts.current(new UserIdentifier("suspended"))).thenReturn(account);
        MockHttpServletRequest request = request("/api/me");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter().doFilter(request, response, new MockFilterChain());
        account.complete(account("suspended", AccountStatus.SUSPENDED, null));

        assertEquals(403, response.getStatus());
        assertEquals("""
                {"type":"urn:joutio:authorization:accountSuspended","title":"Compte suspendu","status":403,\
                "detail":"Ce compte est suspendu. Consulte l'email reçu pour connaître le motif et l'échéance.",\
                "instance":"/api/me","suspensionReason":"SPAM"}""", response.getContentAsString());
        assertNull(((MockAsyncContext) request.getAsyncContext()).getDispatchedPath());
    }

    private static UserAccount active(String userId) {
        return account(userId, AccountStatus.ACTIVE, null);
    }

    private static UserAccount account(String userId, AccountStatus status, Instant until) {
        UserAccount.Suspension suspension = null;
        if (status == AccountStatus.SUSPENDED) {
            suspension = new UserAccount.Suspension(
                    new UserSuspensionIdentifier("s1"),
                    UserSuspensionReason.SPAM,
                    Instant.parse("2026-01-01T00:00:00Z"),
                    until);
        }
        return new UserAccount(
                new UserIdentifier(userId),
                new EmailAddress(userId + "@joutio.test"),
                java.util.Set.of(),
                Instant.parse("2026-01-01T00:00:00Z"),
                status,
                suspension,
                null,
                null,
                null,
                null,
                1);
    }

    private static MockHttpServletRequest request(String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", uri);
        request.setAsyncSupported(true);
        return request;
    }

    private static void authenticate(String userId) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("user_id", userId)
                .build();
        JwtAuthenticationToken authentication = new JwtAuthenticationToken(jwt);
        authentication.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
