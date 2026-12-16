package com.joutio.bff.report.infrastructure.out.theme;

import com.joutio.bff.report.application.port.out.ThemeReadPort;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import com.joutio.theme.domain.query.QuestionReport;
import com.joutio.theme.domain.query.QuestionReportQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/** Les signalements de question par le bus de requêtes ({@code GetQuestionReportQuery}). */
@Component
@SecondaryAdapter
public class ThemeReadAdapter implements ThemeReadPort {

    private final QueryGateway queryGateway;

    public ThemeReadAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<QuestionReport> questionReport(QuestionReportIdentifier reportId) {
        return queryGateway.query(
                new QuestionReportQuery.GetQuestionReportQuery(reportId),
                QueryResponseTypes.instanceOf(QuestionReport.class));
    }
}
