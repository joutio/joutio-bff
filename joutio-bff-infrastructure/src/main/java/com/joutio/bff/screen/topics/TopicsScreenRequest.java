package com.joutio.bff.screen.topics;

import com.joutio.theme.domain.model.TopicCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Paramètres de l'écran Sujets : saisie libre (chacun de ses mots dans un nom), univers (plusieurs à la fois, tous
 * sans), « Mes thèmes » ({@code ALL} par défaut), tri ({@code POPULAR} par défaut), page et taille
 * ({@link com.joutio.bff.screen.shared.ScreenPages}, 50 au plus).
 */
public record TopicsScreenRequest(@Nullable @Size(max = 100) String q,
                                  @Nullable List<TopicCategory> categories,
                                  @Nullable TopicsScope scope,
                                  @Nullable TopicsSort sort,
                                  @Nullable @Min(0) Integer page,
                                  @Nullable @Min(1) @Max(50) Integer size) {
}
