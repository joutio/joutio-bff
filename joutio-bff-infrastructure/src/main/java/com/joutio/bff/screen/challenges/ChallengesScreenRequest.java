package com.joutio.bff.screen.challenges;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/**
 * Paramètres de l'écran Défis et de la page suivante des défis reçus : la page et sa taille
 * ({@link com.joutio.bff.screen.shared.ScreenPages}, 50 au plus).
 */
public record ChallengesScreenRequest(@Nullable @Min(0) Integer page, @Nullable @Min(1) @Max(50) Integer size) {
}
