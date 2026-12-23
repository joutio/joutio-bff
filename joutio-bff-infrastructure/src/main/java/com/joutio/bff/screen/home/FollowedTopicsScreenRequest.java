package com.joutio.bff.screen.home;

import com.joutio.theme.domain.model.TopicCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Paramètres de l'onglet Suivis : les univers choisis (aucun : tous), la page et sa taille
 * ({@link com.joutio.bff.screen.shared.ScreenPages}, 50 au plus).
 */
public record FollowedTopicsScreenRequest(@Nullable @Size(max = 20) List<TopicCategory> categories,
                                          @Nullable @Min(0) Integer page,
                                          @Nullable @Min(1) @Max(50) Integer size) {
}
