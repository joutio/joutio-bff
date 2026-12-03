package com.joutio.bff.application;

import com.joutio.matchmaking.domain.model.Room;
import com.joutio.matchmaking.domain.query.RoomQuery;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.PlayerStatusResponse;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.player.domain.model.ProfileResponse;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.theme.domain.model.TopicResponse;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

/**
 * Contenu public d'un lien de partage : titre, description et image d'aperçu (Open Graph), chemin de l'écran dans les
 * apps. Ne révèle jamais de donnée privée : un compte suspendu, supprimé ou inconnu, un sujet non publié donnent la
 * page générique. Chaque page lit les ressources de son objet ({@code player-status} et {@code profile}, {@code topic}) en
 * requêtes simples, chaînées sans attente.
 */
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
        CompletableFuture<PlayerStatusResponse> status = queryGateway.query(new UserQuery.GetPlayerStatusQuery(userId),
                QueryResponseTypes.instanceOf(PlayerStatusResponse.class));
        CompletableFuture<ProfileResponse> profile = queryGateway.query(new ProfileQuery.GetProfileQuery(userId),
                QueryResponseTypes.instanceOf(ProfileResponse.class));
        return status.thenCombine(profile, (account, player) -> {
                    if (account == null || player == null || !visible(account, Instant.now())) {
                        return generic(Kind.PROFILE, "/");
                    }
                    return new SharePage(
                            Kind.PROFILE,
                            player.pseudonym() + " te défie sur Joutio",
                            player.bio() != null && !player.bio().isBlank() ? player.bio()
                                    : "Rejoins " + player.pseudonym() + " sur " + TAGLINE,
                            image(player.bannerUrl()),
                            "/players/" + userId);
                })
                .exceptionally(_ -> generic(Kind.PROFILE, "/"));
    }

    public CompletableFuture<SharePage> topic(String topicId) {
        return queryGateway.query(new TopicQuery.GetTopicQuery(topicId), QueryResponseTypes.instanceOf(TopicResponse.class))
                .thenApply(topic -> {
                    if (topic == null || topic.status() != TopicStatus.PUBLISHED) {
                        return generic(Kind.TOPIC, "/topics");
                    }
                    String name = topic.names().getOrDefault(Language.FR,
                            topic.names().values().stream().findFirst().orElse(null));
                    String description = topic.descriptions().getOrDefault(Language.FR,
                            topic.descriptions().values().stream().findFirst().orElse(null));
                    return new SharePage(
                            Kind.TOPIC,
                            (name == null ? "Un sujet" : name) + " sur Joutio : viens me défier !",
                            description != null && !description.isBlank() ? description : TAGLINE,
                            image(topic.bannerUrl() != null ? topic.bannerUrl() : topic.imageUrl()),
                            "/topics/" + topic.topicId());
                })
                .exceptionally(_ -> generic(Kind.TOPIC, "/topics"));
    }

    /** Un compte supprimé ou suspendu à cet instant ne se montre pas. */
    private static boolean visible(PlayerStatusResponse account, Instant now) {
        if (account.status() == AccountStatus.DELETED) {
            return false;
        }
        return account.status() != AccountStatus.SUSPENDED
                || (account.suspendedUntil() != null && !account.suspendedUntil().isAfter(now));
    }

    /**
     * Salon partagé : invitation tant qu'il attend ses joueurs, sinon page « salon expiré ou introuvable » (l'app
     * ouverte sur le même chemin affiche le refus d'entrée).
     */
    public CompletableFuture<SharePage> room(String roomId) {
        return queryGateway
                .query(new RoomQuery.GetRoomQuery(roomId), QueryResponseTypes.instanceOf(Room.class))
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
