package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.query.QueryValue;
import com.joutio.bff.application.query.Queries;
import com.joutio.microservice.security.SecurityHelper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/queries} — valeur courante d'une ressource du catalogue, par le même chemin que son abonnement STOMP
 * {@code /topic/queries/{query}/{key}} (même requête, même règle d'accès, aucun cache du BFF).
 */
@RestController
@RequestMapping("/api/queries")
public class QueryController {

    private final Queries queries;

    public QueryController(Queries queries) {
        this.queries = queries;
    }

    @GetMapping("/{query}/{key}")
    public CompletableFuture<QueryValue<?>> read(@PathVariable String query, @PathVariable String key) {
        return queries.read(query, key, SecurityHelper.getUserId());
    }
}
