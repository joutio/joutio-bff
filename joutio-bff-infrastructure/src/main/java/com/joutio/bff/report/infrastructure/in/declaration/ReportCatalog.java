package com.joutio.bff.report.infrastructure.in.declaration;

import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.report.application.port.in.LocateQuestionReportUseCase;
import com.joutio.bff.report.application.port.in.ReportPlayerUseCase;
import com.joutio.bff.report.application.port.in.ReportQuestionUseCase;
import com.joutio.bff.report.domain.query.ReportLocation;
import com.joutio.bff.report.infrastructure.in.declaration.request.LocateQuestionReportRequest;
import com.joutio.bff.report.infrastructure.in.declaration.request.ReportPlayerRequest;
import com.joutio.bff.report.infrastructure.in.declaration.request.ReportQuestionRequest;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** Signalements des joueurs : une question jouée, un joueur, et l'emplacement d'un signalement. */
@Configuration(proxyBeanMethods = false)
@PrimaryAdapter
public class ReportCatalog {

    /** Depuis la revue d'une partie terminée : la question y a été jouée par le joueur. */
    @Bean
    CommandDeclaration<ReportQuestionRequest> reportQuestion(ReportQuestionUseCase reports, Clock clock) {
        return CommandDeclaration.prepared("report-question",
                ReportQuestionRequest.class,
                (session, body) -> reports.report(body.toCommand(session, clock.instant())));
    }

    /** Un joueur signale un autre joueur, depuis sa fiche ou une partie qui les opposait. */
    @Bean
    CommandDeclaration<ReportPlayerRequest> reportPlayer(ReportPlayerUseCase reports, Clock clock) {
        return CommandDeclaration.prepared("report-player",
                ReportPlayerRequest.class,
                (session, body) -> reports.report(body.toCommand(session, clock.instant())));
    }

    /** Où se trouve un signalement (lien d'une notification). */
    @Bean
    QueryDeclaration<LocateQuestionReportRequest> questionReportLocation(LocateQuestionReportUseCase reports) {
        return QueryDeclaration.one("question-report-location", LocateQuestionReportRequest.class, ReportLocation.class)
                .prepared((_, params) -> reports.locate(params.toQuery()));
    }
}
