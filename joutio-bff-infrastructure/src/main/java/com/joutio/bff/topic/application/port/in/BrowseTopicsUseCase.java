package com.joutio.bff.topic.application.port.in;

import com.joutio.bff.topic.domain.model.BrowseTopicsQuery;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.theme.domain.query.TopicCard;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Parcourir le catalogue publié ({@code topics}) : une page filtrée et triée. */
@PrimaryPort
public interface BrowseTopicsUseCase {

    /** {@code TRENDING} hors suivis : les sujets « En ce moment » ; des suivis demandés sans aucun suivi : page vide. */
    CompletableFuture<SearchResponse<TopicCard>> browse(BrowseTopicsQuery query);
}
