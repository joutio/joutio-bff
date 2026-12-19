package com.joutio.bff.shared.application.support;

import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.shared.domain.exception.BffProblem;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Identifier;
import org.jmolecules.event.types.DomainEvent;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * La boucle d'une commande sur un agrégat enregistré du BFF, commune à tous les contextes : charger l'agrégat, lui faire
 * traiter la commande, l'enregistrer, publier ses événements une fois l'enregistrement fait, rendre son identifiant.
 * Une commande sans effet (aucun événement) n'enregistre rien.
 * Sur {@link BffError#AGGREGATE_VERSION_CONFLICT}, tout recommence depuis le chargement, au plus
 * {@value #MAX_ATTEMPTS} fois ; la décision est donc rejouable.
 *
 * @param <A> l'agrégat
 * @param <I> son identifiant
 * @param <E> ses événements
 */
public final class AggregateCommandLoop<A extends AggregateRoot<A, I>, I extends Identifier, E extends DomainEvent> {

    static final int MAX_ATTEMPTS = 3;

    private final Function<I, A> load;
    private final Consumer<A> save;
    private final Function<A, List<E>> pendingEvents;
    private final Consumer<E> publish;

    /**
     * @param load          l'agrégat enregistré ; s'il ne l'a jamais été, un agrégat neuf ou le problème de son
     *                      absence
     * @param save          l'enregistrement, qui contrôle la version chargée
     * @param pendingEvents les événements produits depuis le chargement
     * @param publish       la publication d'un événement
     */
    public AggregateCommandLoop(Function<I, A> load,
                                Consumer<A> save,
                                Function<A, List<E>> pendingEvents,
                                Consumer<E> publish) {
        this.load = load;
        this.save = save;
        this.pendingEvents = pendingEvents;
        this.publish = publish;
    }

    /**
     * Enregistre un agrégat que sa fabrique vient de créer, publie ses événements et rend son identifiant. Une création
     * ne se rejoue pas : son identifiant est neuf, un conflit est une erreur.
     */
    public I create(A created) {
        save.accept(created);
        pendingEvents.apply(created).forEach(publish);
        return created.getId();
    }

    /** Fait traiter une commande par l'agrégat {@code id} et rend son identifiant. */
    public I execute(I id, Consumer<A> decision) {
        for (int attempt = 1; ; attempt++) {
            A aggregate = load.apply(id);
            decision.accept(aggregate);
            List<E> events = pendingEvents.apply(aggregate);
            if (events.isEmpty()) {
                return aggregate.getId();
            }
            try {
                save.accept(aggregate);
            } catch (BffProblem problem) {
                if (problem.error() != BffError.AGGREGATE_VERSION_CONFLICT || attempt >= MAX_ATTEMPTS) {
                    throw problem;
                }
                continue;
            }
            events.forEach(publish);
            return aggregate.getId();
        }
    }
}
