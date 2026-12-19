package com.joutio.bff.topic.domain.model;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** Les questions de l'atelier d'un sujet ({@code editor-questions}), lues au nom de l'appelant. */
public record ListEditorQuestionsQuery(SessionPlayer player, TopicIdentifier topicId) implements ValueObject {

}
