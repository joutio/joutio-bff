package com.joutio.bff.player.application.aggregate;

import com.joutio.bff.player.domain.model.AvatarStyle;
import com.joutio.bff.player.domain.model.PlayerProfileSnapshot;
import com.joutio.bff.player.domain.model.PremiumGrant;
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
import java.util.Set;

/**
 * Le profil d'un joueur, pour ce que player ne peut pas juger seul : droit à un style d'avatar (Premium, récompense
 * Micah), titre réellement débloqué (progression), blocage entre deux joueurs. Le BFF ne fait pas confiance au client.
 * Reconstruit depuis un {@link PlayerProfileSnapshot} composé de lectures, il n'est pas enregistré.
 */
public final class PlayerProfileAggregate implements AggregateRoot<PlayerProfileAggregate, PlayerIdentifier> {

    private final PlayerIdentifier id;
    private final @Nullable PremiumGrant premium;
    private final boolean micahRewarded;
    private final List<PlayerTitle> unlockedTitles;
    private final Set<PlayerIdentifier> blockRelations;

    private PlayerProfileAggregate(PlayerProfileSnapshot snapshot) {
        this.id = snapshot.playerId();
        this.premium = snapshot.premium();
        this.micahRewarded = snapshot.micahRewarded();
        this.unlockedTitles = snapshot.unlockedTitles();
        this.blockRelations = snapshot.blockRelations();
    }

    /** Reprend le profil lu chez les propriétaires de ses données. */
    public static PlayerProfileAggregate from(PlayerProfileSnapshot snapshot) {
        return new PlayerProfileAggregate(snapshot);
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
     * Premium.
     */
    public UpdatePlayerAvatarCommand changeAvatar(@Nullable AvatarOptions options,
                                                  Optional<AvatarStyle> style,
                                                  Instant at) {
        if (options == null) {
            return UpdatePlayerAvatarCommand.of(id, id, null, at);
        }
        AvatarStyle chosen = style.orElseThrow(BffError.INVALID_AVATAR_OPTIONS::problem);
        boolean premiumActive = premiumAt(at);
        switch (chosen) {
            case BASE -> {
            }
            case MICAH -> {
                if (!micahRewarded && !premiumActive) {
                    throw BffError.MICAH_LOCKED.problem();
                }
            }
            case LORELEI, NOTIONISTS -> {
                if (!premiumActive) {
                    throw BffError.PREMIUM_REQUIRED.problem();
                }
            }
        }
        return UpdatePlayerAvatarCommand.of(id, id, options, at);
    }

    /**
     * Refuse une action envers un joueur en relation de blocage, dans un sens ou dans l'autre : ni l'un ni l'autre ne
     * peut défier, suivre, rejoindre le salon de l'autre ni lui être apparié. Refus générique
     * ({@code player:unavailable}), sans dire qui a bloqué qui.
     */
    public void requireNotBlockedWith(PlayerIdentifier otherId) {
        if (blockRelations.contains(otherId)) {
            throw BffError.PLAYER_UNAVAILABLE.problem().with("userId", otherId.value());
        }
    }

    public PlayerProfileSnapshot snapshot() {
        return new PlayerProfileSnapshot(id, premium, micahRewarded, unlockedTitles, blockRelations);
    }

    @Override
    public PlayerIdentifier getId() {
        return id;
    }

    private boolean premiumAt(Instant at) {
        if (premium == null) {
            return false;
        }
        return premium.activeAt(at);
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
