package com.joutio.bff.screen.shell;

import com.joutio.bff.screen.shared.GameSeats;
import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.bff.screen.shared.PlayerRooms;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.game.domain.query.Game;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.domain.query.Challenge;
import com.joutio.notification.domain.query.NotificationInbox;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * La coque, présente sur tous les onglets : la cloche, la pastille Défis, la revanche reçue à proposer et les parties
 * en cours à rejoindre.
 *
 * @param unreadNotifications notifications non lues
 * @param challengesBadge     ce qui attend le joueur dans Défis : les défis reçus en attente et les salons de défi pas
 *                            encore lancés, l'adversaire présent ou non. Ni défi envoyé ni salon partagé : ils
 *                            attendent l'autre
 * @param incomingRematch     la revanche reçue la plus récente, absente sans revanche à proposer
 * @param activeGames         les parties en cours du joueur (bannière « Rejoindre »), les plus récentes d'abord
 */
public record ShellScreen(int unreadNotifications,
                          long challengesBadge,
                          @Nullable IncomingRematch incomingRematch,
                          List<ActiveGame> activeGames) {

    /** Une revanche reçue : qui la propose, sur quel sujet, jusqu'à quand. */
    public record IncomingRematch(String challengeId, PlayerCard challenger, TopicItem topic, Instant expiresAt) {
    }

    /**
     * Une partie en cours du joueur.
     *
     * @param opponent l'adversaire humain, {@code null} contre le bot (entraînement)
     */
    public record ActiveGame(String gameId, TopicItem topic, @Nullable PlayerCard opponent, Instant createdAt) {
    }

    /**
     * La coque, depuis la boîte, le nombre de défis reçus en attente, les salons du joueur, ses parties en cours et
     * les profils et cartes de sujet qu'elles montrent ; sans profil ou sans carte (copie pas encore écrite), une
     * revanche n'est pas proposée et une partie n'est pas montrée.
     */
    public static ShellScreen of(UserIdentifier playerId,
                                 NotificationInbox inbox,
                                 long receivedChallenges,
                                 PlayerRooms rooms,
                                 @Nullable Challenge rematch,
                                 List<Game> activeGames,
                                 Map<String, PlayerCard> players,
                                 Map<String, TopicItem> topics) {
        IncomingRematch incoming = null;
        if (rematch != null) {
            incoming = rematchOf(rematch, players, topics);
        }
        List<ActiveGame> games = new ArrayList<>();
        for (Game game : activeGames) {
            GameSeats.of(game, playerId)
                    .flatMap(seats -> activeGameOf(game, seats, players, topics))
                    .ifPresent(games::add);
        }
        return new ShellScreen(inbox.unread(), receivedChallenges + rooms.challengeRooms().size(), incoming,
                List.copyOf(games));
    }

    /** Les joueurs que la coque montre : l'auteur de la revanche et les adversaires humains des parties en cours. */
    public static List<String> playerIds(UserIdentifier playerId, @Nullable Challenge rematch, List<Game> activeGames) {
        Stream<String> challenger = rematch == null ? Stream.empty() : Stream.of(rematch.challengerId().value());
        Stream<String> opponents = activeGames.stream()
                .flatMap(game -> GameSeats.of(game, playerId).stream())
                .filter(seats -> !seats.training())
                .map(seats -> seats.opponent().playerId().value());
        return Stream.concat(challenger, opponents).distinct().toList();
    }

    /** Les sujets que la coque montre. */
    public static List<String> topicIds(@Nullable Challenge rematch, List<Game> activeGames) {
        Stream<String> rematchTopic = rematch == null ? Stream.empty() : Stream.of(rematch.topicId().value());
        return Stream.concat(rematchTopic, activeGames.stream().map(game -> game.topicId().value()))
                .distinct()
                .toList();
    }

    private static @Nullable IncomingRematch rematchOf(Challenge challenge,
                                                       Map<String, PlayerCard> players,
                                                       Map<String, TopicItem> topics) {
        PlayerCard challenger = players.get(challenge.challengerId().value());
        TopicItem topic = topics.get(challenge.topicId().value());
        if (challenger == null || topic == null) {
            return null;
        }
        return new IncomingRematch(challenge.challengeId().value(), challenger, topic, challenge.expiresAt());
    }

    private static Optional<ActiveGame> activeGameOf(Game game,
                                                     GameSeats seats,
                                                     Map<String, PlayerCard> players,
                                                     Map<String, TopicItem> topics) {
        TopicItem topic = topics.get(game.topicId().value());
        PlayerCard opponent = players.get(seats.opponent().playerId().value());
        if (topic == null || (!seats.training() && opponent == null)) {
            return Optional.empty();
        }
        return Optional.of(new ActiveGame(game.gameId().value(), topic, seats.training() ? null : opponent,
                game.createdAt()));
    }
}
