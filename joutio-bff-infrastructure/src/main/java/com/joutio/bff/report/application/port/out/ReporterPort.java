package com.joutio.bff.report.application.port.out;

import com.joutio.bff.report.application.aggregate.Reporter;
import com.joutio.bff.report.domain.command.ReporterCommand;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** Le signalant, chargé avec ce que vise son signalement pour juger une commande. */
@SecondaryPort
public interface ReporterPort {

    /**
     * Le signalant de la commande et ses cibles, lues en parallèle : la question et le créateur de son sujet, le compte
     * et le profil du joueur signalé, la partie d'où part le signalement. Une cible inconnue de son propriétaire est
     * absente.
     */
    CompletableFuture<Reporter> reporter(ReporterCommand command);
}
