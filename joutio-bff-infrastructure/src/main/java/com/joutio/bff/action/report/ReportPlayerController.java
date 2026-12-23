package com.joutio.bff.action.report;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.report.application.port.in.ReportPlayerUseCase;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/**
 * {@code POST /api/players/{playerId}/reports} — le joueur connecté signale un joueur, depuis sa fiche ou une partie
 * qui les opposait : le signalant ({@code report}) prépare la commande d'identity, que le contrôleur envoie.
 */
@RestController
public class ReportPlayerController {

    private final ReportPlayerUseCase reports;
    private final CommandGateway commands;

    public ReportPlayerController(ReportPlayerUseCase reports, CommandGateway commands) {
        this.reports = reports;
        this.commands = commands;
    }

    @PostMapping("/api/players/{playerId}/reports")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> report(@PathVariable String playerId,
                                          @Valid @RequestBody ReportPlayerRequest request,
                                          SessionPlayer player) {
        return reports.report(request.toCommand(player, playerId))
                .thenCompose(commands::send)
                .thenAccept(_ -> {
                });
    }
}
