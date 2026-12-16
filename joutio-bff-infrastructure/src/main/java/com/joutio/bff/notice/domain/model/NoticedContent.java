package com.joutio.bff.notice.domain.model;

import org.jmolecules.ddd.types.ValueObject;

/** Le contenu visé : son adresse et sa nature. */
public record NoticedContent(String url, ContentNoticeCategory category) implements ValueObject {

    public NoticedContent {
        url = ContentNoticeRules.required(url, "url");
        ContentNoticeRules.present(category, "category");
    }
}
