package com.joutio.bff.notice.domain.model;

import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** Une notification de contenu de la file de la console. */
public record ReadContentNoticeQuery(ContentNoticeIdentifier noticeId) implements ValueObject {
}
