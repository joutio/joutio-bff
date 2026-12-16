package com.joutio.bff.leaderboard.application.port.out;

import com.joutio.leaderboard.domain.identifier.PlayerIdentifier;
import com.joutio.leaderboard.domain.model.CountryCode;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Le lecteur d'un classement, tel que player le connaît : ses abonnements et son pays. */
@SecondaryPort
public interface LeaderboardReaderPort {

    /** Les joueurs que le lecteur suit, au plus {@code limit}, du plus récent au plus ancien. */
    CompletableFuture<List<PlayerIdentifier>> followed(PlayerIdentifier readerId, int limit);

    /** Le pays de son profil ; vide sans pays ou sans profil. */
    CompletableFuture<Optional<CountryCode>> country(PlayerIdentifier readerId);
}
