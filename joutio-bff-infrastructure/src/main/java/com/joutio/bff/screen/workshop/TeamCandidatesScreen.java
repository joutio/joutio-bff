package com.joutio.bff.screen.workshop;

import com.joutio.bff.screen.shared.PlayerRowItem;

import java.util.List;

/** Équipe › Inviter : les joueurs dont le pseudonyme commence par la saisie, hors de l'équipe. */
public record TeamCandidatesScreen(List<PlayerRowItem> players) {

    public static final int LIMIT = 20;
}
