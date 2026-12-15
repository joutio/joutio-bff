package com.joutio.bff.infrastructure.in.api;

import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import com.joutio.bff.application.query.QueryValue;
import com.joutio.bff.infrastructure.config.AdminRole;
import com.joutio.bff.application.command.Caller;
import com.joutio.bff.application.query.Queries;
import com.joutio.bff.application.query.Reads;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestParam;
import com.joutio.microservice.security.SecurityHelper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/queries} — les lectures du catalogue. {@code /{query}/{key}} : valeur courante d'une ressource, par le
 * même chemin que son abonnement STOMP (même requête, même règle d'accès). {@code /{query}?…} : une lecture ponctuelle.
 * Aucun cache du BFF.
 */
@RestController
@RequestMapping("/api/queries")
@PrimaryAdapter
public class QueryController {

    private final Queries queries;

    private final Reads reads;

    public QueryController(Queries queries, Reads reads) {
        this.queries = queries;
        this.reads = reads;
    }

    @GetMapping("/{query}")
    public CompletableFuture<ResponseEntity<Object>> read(@PathVariable String query,
                                                          @RequestParam MultiValueMap<String, String> params) {
        Caller caller = new Caller(SecurityHelper.getUserId(),
                AdminRole.isAdmin(SecurityContextHolder.getContext().getAuthentication()));
        return reads.read(query, caller, params).thenApply(response -> {
            if (response == null) {
                return ResponseEntity.noContent().build();
            }
            return ResponseEntity.ok(response);
        });
    }

    @GetMapping("/{query}/{key}")
    public CompletableFuture<QueryValue<?>> read(@PathVariable String query, @PathVariable String key) {
        return queries.read(query, key, SecurityHelper.getUserId());
    }
}
