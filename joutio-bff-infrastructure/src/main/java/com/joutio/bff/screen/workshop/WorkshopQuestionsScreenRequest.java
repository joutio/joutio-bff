package com.joutio.bff.screen.workshop;

import com.joutio.theme.domain.model.QuestionStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Paramètres de Questions : saisie libre (chacun de ses mots dans un énoncé), statut (sans : tous sauf les archivées),
 * traduites ou non (contenu anglais), tri ({@code RECENT} par défaut), page et taille
 * ({@link com.joutio.bff.screen.shared.ScreenPages}, 50 au plus).
 */
public record WorkshopQuestionsScreenRequest(@Nullable @Size(max = 100) String q,
                                             @Nullable QuestionStatus status,
                                             @Nullable Boolean translated,
                                             @Nullable WorkshopQuestionSort sort,
                                             @Nullable @Min(0) Integer page,
                                             @Nullable @Min(1) @Max(50) Integer size) {
}
