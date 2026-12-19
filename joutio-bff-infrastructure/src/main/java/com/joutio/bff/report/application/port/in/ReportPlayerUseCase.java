package com.joutio.bff.report.application.port.in;

import com.joutio.bff.report.domain.command.ReporterCommand.ReportPlayerCommand;
import com.joutio.identity.domain.command.UserReportCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Signaler un joueur ({@code report-player}). */
@PrimaryPort
public interface ReportPlayerUseCase {

    /**
     * Prépare la commande d'identity : le joueur visé existe et n'est pas supprimé, la partie éventuelle est terminée
     * et les opposait ; le signalement porte un instantané du profil visé.
     */
    CompletableFuture<UserReportCommand.ReportUserCommand> report(ReportPlayerCommand command);
}
