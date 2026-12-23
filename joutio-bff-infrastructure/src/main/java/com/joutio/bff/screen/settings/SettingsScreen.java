package com.joutio.bff.screen.settings;

import com.joutio.bff.screen.shared.PremiumItem;
import com.joutio.identity.domain.model.SocialProvider;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.notification.domain.model.NotificationCategory;
import com.joutio.notification.domain.query.NotificationPreferences;
import com.joutio.player.domain.query.PlayerSettings;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.Set;

/**
 * Les Réglages du joueur connecté.
 *
 * @param birthDate                      sa date de naissance, privée, absente tant qu'il ne l'a pas donnée
 * @param premium                        son Premium effectif, absent sans Premium
 * @param disabledNotificationCategories les catégories coupées ; toutes les autres sont actives
 */
public record SettingsScreen(String email,
                             Set<SocialProvider> linkedSocialAccounts,
                             @Nullable LocalDate birthDate,
                             @Nullable PremiumItem premium,
                             Language language,
                             boolean autoTrainOnTimeout,
                             Set<NotificationCategory> disabledNotificationCategories) {

    public static SettingsScreen of(UserAccount account,
                                    boolean premium,
                                    PlayerSettings settings,
                                    NotificationPreferences preferences) {
        return new SettingsScreen(
                account.email().value(),
                account.linkedSocialAccounts(),
                account.birthDate(),
                PremiumItem.of(premium, account),
                settings.language(),
                settings.autoTrainOnTimeout(),
                preferences.disabled().categories());
    }
}
