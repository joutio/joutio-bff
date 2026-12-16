package com.joutio.bff.topic.domain.query;

import org.jmolecules.architecture.cqrs.QueryModel;

import java.util.List;

/** Facettes du catalogue : total et compteur de chaque catégorie (zéro compris) pour les filtres courants. */
@QueryModel
public record TopicFacets(long total, List<CategoryFacet> categories) {

    public record CategoryFacet(String category, String label, long count) {
    }
}
