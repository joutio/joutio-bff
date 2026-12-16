package com.joutio.bff.topic.domain.model;

/** Tri du catalogue des sujets. */
public enum TopicSort {
    /** Les plus suivis. */
    POPULAR,
    /** Les plus joués. */
    MOST_PLAYED,
    /** Par nom. */
    ALPHA,
    /** Les plus frais (publication, questions approuvées). */
    RECENT,
    /** Parties créées sur 24 h, puis toutes les parties, puis le nom (« En ce moment »). */
    TRENDING
}
