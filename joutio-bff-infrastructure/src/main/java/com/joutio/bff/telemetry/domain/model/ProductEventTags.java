package com.joutio.bff.telemetry.domain.model;

import org.jmolecules.ddd.types.ValueObject;

/**
 * Étiquettes bornées du compteur d'un événement produit : chaque valeur appartient à une liste fermée, ou vaut
 * {@code ""} quand la propriété manque.
 */
public record ProductEventTags(
        ProductEventName event,
        String mode,
        String first,
        String outcome,
        String bot,
        String auto) implements ValueObject {

    /** Les étiquettes d'un événement connu, propriétés ramenées à leurs listes fermées. */
    public static ProductEventTags of(ProductEventName event, ProductEventProperties properties) {
        return new ProductEventTags(
                event,
                TelemetryRules.mode(properties.get("mode")),
                TelemetryRules.flag(properties.get("first")),
                TelemetryRules.outcome(properties.get("outcome")),
                TelemetryRules.flag(properties.get("bot")),
                TelemetryRules.flag(properties.get("auto")));
    }
}
