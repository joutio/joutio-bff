package com.joutio.bff.application.query;

import org.axonframework.messaging.responsetypes.ResponseType;

import java.util.List;

/**
 * Ce que le pont ({@code QuerySubscriptions}) relaie en STOMP : une lecture d'un service dont la suite est poussée
 * ({@code subscriptionQuery} côté BFF, {@code QueryUpdateEmitter} côté projection). Seule forme : {@link Query}, une
 * ressource du catalogue, sa valeur puis ses événements, sur {@code /topic/queries/<requête>/{clé}}.
 *
 * @param <I> résultat initial de la requête
 * @param <U> update poussé par la projection
 */
public interface QuerySource<I, U> {

    /** Préfixe de la destination STOMP, terminé par {@code /} ; la clé le suit, sans {@code /}. */
    String destinationPrefix();

    /** Règle d'accès, évaluée avant l'abonnement : <b>locale, sans I/O</b>. */
    boolean canSubscribe(String userId, String key);

    /** Requête envoyée au service propriétaire pour cette clé (abonnement et lecture). */
    Object query(String key);

    ResponseType<I> initialResponseType();

    ResponseType<U> updateResponseType();

    /** Messages d'un résultat initial, par version croissante ; vide si aucune valeur. */
    List<Outgoing> initial(String key, I initial);

    /** Message d'un update. */
    Outgoing update(String key, U update);
}
