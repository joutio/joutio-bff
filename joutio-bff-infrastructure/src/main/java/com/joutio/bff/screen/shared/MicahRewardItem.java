package com.joutio.bff.screen.shared;

import com.joutio.player.domain.model.AvatarStyle;
import com.joutio.player.domain.model.PlayerAvatar;
import com.joutio.player.domain.query.PlayerLocker;
import com.joutio.progression.domain.model.RewardCode;
import com.joutio.progression.domain.model.RewardRules;
import com.joutio.progression.domain.query.BadgeCollection;
import com.joutio.progression.domain.query.PlayerRewards;

/**
 * La carte de la récompense Micah : le badge qui la débloque avec sa progression (progression), la récompense
 * débloquée ou non (progression), et le style porté ou non (casier).
 *
 * @param badge    le badge qui débloque la récompense, avec la progression de son compteur
 * @param unlocked la récompense est débloquée
 * @param worn     le joueur porte le style Micah
 */
public record MicahRewardItem(BadgeCollection.Item badge, boolean unlocked, boolean worn) {

    public static MicahRewardItem of(BadgeCollection badges, PlayerRewards rewards, PlayerLocker locker) {
        BadgeCollection.Item badge = badges.families().stream()
                .flatMap(family -> family.badges().stream())
                .filter(item -> item.code() == RewardRules.unlockingBadge(RewardCode.MICAH_AVATAR))
                .findFirst()
                .orElseThrow();
        boolean unlocked = rewards.rewards().stream().anyMatch(grant -> grant.code() == RewardCode.MICAH_AVATAR);
        PlayerAvatar avatar = locker.avatar();
        boolean worn = avatar != null && avatar.style() == AvatarStyle.MICAH;
        return new MicahRewardItem(badge, unlocked, worn);
    }
}
