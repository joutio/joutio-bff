package com.joutio.bff.leaderboard.application.service;

import com.joutio.bff.leaderboard.domain.model.LeaderboardScope;
import com.joutio.bff.leaderboard.domain.port.in.ResolveLeaderboardScopeUseCase;
import com.joutio.bff.player.domain.port.out.PlayerProfilePort;
import com.joutio.leaderboard.domain.identifier.PlayerIdentifier;
import com.joutio.leaderboard.domain.model.CountryCode;
import com.joutio.player.domain.query.PlayerFollow;
import org.jmolecules.ddd.annotation.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Résout la portée d'un classement (monde, abonnements, pays) côté BFF, depuis player : leaderboard reçoit la portée
 * déjà résolue ({@code LeaderboardScope} de son domaine). Composition asynchrone, sans {@code join} bloquant.
 */
@Service
public class LeaderboardScopeService implements ResolveLeaderboardScopeUseCase {

    /** Au plus ce nombre d'abonnements dans un classement « abonnements ». */
    static final int MAX_FOLLOWED = 200;

    private final PlayerProfilePort players;

    public LeaderboardScopeService(PlayerProfilePort players) {
        this.players = players;
    }

    @Override
    public CompletableFuture<com.joutio.leaderboard.domain.model.LeaderboardScope> resolve(LeaderboardScope scope,
                                                                                         PlayerIdentifier readerId) {
        return switch (scope) {
            case WORLD -> CompletableFuture.completedFuture(com.joutio.leaderboard.domain.model.LeaderboardScope.world());
            case FOLLOWING -> following(readerId);
            case COUNTRY -> country(readerId);
        };
    }

    /** Le lecteur et ses abonnements. */
    private CompletableFuture<com.joutio.leaderboard.domain.model.LeaderboardScope> following(PlayerIdentifier readerId) {
        return players.follows(player(readerId), MAX_FOLLOWED).thenApply(follows -> {
            Set<PlayerIdentifier> members = new LinkedHashSet<>();
            members.add(readerId);
            for (PlayerFollow follow : follows) {
                members.add(new PlayerIdentifier(follow.followedId().value()));
            }
            return com.joutio.leaderboard.domain.model.LeaderboardScope.membersOf(List.copyOf(members));
        });
    }

    /** Le pays du profil du lecteur ; sans pays, le monde. */
    private CompletableFuture<com.joutio.leaderboard.domain.model.LeaderboardScope> country(PlayerIdentifier readerId) {
        return players.profile(player(readerId)).thenApply(profile -> {
            if (profile == null || profile.country() == null) {
                return com.joutio.leaderboard.domain.model.LeaderboardScope.world();
            }
            CountryCode country = new CountryCode(profile.country().value());
            return com.joutio.leaderboard.domain.model.LeaderboardScope.countryOf(country);
        });
    }

    private static com.joutio.player.domain.identifier.PlayerIdentifier player(PlayerIdentifier readerId) {
        return new com.joutio.player.domain.identifier.PlayerIdentifier(readerId.value());
    }
}
