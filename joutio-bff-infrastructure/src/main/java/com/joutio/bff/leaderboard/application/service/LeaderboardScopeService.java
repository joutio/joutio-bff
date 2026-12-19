package com.joutio.bff.leaderboard.application.service;

import com.joutio.bff.leaderboard.application.port.in.ResolveLeaderboardScopeUseCase;
import com.joutio.bff.leaderboard.application.port.out.LeaderboardReaderPort;
import com.joutio.bff.leaderboard.domain.model.LeaderboardScope;
import com.joutio.bff.leaderboard.domain.model.ResolveLeaderboardScopeQuery;
import com.joutio.leaderboard.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.annotation.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Résout la portée d'un classement (monde, abonnements, pays) côté BFF, depuis le lecteur (player) : leaderboard reçoit la portée
 * déjà résolue ({@code LeaderboardScope} de son domaine). Composition asynchrone, sans {@code join} bloquant.
 */
@Service
public class LeaderboardScopeService implements ResolveLeaderboardScopeUseCase {

    /** Au plus ce nombre d'abonnements dans un classement « abonnements ». */
    static final int MAX_FOLLOWED = 200;

    private final LeaderboardReaderPort readers;

    public LeaderboardScopeService(LeaderboardReaderPort readers) {
        this.readers = readers;
    }

    @Override
    public CompletableFuture<com.joutio.leaderboard.domain.model.LeaderboardScope> resolve(
            ResolveLeaderboardScopeQuery query) {
        return switch (query.scope()) {
            case WORLD -> CompletableFuture.completedFuture(com.joutio.leaderboard.domain.model.LeaderboardScope.world());
            case FOLLOWING -> following(query.readerId());
            case COUNTRY -> country(query.readerId());
        };
    }

    /** Le lecteur et ses abonnements. */
    private CompletableFuture<com.joutio.leaderboard.domain.model.LeaderboardScope> following(PlayerIdentifier readerId) {
        return readers.followed(readerId, MAX_FOLLOWED).thenApply(followed -> {
            Set<PlayerIdentifier> members = new LinkedHashSet<>();
            members.add(readerId);
            members.addAll(followed);
            return com.joutio.leaderboard.domain.model.LeaderboardScope.membersOf(List.copyOf(members));
        });
    }

    /** Le pays du profil du lecteur ; sans pays, le monde. */
    private CompletableFuture<com.joutio.leaderboard.domain.model.LeaderboardScope> country(PlayerIdentifier readerId) {
        return readers.country(readerId).thenApply(country -> country
                .map(com.joutio.leaderboard.domain.model.LeaderboardScope::countryOf)
                .orElseGet(com.joutio.leaderboard.domain.model.LeaderboardScope::world));
    }
}
