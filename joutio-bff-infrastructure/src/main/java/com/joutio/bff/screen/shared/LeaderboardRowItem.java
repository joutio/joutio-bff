package com.joutio.bff.screen.shared;

/** Une ligne de classement telle qu'un écran la montre : rang dans la portée, joueur et XP de la période. */
public record LeaderboardRowItem(int rank, PlayerCard player, int xp) {
}
