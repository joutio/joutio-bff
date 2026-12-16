package com.joutio.bff.catalog.domain.declaration;

import com.joutio.bff.account.domain.model.SessionPlayer;

import java.util.Objects;
import java.util.function.Function;

/**
 * Une ressource du catalogue (ADR 0002), déclarée par son nom, sa fabrique de requête, son type de réponse et sa règle
 * d'accès. La déclaration ne connaît ni le bus ni le format JSON : l'adaptateur sortant construit la requête typée pour
 * le service propriétaire et relaie son JSON brut ; les adaptateurs entrants savent l'écrire sans le désérialiser et
 * lisent sa version.
 *
 * <pre>{@code
 * @Bean SubscribableQueryDeclaration<Topic> topic() {
 *     return SubscribableQueryDeclaration.of("topic", GetTopicQuery::new, Topic.class)
 *             .access(Access.AUTHENTICATED);
 * }
 * }</pre>
 *
 * <p>Le {@code @QueryHandler} du service propriétaire renvoie le record (ou {@code null} s'il n'existe pas encore), la
 * projection émet le record après chaque changement et termine la requête quand la ressource est supprimée. Lecture
 * {@code GET /api/queries/<nom>/{clé}}, abonnement {@code /topic/queries/<nom>/{clé}}.</p>
 *
 * @param <R> record de contrat de la ressource (type OpenAPI et type de réponse attendu), jamais désérialisé par le BFF
 */
public final class SubscribableQueryDeclaration<R> {

    public static final String DESTINATION_PREFIX = "/topic/queries/";

    private final String name;
    private final Function<String, ?> query;
    private final Class<R> responseType;
    private final Access access;

    private SubscribableQueryDeclaration(String name,
                                         Function<String, ?> query,
                                         Class<R> responseType,
                                         Access access) {
        if (name.isBlank() || name.indexOf('/') >= 0) {
            throw new IllegalArgumentException("Invalid query name " + name);
        }
        this.name = name;
        this.query = Objects.requireNonNull(query);
        this.responseType = Objects.requireNonNull(responseType);
        this.access = Objects.requireNonNull(access);
    }

    /** Une ressource, fermée à tous tant que {@link #access(Access)} ne déclare pas sa règle. */
    public static <R> SubscribableQueryDeclaration<R> of(String name,
                                                         Function<String, ?> query,
                                                         Class<R> responseType) {
        return new SubscribableQueryDeclaration<>(name, query, responseType, Access.NONE);
    }

    public SubscribableQueryDeclaration<R> access(Access rule) {
        return new SubscribableQueryDeclaration<>(name, query, responseType, rule);
    }

    public String name() {
        return name;
    }

    /** Record de contrat, pour l'OpenAPI et le catalogue. */
    public Class<R> responseType() {
        return responseType;
    }

    /** Préfixe de la destination STOMP, terminé par {@code /} ; la clé le suit, sans {@code /}. */
    public String destinationPrefix() {
        return DESTINATION_PREFIX + name + "/";
    }

    /** Règle d'accès sur le joueur connecté, évaluée avant l'abonnement : <b>locale, sans I/O</b>. */
    public boolean canSubscribe(SessionPlayer player, String key) {
        return access.allows(player, key);
    }

    /** Requête envoyée au service propriétaire pour cette clé (abonnement et lecture). */
    public Object query(String key) {
        return query.apply(key);
    }
}
