package com.joutio.bff.application.query;

import org.axonframework.messaging.responsetypes.ResponseType;

import java.util.List;

/**
 * Ce que le pont relaie en STOMP : une lecture d'un service dont la suite est poussée ({@code subscriptionQuery} côté
 * BFF, {@code QueryUpdateEmitter} côté projection).
 *
 * <p>Deux formes, une seule mécanique (le pont {@code QuerySubscriptions}) :</p>
 * <ul>
 *   <li>{@link Query} : une ressource du catalogue, sa valeur puis ses événements, sur
 *   {@code /topic/queries/<requête>/{clé}} ;</li>
 *   <li>{@link AggregateStream} : le flux d'un agrégat (duel, salle, ticket), l'historique puis chaque événement, sur
 *   la destination et dans le contrat existants.</li>
 * </ul>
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
