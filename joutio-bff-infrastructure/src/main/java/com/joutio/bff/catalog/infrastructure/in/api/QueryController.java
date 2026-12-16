package com.joutio.bff.catalog.infrastructure.in.api;

import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.catalog.domain.model.QueryValue;
import com.joutio.bff.catalog.application.port.in.ReadQueryUseCase;
import com.joutio.bff.catalog.application.port.in.RunReadUseCase;
import com.joutio.bff.session.domain.model.SessionPlayer;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/queries} — les lectures du catalogue, au nom du joueur connecté ({@link SessionPlayer}, résolu par le
 * contexte session). {@code /{query}/{key}} : valeur courante d'une ressource, par le même chemin que son abonnement
 * STOMP (même requête, même règle d'accès). {@code /{query}?…} : une lecture ponctuelle, ses paramètres liés et
 * validés ici ({@link ReadParamsBinder}). Aucun cache du BFF.
 */
@RestController
@RequestMapping("/api/queries")
@PrimaryAdapter
public class QueryController {

    private final ReadQueryUseCase queries;

    private final RunReadUseCase reads;

    private final ReadParamsBinder binder;

    public QueryController(ReadQueryUseCase queries, RunReadUseCase reads, ReadParamsBinder binder) {
        this.queries = queries;
        this.reads = reads;
        this.binder = binder;
    }

    @GetMapping("/{query}")
    public CompletableFuture<ResponseEntity<Object>> read(@PathVariable String query,
                                                          @RequestParam MultiValueMap<String, String> params,
                                                          SessionPlayer player) {
        QueryDeclaration<?> read = reads.read(query, player);
        return run(read, player, params).thenApply(response -> {
            if (response == null) {
                return ResponseEntity.noContent().build();
            }
            return ResponseEntity.ok(response);
        });
    }

    @GetMapping("/{query}/{key}")
    public CompletableFuture<QueryValue<?>> read(@PathVariable String query,
                                                 @PathVariable String key,
                                                 SessionPlayer player) {
        return queries.read(query, key, player);
    }

    private <P> CompletableFuture<Object> run(QueryDeclaration<P> read,
                                              SessionPlayer player,
                                              MultiValueMap<String, String> params) {
        P bound = binder.bind(read, params);
        return reads.run(read, player, bound);
    }
}
