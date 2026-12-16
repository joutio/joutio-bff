package com.joutio.bff.catalog.domain.model;

import com.joutio.theme.domain.model.ModerationNote;
import org.jspecify.annotations.Nullable;

/** Les notes de modération facultatives : une note absente ou vide n'en est pas une. */
public final class ModerationNoteRules {

    private ModerationNoteRules() {
    }

    /** Une note sur un sujet ou une question (theme). */
    public static @Nullable ModerationNote topicNote(@Nullable String note) {
        if (note == null || note.isBlank()) {
            return null;
        }
        return new ModerationNote(note);
    }

    /** Une note sur un compte (identity). */
    public static com.joutio.identity.domain.model.@Nullable ModerationNote accountNote(@Nullable String note) {
        if (note == null || note.isBlank()) {
            return null;
        }
        return new com.joutio.identity.domain.model.ModerationNote(note);
    }
}
