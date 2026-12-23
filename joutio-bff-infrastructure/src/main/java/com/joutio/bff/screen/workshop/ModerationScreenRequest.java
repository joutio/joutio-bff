package com.joutio.bff.screen.workshop;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/** Paramètres de Modération : la page des questions à valider et sa taille (50 au plus). */
public record ModerationScreenRequest(@Nullable @Min(0) Integer page,
                                      @Nullable @Min(1) @Max(50) Integer size) {
}
