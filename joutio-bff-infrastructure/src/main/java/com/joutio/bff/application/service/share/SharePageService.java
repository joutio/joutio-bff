package com.joutio.bff.application.service.share;

import org.jmolecules.ddd.annotation.Service;
import com.joutio.bff.application.config.ShareProperties;

import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomQuery;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatusRules;
import com.joutio.identity.domain.query.UserStatus;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.TopicDescription;
import com.joutio.theme.domain.model.TopicName;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

/**
 * Contenu public d'un lien de partage : titre, description et image d'aperçu (Open Graph), chemin de l'écran dans les
 * apps. Ne révèle jamais de donnée privée : un compte suspendu, supprimé ou inconnu, un sujet non publié donnent la
 * page générique. Chaque page lit les ressources de son objet ({@code player-status} et {@code profile}, {@code topic}) en
 * requêtes simples, chaînées sans attente.
 */
@Component
@Service
public class SharePageService {

    public enum Kind { PROFILE, TOPIC, ROOM }

    /** @param appPath chemin de l'écran dans l'app (web et lien universel), sans origine */
    public record SharePage(Kind kind, String title, String description, String image, String appPath) {
    }

    private static final String TAGLINE = "Joutio, le jeu de duels de culture générale.";

    private final QueryGateway queryGateway;
    private final ShareProperties properties;

    public SharePageService(QueryGateway queryGateway, ShareProperties properties) {
        this.queryGateway = queryGateway;
        this.properties = properties;
    }

    public CompletableFuture<SharePage> profile(String userId) {
        CompletableFuture<UserStatus> status = queryGateway.query(
                new UserQuery.GetUserStatusQuery(new UserIdentifier(userId)),
                QueryResponseTypes.instanceOf(UserStatus.class));
        CompletableFuture<PlayerProfile> profile = queryGateway.query(
                new ProfileQuery.GetProfileQuery(new PlayerIdentifier(userId)),
                QueryResponseTypes.instanceOf(PlayerProfile.class));
        return status.thenCombine(profile, (account, player) -> {
                    if (account == null || player == null || !visible(account, Instant.now())) {
                        return generic(Kind.PROFILE, "/");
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
                            Kind.PROFILE,
                            pseudonym + " te défie sur Joutio",
                            description,
                            image(banner),
                            "/players/" + userId);
                })
                .exceptionally(_ -> generic(Kind.PROFILE, "/"));
    }

    public CompletableFuture<SharePage> topic(String topicId) {
        TopicQuery.GetTopicQuery query = new TopicQuery.GetTopicQuery(new TopicIdentifier(topicId));
        return queryGateway.query(query, QueryResponseTypes.instanceOf(Topic.class))
                .thenApply(topic -> {
                    if (topic == null || topic.status() != TopicStatus.PUBLISHED) {
                        return generic(Kind.TOPIC, "/topics");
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
                            Kind.TOPIC,
                            name.value() + " sur Joutio : viens me défier !",
                            descriptionText,
                            image(pictureUrl),
                            "/topics/" + topicId);
                })
                .exceptionally(_ -> generic(Kind.TOPIC, "/topics"));
    }

    /** Un compte supprimé ou suspendu à cet instant ne se montre pas. */
    private static boolean visible(UserStatus account, Instant now) {
        if (account.status() == AccountStatus.DELETED) {
            return false;
        }
        return !AccountStatusRules.isSuspended(account.status(), account.suspendedUntil(), now);
    }

    /**
     * Salon partagé : invitation tant qu'il attend ses joueurs, sinon page « salon expiré ou introuvable » (l'app
     * ouverte sur le même chemin affiche le refus d'entrée).
     */
    public CompletableFuture<SharePage> room(String roomId) {
        return queryGateway
                .query(new RoomQuery.GetRoomQuery(new com.joutio.matchmaking.domain.identifier.RoomIdentifier(roomId)), QueryResponseTypes.instanceOf(Room.class))
                .thenApply(room -> room != null && room.status().isOpen())
                .exceptionally(_ -> false)
                .thenApply(open -> open
                        ? new SharePage(Kind.ROOM, "Un défi t'attend sur Joutio",
                                "Rejoins le salon et affronte ton adversaire en direct.",
                                properties.defaultImage(), "/join/" + roomId)
                        : new SharePage(Kind.ROOM, "Salon expiré ou introuvable",
                                "Ce salon n'est plus disponible. Lance un nouveau duel sur Joutio.",
                                properties.defaultImage(), "/join/" + roomId));
    }

    private SharePage generic(Kind kind, String appPath) {
        return new SharePage(kind, "Joutio", "Défie tes amis en duels de culture générale.", properties.defaultImage(), appPath);
    }

    private String image(String url) {
        return url == null || url.isBlank() ? properties.defaultImage() : url;
    }
}
