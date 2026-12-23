package com.joutio.bff.admin.question;

import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.theme.domain.model.TopicNames;
import com.joutio.theme.domain.query.StaffQuestionDetail;

import java.util.List;
import java.util.Map;

/** Le dossier d'une question : la question, son sujet, et tous ses signalements, le plus récent d'abord. */
public record AdminQuestionDossier(AdminQuestionRow question, List<AdminQuestionReportItem> reports) {

    public static AdminQuestionDossier of(StaffQuestionDetail detail, Map<String, TopicNames> topics,
                                          Map<String, PlayerCard> reporters) {
        return new AdminQuestionDossier(
                AdminQuestionRow.of(detail.question(), topics),
                detail.reports().stream().map(report -> AdminQuestionReportItem.of(report, reporters)).toList());
    }
}
