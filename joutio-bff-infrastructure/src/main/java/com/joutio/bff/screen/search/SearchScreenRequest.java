package com.joutio.bff.screen.search;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Paramètre de la recherche globale : le texte saisi, 2 caractères au moins. */
public record SearchScreenRequest(@NotNull @Size(min = 2, max = 100) String q) {
}
