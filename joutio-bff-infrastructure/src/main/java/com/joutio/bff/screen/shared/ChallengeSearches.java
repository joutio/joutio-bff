package com.joutio.bff.screen.shared;

import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeStatus;
import com.joutio.matchmaking.domain.model.DuelPlan;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.PageRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;

import java.util.Arrays;
import java.util.List;

/**
 * Les recherches de défis des écrans, chez matchmaking : défis en attente, puis défis acceptés dont le salon se prépare,
 * s'est ouvert ou n'a pas pu s'ouvrir, les plus récents d'abord.
 */
public final class ChallengeSearches {

    private static final SortRequest NEWEST_FIRST = SearchRules.descending("createdAt");
    private static final FilterRequest PENDING = SearchRules.equalTo("status", ChallengeStatus.PENDING.name());
    private static final FilterRequest ACCEPTED = SearchRules.in("status", List.of(
            ChallengeStatus.ACCEPTED.name(),
            ChallengeStatus.ROOM_OPENED.name(),
            ChallengeStatus.FAILED.name()));

    /**
     * Défis acceptés lus de chaque côté : ils ne restent que le temps de leur rétention (2 min), la page n'est jamais
     * pleine en pratique.
     */
    private static final int MAX_ACCEPTED = 20;

    /** Le plus haut plafond de défis envoyés en attente, tous plans confondus : la liste des envoyés tient en une page. */
    private static final int MAX_SENT = Arrays.stream(DuelPlan.values())
            .mapToInt(DuelPlan::pendingChallenges)
            .max()
            .orElseThrow();

    private ChallengeSearches() {
    }

    /** Une page des défis reçus qui attendent la réponse du joueur. */
    public static SearchRequest received(UserIdentifier playerId, PageRequest page) {
        return SearchRules.of(List.of(receivedBy(playerId), PENDING), NEWEST_FIRST, page);
    }

    /** Les défis envoyés par le joueur qui attendent la réponse de l'adversaire. */
    public static SearchRequest sent(UserIdentifier playerId) {
        return SearchRules.of(List.of(SearchRules.equalTo("challengerId", playerId.value()), PENDING), NEWEST_FIRST,
                0, MAX_SENT);
    }

    /** Les défis reçus que le joueur a acceptés, jusqu'à leur purge. */
    public static SearchRequest acceptedReceived(UserIdentifier playerId) {
        return SearchRules.of(List.of(receivedBy(playerId), ACCEPTED), NEWEST_FIRST, 0, MAX_ACCEPTED);
    }

    /** Les défis envoyés que l'adversaire a acceptés, jusqu'à leur purge. */
    public static SearchRequest acceptedSent(UserIdentifier playerId) {
        return SearchRules.of(List.of(SearchRules.equalTo("challengerId", playerId.value()), ACCEPTED), NEWEST_FIRST,
                0, MAX_ACCEPTED);
    }

    /** La revanche reçue la plus récente : un défi reçu, lancé depuis le résultat d'une partie. */
    public static SearchRequest latestRematch(UserIdentifier playerId) {
        return SearchRules.of(List.of(receivedBy(playerId), PENDING, SearchRules.notBlank("sourceGameId")),
                NEWEST_FIRST, 0, 1);
    }

    private static FilterRequest receivedBy(UserIdentifier playerId) {
        return SearchRules.equalTo("opponentId", playerId.value());
    }
}
