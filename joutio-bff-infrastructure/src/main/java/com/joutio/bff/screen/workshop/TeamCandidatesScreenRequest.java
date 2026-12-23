package com.joutio.bff.screen.workshop;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Paramètres d'Équipe › Inviter : le début d'un pseudonyme. */
public record TeamCandidatesScreenRequest(@NotBlank @Size(max = 20) String q) {
}
