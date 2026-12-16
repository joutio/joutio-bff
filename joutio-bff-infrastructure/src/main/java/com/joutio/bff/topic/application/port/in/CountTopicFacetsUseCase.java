package com.joutio.bff.topic.application.port.in;

import com.joutio.bff.topic.domain.model.CountTopicFacetsQuery;
import com.joutio.bff.topic.domain.query.TopicFacets;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Compter les sujets publiés par catégorie ({@code topic-facets}). */
@PrimaryPort
public interface CountTopicFacetsUseCase {

    /** Le total et chaque catégorie, zéro compris ; toutes catégories confondues. */
    CompletableFuture<TopicFacets> facets(CountTopicFacetsQuery query);
}
