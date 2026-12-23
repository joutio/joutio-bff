package com.joutio.bff.screen.avatar;

import com.joutio.bff.screen.shared.MicahRewardItem;
import com.joutio.player.domain.query.PlayerLocker;

/**
 * L'éditeur d'avatar : le casier du joueur relayé tel quel (avatar porté, état de chaque style jugé par le casier), et
 * la carte de la récompense Micah pour l'aide au déblocage.
 */
public record AvatarScreen(PlayerLocker locker, MicahRewardItem micah) {
}
