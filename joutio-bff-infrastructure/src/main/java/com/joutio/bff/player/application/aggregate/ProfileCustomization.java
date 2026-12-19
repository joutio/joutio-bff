package com.joutio.bff.player.application.aggregate;

import com.joutio.bff.player.domain.command.ProfileCustomizationCommand.EquipTitleCommand;
import com.joutio.bff.player.domain.command.ProfileCustomizationCommand.UpdateAvatarCommand;
import com.joutio.bff.player.domain.model.AvatarStyle;
import com.joutio.bff.player.domain.model.TitleKey;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerAvatarCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerEquippedTitleCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.identifier.TopicIdentifier;
import com.joutio.player.domain.model.AvatarOptions;
import com.joutio.player.domain.model.EquippedTitle;
import com.joutio.player.domain.model.TitleTier;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.model.PlayerTitle;
import org.jmolecules.ddd.types.AggregateRoot;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * La personnalisation du profil d'un joueur, pour ce que player ne peut pas juger seul : droit à un style d'avatar
 * (Premium, récompense Micah) et titre réellement débloqué. Le BFF ne fait pas confiance au client. Elle juge chaque
 * commande ({@code handle}) et rédige la commande de player, datée de l'instant de la commande. Son état est chargé
 * pour la commande : le Premium effectif du joueur connecté, sa récompense Micah et ses titres débloqués
 * (progression), et le style nommé dans les options d'avatar de la commande (vide : options illisibles ou style
 * inconnu). Elle n'est pas enregistrée.
 */
public final class ProfileCustomization implements AggregateRoot<ProfileCustomization, PlayerIdentifier> {

    private final PlayerIdentifier id;
    private final boolean premium;
    private final boolean micahRewarded;
    private final List<PlayerTitle> unlockedTitles;
    private final Optional<AvatarStyle> avatarStyle;

    private ProfileCustomization(PlayerIdentifier id,
                                 boolean premium,
                                 boolean micahRewarded,
                                 List<PlayerTitle> unlockedTitles,
                                 Optional<AvatarStyle> avatarStyle) {
        this.id = id;
        this.premium = premium;
        this.micahRewarded = micahRewarded;
        this.unlockedTitles = List.copyOf(unlockedTitles);
        this.avatarStyle = avatarStyle;
    }

    /** La personnalisation, chargée pour une commande chez les propriétaires de ses données. */
    public static ProfileCustomization restore(PlayerIdentifier id,
                                               boolean premium,
                                               boolean micahRewarded,
                                               List<PlayerTitle> unlockedTitles,
                                               Optional<AvatarStyle> avatarStyle) {
        return new ProfileCustomization(id, premium, micahRewarded, unlockedTitles, avatarStyle);
    }

    /**
     * Porte un titre débloqué dans son sujet, ou ôte le titre porté sans clé. Un palier non atteint est refusé avec le
     * palier le plus haut atteint dans ce sujet ({@code NONE} sans aucun).
     */
    public UpdatePlayerEquippedTitleCommand handle(EquipTitleCommand command) {
        TitleKey key = command.title();
        if (key == null) {
            return UpdatePlayerEquippedTitleCommand.of(id, id, null, command.at());
        }
        PlayerTitle title = key.toPlayerTitle();
        requireUnlocked(title);
        EquippedTitle equipped = new EquippedTitle(
                new TopicIdentifier(title.topicId().value()),
                new TitleTier(title.tier().name()));
        return UpdatePlayerEquippedTitleCommand.of(id, id, equipped, command.at());
    }

    /**
     * Change l'avatar, ou l'efface sans options. Le style est celui nommé dans les options (vide : options illisibles)
     * : l'avatar de base est gratuit, Micah demande la récompense ou le Premium, Lorelei et Notionists le Premium.
     */
    public UpdatePlayerAvatarCommand handle(UpdateAvatarCommand command) {
        AvatarOptions options = command.avatarOptions();
        if (options == null) {
            return UpdatePlayerAvatarCommand.of(id, id, null, command.at());
        }
        AvatarStyle chosen = avatarStyle.orElseThrow(BffError.INVALID_AVATAR_OPTIONS::problem);
        switch (chosen) {
            case BASE -> {
            }
            case MICAH -> {
                if (!micahRewarded && !premium) {
                    throw BffError.MICAH_LOCKED.problem();
                }
            }
            case LORELEI, NOTIONISTS -> {
                if (!premium) {
                    throw BffError.PREMIUM_REQUIRED.problem();
                }
            }
        }
        return UpdatePlayerAvatarCommand.of(id, id, options, command.at());
    }

    @Override
    public PlayerIdentifier getId() {
        return id;
    }

    private void requireUnlocked(PlayerTitle title) {
        List<PlayerTitle> topicTitles = unlockedTitles.stream()
                .filter(unlocked -> unlocked.topicId().equals(title.topicId()))
                .toList();
        boolean unlocked = topicTitles.stream().anyMatch(candidate -> candidate.tier() == title.tier());
        if (unlocked) {
            return;
        }
        String reached = topicTitles.stream()
                .map(PlayerTitle::tier)
                .max(Comparator.naturalOrder())
                .map(MasteryTier::name)
                .orElse("NONE");
        throw BffError.TITLE_NOT_EARNED.problem()
                .with("titleKey", title.key())
                .with("reachedGrade", reached);
    }
}
