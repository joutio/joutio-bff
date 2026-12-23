package com.joutio.bff.screen.workshop;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Paramètres de Nouveau sujet : le nom saisi, de 3 caractères au moins. */
public record NewTopicScreenRequest(@NotBlank @Size(min = 3, max = 100) String name) {
}
