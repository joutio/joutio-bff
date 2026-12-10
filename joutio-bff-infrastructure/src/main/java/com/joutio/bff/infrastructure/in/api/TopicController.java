package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.problem.BffError;
import com.joutio.bff.application.TopicAuthoringService;
import com.joutio.bff.application.TopicListService;
import com.joutio.bff.application.TopicReads;
import com.joutio.bff.application.TopicListService.TopicSort;
import com.joutio.leaderboard.domain.query.LeaderboardRank;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerTopicFollow;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.ReportedQuestion;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicCard;
import com.joutio.bff.infrastructure.in.api.request.LeaderboardMonth;
import com.joutio.bff.infrastructure.in.api.request.LeaderboardPeriod;
import com.joutio.bff.application.LeaderboardScope;
import com.joutio.bff.infrastructure.in.api.request.PageParams;
import com.joutio.bff.infrastructure.in.api.response.TopicFacetsView;
import com.joutio.microservice.security.SecurityHelper;
import com.joutio.theme.domain.model.TopicCategory;


import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/topics} — lectures hors catalogue : catalogue paginé, recommandations, facettes, sujets suivis, « Mes
 * sujets », questions signalées, rang, complétion, classement et questions de l'atelier. Suivi, créations et modifications sont des commandes du catalogue.
 */
@RestController
@RequestMapping("/api/topics")
public class TopicController {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_INTERESTS = 3;
    private static final int MAX_RECOMMENDED_PER_CATEGORY = 10;
    private static final int MAX_RECOMMENDED_EXCLUDED = 200;

    private final TopicListService topicListService;
    private final TopicReads topicReads;
    private final TopicAuthoringService topicAuthoringService;

    public TopicController(
            TopicListService topicListService,
            TopicReads topicReads,
            TopicAuthoringService topicAuthoringService) {
        this.topicListService = topicListService;
        this.topicReads = topicReads;
        this.topicAuthoringService = topicAuthoringService;
    }

    @GetMapping
    public CompletableFuture<ResponseEntity<SearchResponse<TopicCard>>> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) TopicCategory category,
            @RequestParam(defaultValue = "false") boolean followed,
            @RequestParam(defaultValue = "POPULAR") TopicSort sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "24") int size) {
        PageParams.validate(page, size, MAX_PAGE_SIZE);
        return topicListService
                .list(SecurityHelper.getUserId(), q, category, followed, sort, page, size)
                .thenApply(ResponseEntity::ok);
    }

    /**
     * Sujets recommandés : pour chaque centre d'intérêt (1 à 3, dans l'ordre), ses {@code perCategory} sujets publiés
     * les plus suivis, hors {@code exclude} (200 ids au plus).
     */
    @GetMapping("/recommended")
    public CompletableFuture<ResponseEntity<List<TopicCard>>> recommended(
            @RequestParam List<TopicCategory> interests,
            @RequestParam(required = false) List<String> exclude,
            @RequestParam(defaultValue = "3") int perCategory) {
        if (interests.isEmpty()) {
            throw BffError.INVALID_INTERESTS.problem("At least one interest is required");
        }
        if (interests.size() > MAX_INTERESTS) {
            throw BffError.INVALID_INTERESTS.problem("At most " + MAX_INTERESTS + " interests are allowed");
        }
        if (Set.copyOf(interests).size() != interests.size()) {
            throw BffError.INVALID_INTERESTS.problem("Interest codes must be unique");
        }
        if (perCategory < 1 || perCategory > MAX_RECOMMENDED_PER_CATEGORY) {
            throw BffError.INVALID_REQUEST_PARAMETER.problem(
                    "perCategory must be between 1 and " + MAX_RECOMMENDED_PER_CATEGORY);
        }
        List<String> excluded = exclude == null ? List.of() : exclude;
        if (excluded.size() > MAX_RECOMMENDED_EXCLUDED) {
            throw BffError.INVALID_REQUEST_PARAMETER.problem("At most " + MAX_RECOMMENDED_EXCLUDED + " excluded topics");
        }
        return topicListService.recommended(interests, excluded, perCategory).thenApply(ResponseEntity::ok);
    }

    /** Les sujets suivis du joueur connecté, lus à l'ouverture ; chacun se suit par {@code topic-follow}. */
    @GetMapping("/followed")
    public CompletableFuture<ResponseEntity<List<PlayerTopicFollow>>> followed() {
        return topicReads.followed(SecurityHelper.getUserId()).thenApply(ResponseEntity::ok);
    }

    /** Les sujets dont le joueur connecté est membre (« Mes sujets »), lus à l'ouverture ; chacun se suit par {@code topic}. */
    @GetMapping("/mine")
    public CompletableFuture<ResponseEntity<List<Topic>>> mine() {
        return topicReads.memberTopics(SecurityHelper.getUserId()).thenApply(ResponseEntity::ok);
    }

    /** Les questions signalées du sujet, pour son équipe de gestion ; chaque fil se suit par {@code question-report-thread}. */
    @GetMapping("/{topicId}/reported-questions")
    public CompletableFuture<ResponseEntity<List<ReportedQuestion>>> reportedQuestions(@PathVariable String topicId) {
        return topicReads.reportedQuestions(SecurityHelper.getUserId(), topicId).thenApply(ResponseEntity::ok);
    }

    @GetMapping("/facets")
    public CompletableFuture<ResponseEntity<TopicFacetsView>> facets(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean followed) {
        return topicListService
                .facets(SecurityHelper.getUserId(), q, followed)
                .thenApply(ResponseEntity::ok);
    }

    /** Rang du joueur dans le classement depuis toujours ; {@code 204} s'il n'y figure pas. */
    @GetMapping("/{topicId}/rank")
    public CompletableFuture<ResponseEntity<LeaderboardRank>> rank(@PathVariable String topicId) {
        return topicReads.rank(topicId, SecurityHelper.getUserId())
                .thenApply(rank -> rank.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build()));
    }

    /** Questions distinctes du sujet auxquelles le joueur a répondu. */
    @GetMapping("/{topicId}/completion")
    public CompletableFuture<ResponseEntity<Integer>> completion(@PathVariable String topicId) {
        return topicReads.completion(SecurityHelper.getUserId(), topicId).thenApply(ResponseEntity::ok);
    }

    @GetMapping("/{topicId}/leaderboard")
    public CompletableFuture<ResponseEntity<TopicReads.Board>> leaderboard(
            @PathVariable String topicId,
            @RequestParam(defaultValue = "ALL_TIME") LeaderboardPeriod period,
            @RequestParam(required = false) String month,
            @RequestParam(defaultValue = "WORLD") LeaderboardScope scope,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        PageParams.validate(page, size, MAX_PAGE_SIZE);
        return topicReads
                .board(
                        SecurityHelper.getUserId(),
                        topicId,
                        period,
                        LeaderboardMonth.validate(month),
                        scope,
                        page,
                        size)
                .thenApply(ResponseEntity::ok);
    }

    /** Les questions de l'atelier : toutes pour un gestionnaire, les siennes pour un rédacteur (theme). */
    @GetMapping("/{topicId}/questions")
    public CompletableFuture<ResponseEntity<List<EditorQuestion>>> questions(@PathVariable String topicId) {
        return topicAuthoringService.questions(topicId, SecurityHelper.getUserId()).thenApply(ResponseEntity::ok);
    }
}
