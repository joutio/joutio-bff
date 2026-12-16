package com.joutio.bff.topic.application.service;

import com.joutio.bff.topic.domain.model.ListEditorQuestionsQuery;
import com.joutio.bff.topic.application.port.in.ListEditorQuestionsUseCase;
import com.joutio.bff.topic.application.port.in.PrepareRequesterUseCase;
import com.joutio.bff.topic.application.port.out.TopicReadPort;
import com.joutio.theme.domain.query.EditorQuestion;
import org.jmolecules.ddd.annotation.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Les questions de l'atelier, lues avec le demandeur préparé (son Premium) : theme juge ce qu'il peut voir. */
@Service
public class EditorQuestionService implements ListEditorQuestionsUseCase {

    private final PrepareRequesterUseCase requesters;
    private final TopicReadPort topics;

    public EditorQuestionService(PrepareRequesterUseCase requesters, TopicReadPort topics) {
        this.requesters = requesters;
        this.topics = topics;
    }

    @Override
    public CompletableFuture<List<EditorQuestion>> editorQuestions(ListEditorQuestionsQuery query) {
        return requesters.requester(query.player())
                .thenCompose(requester -> topics.editorQuestions(query.topicId(), requester));
    }
}
