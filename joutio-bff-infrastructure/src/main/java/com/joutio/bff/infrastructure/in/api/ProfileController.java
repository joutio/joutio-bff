package com.joutio.bff.infrastructure.in.api;

import com.joutio.game.domain.model.HeadToHead;
import com.joutio.game.domain.model.PlayerHistoryResponse;
import com.joutio.player.domain.model.FollowDirection;
import com.joutio.player.domain.model.FollowPage;
import com.joutio.player.domain.model.PseudonymAvailability;
import com.joutio.progression.domain.model.ActivityView;
import com.joutio.progression.domain.model.BadgeCollectionResponse;
import com.joutio.progression.domain.model.GameXp;
import com.joutio.progression.domain.model.TitlesResponse;
import com.joutio.progression.domain.model.TopicProgress;
import com.joutio.bff.application.problem.BffError;

import com.joutio.bff.application.PlayerReads;
import com.joutio.bff.infrastructure.in.api.request.PageParams;
import com.joutio.game.domain.model.GameHistoryOutcome;
import com.joutio.game.domain.model.GameHistorySort;
import com.joutio.game.domain.model.GamePlayerType;
import com.joutio.microservice.security.SecurityHelper;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/profiles} — lectures d'un joueur hors catalogue (relais de {@link PlayerReads}), listes de personnes,
 * édition du profil, suivi et blocage. La fiche se compose côté client depuis ses ressources.
 */
@RestController
@RequestMapping("/api/profiles")
public class ProfileController {

    private static final int MAX_PAGE_SIZE = 100;

    private final PlayerReads playerReads;

    public ProfileController(PlayerReads playerReads) {
        this.playerReads = playerReads;
    }

    /**
     * Vérification en saisie : {@code valid} (3 à 20 caractères, lettres ASCII, chiffres ou
     * {@code _}, commence par une lettre) et {@code available} (libre sans tenir compte de la casse,
     * ou déjà détenu par le joueur courant).
     */
    @GetMapping("/pseudonym-availability")
    public CompletableFuture<ResponseEntity<PseudonymAvailability>> pseudonymAvailability(
            @RequestParam("value") String value
    ) {
        return playerReads
                .pseudonymAvailability(SecurityHelper.getUserId(), value)
                .thenApply(ResponseEntity::ok);
    }

    /** Édition groupée de l'écran « Éditer le profil » : pseudonyme, bio et pays en une commande, tout ou rien. */
    /**
     * Collection de badges d'un joueur : tout le catalogue (paliers verrouillés compris) avec la
     * progression de chaque compteur.
     */
    @GetMapping("/{userId}/badges")
    public CompletableFuture<ResponseEntity<BadgeCollectionResponse>> badges(@PathVariable String userId) {
        return playerReads.badges(userId).thenApply(ResponseEntity::ok);
    }

    /**
     * Activité journalière d'un joueur (calendrier de série) : 365 jours par défaut, fenêtre
     * explicite possible. La série courante est recalculée à la date de la requête.
     */
    @GetMapping("/{userId}/activity")
    public CompletableFuture<ResponseEntity<ActivityView>> activity(
            @PathVariable String userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusDays(364) : from;
        if (start.isAfter(end) || ChronoUnit.DAYS.between(start, end) > 366) {
            throw BffError.INVALID_ACTIVITY_RANGE.problem();
        }
        return playerReads.activity(userId, start, end).thenApply(ResponseEntity::ok);
    }

    /**
     * Titres thématiques d'un joueur : le **titre porté** et les titres débloqués (un par sujet
     * où il a atteint au moins le premier palier). Le libellé est composé par le client (palier
     * traduit + nom du sujet dans sa langue).
     */
    @GetMapping("/{userId}/titles")
    public CompletableFuture<ResponseEntity<TitlesResponse>> titles(@PathVariable String userId) {
        return playerReads.titles(userId).thenApply(ResponseEntity::ok);
    }

    /**
     * Titre thématique **porté** (affiché sur le profil). {@code null} efface le titre.
     * Propriétaire uniquement (invariant de l'agrégat) et titre **réellement débloqué**
     * (vérifié ici, avant l'envoi de la commande).
     */
    /** Joueurs suivis, en ids, les plus récemment suivis d'abord : le client compose chaque ligne. */
    @GetMapping("/{userId}/following")
    public CompletableFuture<ResponseEntity<FollowPage>> following(
            @PathVariable String userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageParams.validate(page, size, MAX_PAGE_SIZE);
        return playerReads.follows(userId, FollowDirection.FOLLOWING, page, size).thenApply(ResponseEntity::ok);
    }

    /** Abonnés, en ids, les plus récents d'abord. */
    @GetMapping("/{userId}/followers")
    public CompletableFuture<ResponseEntity<FollowPage>> followers(
            @PathVariable String userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageParams.validate(page, size, MAX_PAGE_SIZE);
        return playerReads.follows(userId, FollowDirection.FOLLOWERS, page, size).thenApply(ResponseEntity::ok);
    }

    /**
     * Historique des parties d'un joueur : filtres optionnels (sujet, adversaire, type
     * d'adversaire, issue) et tri, tous appliqués **côté service game** — la pagination reste
     * exacte quelle que soit la combinaison.
     */
    @GetMapping("/{userId}/games")
    public CompletableFuture<ResponseEntity<PlayerHistoryResponse>> games(
            @PathVariable String userId,
            @RequestParam(required = false) String topicId,
            @RequestParam(required = false) String opponentId,
            @RequestParam(required = false) GamePlayerType opponentType,
            @RequestParam(required = false) GameHistoryOutcome outcome,
            @RequestParam(defaultValue = "RECENT") GameHistorySort sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageParams.validate(page, size, MAX_PAGE_SIZE);
        return playerReads
                .games(userId, topicId, opponentId, opponentType, outcome, sort, page, size)
                .thenApply(ResponseEntity::ok);
    }

    /** XP gagnée par le joueur sur ces parties (lignes de l'historique). */
    @GetMapping("/{userId}/games/xp")
    public CompletableFuture<ResponseEntity<List<GameXp>>> gamesXp(
            @PathVariable String userId,
            @RequestParam List<String> ids) {
        if (ids.size() > MAX_PAGE_SIZE) {
            throw BffError.INVALID_REQUEST_PARAMETER.problem("ids must hold at most " + MAX_PAGE_SIZE + " games")
                    .with("parameter", "ids");
        }
        return playerReads.gamesXp(userId, ids).thenApply(ResponseEntity::ok);
    }

    @GetMapping("/{userId}/topics")
    public CompletableFuture<ResponseEntity<List<TopicProgress>>> topics(@PathVariable String userId) {
        return playerReads.topics(userId).thenApply(ResponseEntity::ok);
    }

    @GetMapping("/{userId}/head-to-head")
    public CompletableFuture<ResponseEntity<HeadToHead>> headToHead(
            @PathVariable String userId,
            @RequestParam("against") String against) {
        return playerReads.headToHead(userId, against).thenApply(ResponseEntity::ok);
    }
}
