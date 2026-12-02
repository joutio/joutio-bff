package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.problem.BffError;
import com.joutio.bff.application.SuggestionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/suggestions} — palette ⌘K : ids des sujets et des joueurs trouvés, composés par le client.
 */
@RestController
@RequestMapping("/api/suggestions")
public class SuggestionController {

    private static final int MIN_LIMIT = 1;
    private static final int MAX_LIMIT = 20;

    private final SuggestionService suggestionService;

    public SuggestionController(SuggestionService suggestionService) {
        this.suggestionService = suggestionService;
    }

    @GetMapping
    public CompletableFuture<ResponseEntity<SuggestionService.Suggestions>> suggest(
            @RequestParam("q") String query,
            @RequestParam(defaultValue = "8") int limit) {
        if (limit < MIN_LIMIT || limit > MAX_LIMIT) {
            throw BffError.INVALID_REQUEST_PARAMETER.problem("limit must be between " + MIN_LIMIT + " and " + MAX_LIMIT)
                    .with("parameter", "limit");
        }
        return suggestionService.suggest(query, limit).thenApply(ResponseEntity::ok);
    }
}
