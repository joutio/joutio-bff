package com.joutio.bff.screen.session;

import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.bff.screen.shared.PremiumItem;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.jspecify.annotations.Nullable;

/**
 * L'entrée dans l'application.
 *
 * @param player   le joueur connecté, absent tant que player n'a pas créé son profil (inscription toute fraîche) : le
 *                 signal {@code PROFILE} dit de relire
 * @param language la langue de l'interface et des sujets
 * @param premium  son Premium effectif, absent sans Premium
 */
public record SessionScreen(@Nullable PlayerCard player,
                            Language language,
                            @Nullable PremiumItem premium) {
}
