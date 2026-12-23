package com.joutio.bff.admin.question;

import com.joutio.theme.domain.model.TopicNames;
import com.joutio.theme.domain.query.EditorQuestion;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/** Une question dans la console, avec le nom français de son sujet ({@code null} : sujet supprimé). */
public record AdminQuestionRow(EditorQuestion question, @Nullable String topicName) {

    public static AdminQuestionRow of(EditorQuestion question, Map<String, TopicNames> topics) {
        TopicNames names = topics.get(question.topicId().value());
        String topicName = null;
        if (names != null) {
            topicName = names.french().value();
        }
        return new AdminQuestionRow(question, topicName);
    }
}
