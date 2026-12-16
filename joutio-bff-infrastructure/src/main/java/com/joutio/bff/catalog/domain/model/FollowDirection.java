package com.joutio.bff.catalog.domain.model;

/** Le sens des suivis lus d'un joueur : ceux qu'il suit, ou ceux qui le suivent. */
public enum FollowDirection {
    /** Les joueurs qu'il suit ({@code following}). */
    FOLLOWING("followerId"),
    /** Ses abonnés ({@code followers}). */
    FOLLOWERS("followedId");

    private final String property;

    FollowDirection(String property) {
        this.property = property;
    }

    /** La propriété de player qui désigne le joueur dans ce sens. */
    public String property() {
        return property;
    }
}
