package com.joutio.bff.screen.profile;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/** Paramètres de Sujets joués : la page et sa taille ({@link com.joutio.bff.screen.shared.ScreenPages}, 50 au plus). */
public record PlayedTopicsScreenRequest(@Nullable @Min(0) Integer page, @Nullable @Min(1) @Max(50) Integer size) {
}
