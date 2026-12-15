package com.joutio.bff.infrastructure.out.identity;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import com.joutio.bff.domain.port.out.IdentityAuthPort;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Appels serveur-à-serveur vers la surface d'authentification identity, uniquement pour les codes OTP de suppression
 * de compte. Le navigateur ne voit jamais ces appels. Client HTTP asynchrone : aucun thread n'attend la réponse.
 */
@Component
@SecondaryAdapter
public class IdentityAuthAdapter implements IdentityAuthPort {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    private final String baseUrl;
    private final ObjectMapper objectMapper;

    public IdentityAuthAdapter(@Value("${joutio.identity.url:http://joutio-identity}") String baseUrl,
                              ObjectMapper objectMapper) {
        this.baseUrl = baseUrl;
        this.objectMapper = objectMapper;
    }

    @Override
    public CompletableFuture<Void> requestAccountDeletionCode(String email) {
        return post("/api/auth/web/request-account-deletion-code", Map.of("email", email)).thenAccept(status -> {
            if (status >= 400) {
                throw new IllegalStateException("identity refused the deletion code request: " + status);
            }
        });
    }

    @Override
    public CompletableFuture<Void> verifyAccountDeletionCode(String email, String code) {
        return post("/api/auth/web/verify-account-deletion-code", Map.of("email", email, "code", code))
                .thenAccept(status -> {
                    if (status >= 400 && status < 500) {
                        throw new AccountDeletionCodeRejected();
                    }
                    if (status >= 500) {
                        throw new IllegalStateException("identity failed to verify the deletion code: " + status);
                    }
                });
    }

    private CompletableFuture<Integer> post(String path, Map<String, String> body) {
        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(TIMEOUT)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
        } catch (JsonProcessingException unwritable) {
            return CompletableFuture.failedFuture(unwritable);
        }
        return client.sendAsync(request, HttpResponse.BodyHandlers.discarding()).thenApply(HttpResponse::statusCode);
    }

    /** Code absent, expiré, déjà utilisé ou trop de tentatives. */
    public static class AccountDeletionCodeRejected extends RuntimeException {
        public AccountDeletionCodeRejected() {
            super("Invalid account deletion code");
        }
    }
}
