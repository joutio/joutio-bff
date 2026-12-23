package com.joutio.bff.admin.user;

import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.identity.domain.query.AdminUser;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/** Un compte dans une liste de la console, avec sa carte de joueur ({@code null} : aucun profil, compte supprimé). */
public record AdminUserRow(AdminUser account, @Nullable PlayerCard player) {

    public static AdminUserRow of(AdminUser account, Map<String, PlayerCard> players) {
        return new AdminUserRow(account, players.get(account.userId().value()));
    }
}
