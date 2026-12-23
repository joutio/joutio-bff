package com.joutio.bff.screen.titles;

import com.joutio.progression.domain.model.MasteryTier;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/**
 * Paramètres de Tous les titres : un palier (aucun : tous), le tri (les plus récents d'abord par défaut), la page et sa
 * taille ({@link com.joutio.bff.screen.shared.ScreenPages}, 50 au plus).
 */
public record TitlesScreenRequest(@Nullable MasteryTier tier,
                                  @Nullable TitleSort sort,
                                  @Nullable @Min(0) Integer page,
                                  @Nullable @Min(1) @Max(50) Integer size) {
}
