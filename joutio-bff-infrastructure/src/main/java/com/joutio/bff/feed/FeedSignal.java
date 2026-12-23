package com.joutio.bff.feed;

import java.util.List;

/**
 * Un signal du fil : ce qui a changé, sans la valeur, que l'écran relit.
 *
 * @param ids les identifiants concernés (défi, salle, sujet), vides quand le signal porte sur le joueur lui-même
 */
public record FeedSignal(FeedType type, List<String> ids) {

    public FeedSignal {
        ids = List.copyOf(ids);
    }

    public static FeedSignal of(FeedType type, String id) {
        return new FeedSignal(type, List.of(id));
    }

    public static FeedSignal of(FeedType type) {
        return new FeedSignal(type, List.of());
    }
}
