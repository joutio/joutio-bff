package com.joutio.bff.moderation.infrastructure.in.declaration.request;

import com.joutio.bff.catalog.domain.model.ModerationNoteRules;
import com.joutio.theme.domain.command.QuestionReportCommand;
import com.joutio.theme.domain.model.ModerationNote;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.query.QuestionReport;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Corps de {@code resolve-question-report} : un signalement, désigné par son id ; le BFF retrouve son fil chez theme. */
public record ResolveQuestionReportRequest(@NotBlank String reportId,
                                           @Nullable @Size(max = ModerationNote.MAX_LENGTH) String note) {

    public QuestionReportCommand.ResolveQuestionReportCommand toCommand(QuestionReport report, Requester requester) {
        return new QuestionReportCommand.ResolveQuestionReportCommand(
                report.threadId(),
                report.reportId(),
                requester,
                ModerationNoteRules.topicNote(note),
                Instant.now());
    }
}
