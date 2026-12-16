package com.joutio.bff.topic.application.port.in;

import com.joutio.bff.topic.domain.model.SuggestTopicsAndPlayersQuery;
import com.joutio.bff.topic.domain.query.Suggestions;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Recherche globale ({@code suggestions}) : sujets publiés et joueurs qui correspondent au texte. */
@PrimaryPort
public interface SuggestTopicsAndPlayersUseCase {

    /** Au plus {@code limit} sujets (les plus suivis d'abord) et {@code limit} joueurs. */
    CompletableFuture<Suggestions> suggest(SuggestTopicsAndPlayersQuery query);
}
