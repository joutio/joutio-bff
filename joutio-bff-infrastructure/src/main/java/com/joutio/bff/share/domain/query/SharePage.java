package com.joutio.bff.share.domain.query;

import com.joutio.bff.share.domain.model.ShareDefaultImage;
import com.joutio.bff.share.domain.model.SharePageKind;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.AccountStatusRules;
import com.joutio.identity.domain.query.UserStatus;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.TopicDescription;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.Topic;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Contenu public d'un lien de partage : titre, description et image d'aperçu (Open Graph). Ce qui n'est pas public
 * (compte supprimé ou suspendu, sujet non publié, contenu illisible) sert la page générique de son type.
 *
 * @param appPath chemin de l'écran dans l'app (web et lien universel), sans origine
 */
@QueryModel
public record SharePage(SharePageKind kind, String title, String description, String image, String appPath) {

    private static final String TAGLINE = "Joutio, le jeu de duels de culture générale.";

    /** Le profil d'un joueur dont le compte se montre à cet instant (ni supprimé ni suspendu). */
    public static SharePage profile(UserIdentifier userId,
                                    @Nullable UserStatus account,
                                    @Nullable PlayerProfile player,
                                    Instant at,
                                    ShareDefaultImage defaultImage) {
        if (account == null || player == null || !visible(account, at)) {
            return generic(SharePageKind.PROFILE, "/", defaultImage);
        }
        String pseudonym = player.pseudonym().value();
        String description = "Rejoins " + pseudonym + " sur " + TAGLINE;
        if (player.bio() != null && !player.bio().value().isBlank()) {
            description = player.bio().value();
        }
        String banner = null;
        if (player.bannerUrl() != null) {
            banner = player.bannerUrl().value();
        }
        return new SharePage(
                SharePageKind.PROFILE,
                pseudonym + " te défie sur Joutio",
                description,
                image(banner, defaultImage),
                "/players/" + userId.value());
    }

    /** Un sujet publié, avec sa bannière ou à défaut son image. */
    public static SharePage topic(TopicIdentifier topicId, @Nullable Topic topic, ShareDefaultImage defaultImage) {
        if (topic == null || topic.status() != TopicStatus.PUBLISHED) {
            return generic(SharePageKind.TOPIC, "/topics", defaultImage);
        }
        TopicDescription description = topic.descriptions().in(Language.FR);
        String descriptionText = TAGLINE;
        if (description != null) {
            descriptionText = description.value();
        }
        MediaUrl picture = topic.bannerUrl();
        if (picture == null) {
            picture = topic.imageUrl();
        }
        String pictureUrl = null;
        if (picture != null) {
            pictureUrl = picture.value();
        }
        return new SharePage(
                SharePageKind.TOPIC,
                topic.names().in(Language.FR).value() + " sur Joutio : viens me défier !",
                descriptionText,
                image(pictureUrl, defaultImage),
                "/topics/" + topicId.value());
    }

    /**
     * Invitation tant que le salon attend ses joueurs, sinon « salon expiré ou introuvable » ; l'app ouverte sur le
     * même chemin affiche le refus d'entrée d'un salon fermé.
     */
    public static SharePage room(RoomIdentifier roomId, @Nullable Room room, ShareDefaultImage defaultImage) {
        String appPath = "/join/" + roomId.value();
        if (room != null && room.status().isOpen()) {
            return new SharePage(
                    SharePageKind.ROOM,
                    "Un défi t'attend sur Joutio",
                    "Rejoins le salon et affronte ton adversaire en direct.",
                    defaultImage.url(),
                    appPath);
        }
        return new SharePage(
                SharePageKind.ROOM,
                "Salon expiré ou introuvable",
                "Ce salon n'est plus disponible. Lance un nouveau duel sur Joutio.",
                defaultImage.url(),
                appPath);
    }

    /** La page générique d'un type, quand son contenu n'est pas public ou pas lisible. */
    public static SharePage generic(SharePageKind kind, String appPath, ShareDefaultImage defaultImage) {
        return new SharePage(
                kind,
                "Joutio",
                "Défie tes amis en duels de culture générale.",
                defaultImage.url(),
                appPath);
    }

    /** Un compte supprimé ou suspendu à cet instant ne se montre pas. */
    private static boolean visible(UserStatus account, Instant at) {
        if (account.status() == AccountStatus.DELETED) {
            return false;
        }
        return !AccountStatusRules.isSuspended(account.status(), account.suspendedUntil(), at);
    }

    private static String image(@Nullable String url, ShareDefaultImage defaultImage) {
        if (url == null || url.isBlank()) {
            return defaultImage.url();
        }
        return url;
    }
}
