package com.joutio.bff.player.application.aggregate;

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
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * La personnalisation du profil d'un joueur, pour ce que player ne peut pas juger seul : droit à un style d'avatar
 * (Premium, récompense Micah) et titre réellement débloqué. Le BFF ne fait pas confiance au client. Son état est lu
 * chez progression (récompense Micah, titres débloqués) ; il n'est pas enregistré.
 */
public final class ProfileCustomization implements AggregateRoot<ProfileCustomization, PlayerIdentifier> {

    private final PlayerIdentifier id;
    private final boolean micahRewarded;
    private final List<PlayerTitle> unlockedTitles;

    private ProfileCustomization(PlayerIdentifier id, boolean micahRewarded, List<PlayerTitle> unlockedTitles) {
        this.id = id;
        this.micahRewarded = micahRewarded;
        this.unlockedTitles = List.copyOf(unlockedTitles);
    }

    /** La personnalisation, lue chez le propriétaire de ses données. */
    public static ProfileCustomization restore(PlayerIdentifier id,
                                               boolean micahRewarded,
                                               List<PlayerTitle> unlockedTitles) {
        return new ProfileCustomization(id, micahRewarded, unlockedTitles);
    }

    /**
     * Porte un titre débloqué dans son sujet, ou ôte le titre porté sans clé. Un palier non atteint est refusé avec le
     * palier le plus haut atteint dans ce sujet ({@code NONE} sans aucun).
     */
    public UpdatePlayerEquippedTitleCommand equipTitle(@Nullable TitleKey key, Instant at) {
        if (key == null) {
            return UpdatePlayerEquippedTitleCommand.of(id, id, null, at);
        }
        PlayerTitle title = key.toPlayerTitle();
        requireUnlocked(title);
        EquippedTitle equipped = new EquippedTitle(
                new TopicIdentifier(title.topicId().value()),
                new TitleTier(title.tier().name()));
        return UpdatePlayerEquippedTitleCommand.of(id, id, equipped, at);
    }

    /**
     * Change l'avatar, ou l'efface sans options. Le style est lu dans les options ({@code style} vide : options
     * illisibles) : l'avatar de base est gratuit, Micah demande la récompense ou le Premium, Lorelei et Notionists le
     * Premium ({@code premium} : le Premium effectif du joueur connecté).
     */
    public UpdatePlayerAvatarCommand changeAvatar(@Nullable AvatarOptions options,
                                                  Optional<AvatarStyle> style,
                                                  boolean premium,
                                                  Instant at) {
        if (options == null) {
            return UpdatePlayerAvatarCommand.of(id, id, null, at);
        }
        AvatarStyle chosen = style.orElseThrow(BffError.INVALID_AVATAR_OPTIONS::problem);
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
        return UpdatePlayerAvatarCommand.of(id, id, options, at);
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
