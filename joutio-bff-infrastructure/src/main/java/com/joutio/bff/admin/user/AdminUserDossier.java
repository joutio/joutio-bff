package com.joutio.bff.admin.user;

import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.identity.domain.query.AdminUser;
import com.joutio.identity.domain.query.AdminUserDetail;
import com.joutio.identity.domain.query.UserPremium;
import com.joutio.identity.domain.query.UserSuspension;
import com.joutio.player.domain.query.PlayerProfile;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Le dossier d'un compte dans la console, tel qu'identity le juge (suspension en cours, dernier droit Premium et droit
 * effectif à la lecture, historiques), avec le profil public du joueur ({@code null} : aucun profil) et ses
 * signalements reçus, chacun avec son signalant.
 */
public record AdminUserDossier(AdminUser account,
                               @Nullable UserSuspension currentSuspension,
                               @Nullable UserPremium currentPremium,
                               boolean premium,
                               @Nullable AdminProfileItem profile,
                               List<UserSuspension> suspensions,
                               List<UserPremium> premiums,
                               List<AdminUserReportItem> reports) {

    public static AdminUserDossier of(AdminUserDetail detail, @Nullable PlayerProfile profile,
                                      Map<String, PlayerCard> reporters) {
        AdminProfileItem shown = null;
        if (profile != null) {
            shown = AdminProfileItem.of(profile);
        }
        return new AdminUserDossier(
                detail.user(),
                detail.currentSuspension(),
                detail.currentPremium(),
                detail.premium(),
                shown,
                detail.suspensions(),
                detail.premiums(),
                detail.reports().stream().map(report -> AdminUserReportItem.of(report, reporters)).toList());
    }
}
