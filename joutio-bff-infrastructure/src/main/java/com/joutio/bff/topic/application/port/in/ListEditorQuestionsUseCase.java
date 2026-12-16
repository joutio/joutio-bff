package com.joutio.bff.topic.application.port.in;

import com.joutio.bff.topic.domain.model.ListEditorQuestionsQuery;
import com.joutio.theme.domain.query.EditorQuestion;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Lister les questions de l'atelier d'un sujet ({@code editor-questions}). */
@PrimaryPort
public interface ListEditorQuestionsUseCase {

    /** Toutes pour un gestionnaire, les siennes pour un rédacteur : theme en juge depuis le demandeur préparé. */
    CompletableFuture<List<EditorQuestion>> editorQuestions(ListEditorQuestionsQuery query);
}
