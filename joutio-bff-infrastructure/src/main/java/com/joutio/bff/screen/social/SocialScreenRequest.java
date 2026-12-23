package com.joutio.bff.screen.social;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/**
 * Paramètres du Social : l'onglet (abonnements par défaut), la page et sa taille
 * ({@link com.joutio.bff.screen.shared.ScreenPages}, 50 au plus).
 */
public record SocialScreenRequest(@Nullable SocialTab tab,
                                  @Nullable @Min(0) Integer page,
                                  @Nullable @Min(1) @Max(50) Integer size) {
}
