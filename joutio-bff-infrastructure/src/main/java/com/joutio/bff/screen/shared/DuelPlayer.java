package com.joutio.bff.screen.shared;

import com.joutio.player.domain.model.EquippedTitle;
import org.jspecify.annotations.Nullable;

/**
 * Un joueur d'un duel tel que l'arène le présente au face-à-face : sa carte et le titre qu'il porte.
 *
 * @param title le titre porté, {@code null} s'il n'en porte pas (toujours pour le bot)
 */
public record DuelPlayer(DuelPlayerCard card, @Nullable EquippedTitle title) {
}
