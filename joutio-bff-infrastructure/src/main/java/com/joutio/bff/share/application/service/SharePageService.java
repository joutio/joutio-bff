package com.joutio.bff.share.application.service;

import com.joutio.bff.share.domain.model.ShareDefaultImage;
import com.joutio.bff.share.domain.model.SharePageKind;
import com.joutio.bff.share.application.port.in.ReadSharePageUseCase;
import com.joutio.bff.share.application.port.out.ShareContentPort;
import com.joutio.bff.share.domain.query.SharePage;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.AccountStatusRules;
import com.joutio.identity.domain.query.UserStatus;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.TopicDescription;
import com.joutio.theme.domain.model.TopicName;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.Topic;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

/**
 * Contenu public d'un lien de partage : titre, description et image d'aperçu (Open Graph), chemin de l'écran dans les
 * apps. Chaque page lit les ressources de son objet ({@code user-status} et {@code profile}, {@code topic},
 * {@code room}) en requêtes simples, chaînées sans attente.
 */
@Service
public class SharePageService implements ReadSharePageUseCase {

    private static final String TAGLINE = "Joutio, le jeu de duels de culture générale.";

    private final ShareContentPort content;
    private final ShareDefaultImage defaultImage;

    public SharePageService(ShareContentPort content, ShareDefaultImage defaultImage) {
        this.content = content;
        this.defaultImage = defaultImage;
    }

    @Override
    public CompletableFuture<SharePage> profile(UserIdentifier userId) {
        CompletableFuture<UserStatus> status = content.userStatus(userId);
        CompletableFuture<PlayerProfile> profile = content.profile(new PlayerIdentifier(userId.value()));
        return status.thenCombine(profile, (account, player) -> profilePage(userId, account, player))
                .exceptionally(_ -> generic(SharePageKind.PROFILE, "/"));
    }

    @Override
    public CompletableFuture<SharePage> topic(TopicIdentifier topicId) {
        return content.topic(topicId)
                .thenApply(topic -> topicPage(topicId, topic))
                .exceptionally(_ -> generic(SharePageKind.TOPIC, "/topics"));
    }

    @Override
    public CompletableFuture<SharePage> room(RoomIdentifier roomId) {
        return content.room(roomId)
                .thenApply(SharePageService::open)
                .exceptionally(_ -> false)
                .thenApply(open -> roomPage(roomId, open));
    }

    private SharePage profilePage(UserIdentifier userId, @Nullable UserStatus account, @Nullable PlayerProfile player) {
        if (account == null || player == null || !visible(account, Instant.now())) {
            return generic(SharePageKind.PROFILE, "/");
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
                image(banner),
                "/players/" + userId.value());
    }

    private SharePage topicPage(TopicIdentifier topicId, @Nullable Topic topic) {
        if (topic == null || topic.status() != TopicStatus.PUBLISHED) {
            return generic(SharePageKind.TOPIC, "/topics");
        }
        TopicName name = topic.names().in(Language.FR);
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
                name.value() + " sur Joutio : viens me défier !",
                descriptionText,
                image(pictureUrl),
                "/topics/" + topicId.value());
    }

    /**
     * L'app ouverte sur le même chemin affiche le refus d'entrée d'un salon fermé.
     */
    private SharePage roomPage(RoomIdentifier roomId, boolean open) {
        String appPath = "/join/" + roomId.value();
        if (open) {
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

    private static boolean open(@Nullable Room room) {
        return room != null && room.status().isOpen();
    }

    /** Un compte supprimé ou suspendu à cet instant ne se montre pas. */
    private static boolean visible(UserStatus account, Instant now) {
        if (account.status() == AccountStatus.DELETED) {
            return false;
        }
        return !AccountStatusRules.isSuspended(account.status(), account.suspendedUntil(), now);
    }

    private SharePage generic(SharePageKind kind, String appPath) {
        return new SharePage(
                kind,
                "Joutio",
                "Défie tes amis en duels de culture générale.",
                defaultImage.url(),
                appPath);
    }

    private String image(@Nullable String url) {
        if (url == null || url.isBlank()) {
            return defaultImage.url();
        }
        return url;
    }
}
