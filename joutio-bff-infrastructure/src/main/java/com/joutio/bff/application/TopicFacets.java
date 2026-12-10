package com.joutio.bff.application;

import java.util.List;

/** Facettes du catalogue : total et compteur de chaque catégorie (zéro compris) pour les filtres courants. */
public record TopicFacets(long total, List<CategoryFacet> categories) {

    public record CategoryFacet(String category, String label, long count) {
    }
}
