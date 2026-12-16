package com.joutio.bff.catalog.infrastructure.in.declaration.progression.request;

import com.joutio.progression.domain.identifier.GameIdentifier;
import com.joutio.progression.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.query.ProgressionQuery;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Paramètres de {@code player-games-xp} : les parties dont on veut l'XP gagnée, 100 au plus. */
public record GetGamesXpRequest(@NotBlank String userId, @NotEmpty @Size(max = 100) List<String> ids) {

    public ProgressionQuery.GetGamesXpQuery toQuery() {
        List<GameIdentifier> games = ids.stream()
                .map(GameIdentifier::new)
                .toList();
        return new ProgressionQuery.GetGamesXpQuery(new PlayerIdentifier(userId), games);
    }
}
