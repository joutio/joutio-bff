package com.joutio.bff.report.domain.model;

import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.List;
import java.util.Optional;

/**
 * Ce que vise le signalement d'un joueur, lu chez ses propriétaires : le joueur signalé (identity, player), la partie
 * d'où part le signalement (game). Une cible absente est inconnue de son propriétaire.
 */
public record ReportTargets(List<ReportedPlayer> players,
                            List<PlayedGame> games) implements ValueObject {

    public ReportTargets {
        players = List.copyOf(players);
        games = List.copyOf(games);
    }

    public Optional<ReportedPlayer> player(UserIdentifier targetId) {
        return players.stream().filter(player -> player.targetId().equals(targetId)).findFirst();
    }

    public Optional<PlayedGame> game(GameIdentifier gameId) {
        return games.stream().filter(game -> game.gameId().equals(gameId)).findFirst();
    }
}
